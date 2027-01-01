//! Android: the headless Rust engine behind Gemini's Compose UI.
//!
//! There is no eframe and no NativeActivity on Android. `HoneydewActivity` is a
//! ComponentActivity hosting Gemini's Material 3 Compose screens; it calls
//! [`engineInit`](Java_dev_daijro_honeydew_HoneydewActivity_engineInit) once, which
//! starts the engine thread ticking [`HoneydewApp`](crate::app::HoneydewApp) without
//! drawing any egui view. Kotlin and the engine communicate through this API:
//!
//! - Kotlin -> engine: `engineSnapshot()` (JSON state, polled), `engineAction(json)`,
//!   `engineLifecycle(state)`, `onBack`, `onLeaving`, and the picker/permission result
//!   callbacks below.
//! - Engine -> Kotlin: the `HoneydewActivity` methods called through [`with_activity`]
//!   (file pickers, mic permission, audio focus, share, download, install, quit, ...).
//!
//! egui types still live inside the engine (`HoneydewApp` is built on them); that
//! untangle is separate from removing eframe/NativeActivity, and is not done yet.

use std::collections::VecDeque;
use std::ffi::CString;
use std::io::Read;
use std::path::PathBuf;
use std::sync::atomic::{AtomicBool, AtomicI32, AtomicU8, AtomicU32, Ordering};
use std::sync::{Arc, Mutex};

use ndk::asset::Asset;

use crate::audio_engine::RecordTap;
use crate::recording::input::{InputRing, Mic};

/// What Kotlin handed the engine at `engineInit`: the activity (for callbacks), the
/// app-private and external files folders, and the APK asset manager.
struct EngineHost {
    vm: usize,
    activity: jni::objects::GlobalRef,
    data_dir: Option<PathBuf>,
    external_dir: Option<PathBuf>,
    asset_manager: usize,
}

static HOST: Mutex<Option<EngineHost>> = Mutex::new(None);
static DISPLAY_DPI: AtomicU32 = AtomicU32::new(0);
static SDK_VERSION: AtomicI32 = AtomicI32::new(0);
/// Surface size in device pixels, for the engine's metrics (no egui view is drawn).
static SURFACE_PX: Mutex<(f32, f32)> = Mutex::new((1080.0, 2400.0));
static ENGINE_SNAPSHOT: Mutex<Option<String>> = Mutex::new(None);
static ENGINE_ACTIONS: Mutex<VecDeque<String>> = Mutex::new(VecDeque::new());
static ENGINE_CONTEXT: Mutex<Option<egui::Context>> = Mutex::new(None);
static ENGINE_PAUSED: AtomicBool = AtomicBool::new(false);
static ENGINE_STARTED: AtomicBool = AtomicBool::new(false);
static ENGINE_AUDIO_GESTURE: AtomicBool = AtomicBool::new(false);
const MAX_ENGINE_ACTIONS: usize = 64;
const MAX_ENGINE_ACTION_BYTES: usize = 4096;

/// A Compose tap asked for audio (play/seek): the next engine tick may start the
/// output device, as a click would on the desktop.
pub fn request_engine_audio_start() {
    ENGINE_AUDIO_GESTURE.store(true, Ordering::Release);
}

pub fn take_engine_audio_gesture() -> bool {
    ENGINE_AUDIO_GESTURE.swap(false, Ordering::AcqRel)
}

/// The engine's latest snapshot JSON, for `engineSnapshot()`.
pub fn publish_engine_snapshot_json(snapshot: String) {
    match ENGINE_SNAPSHOT.lock() {
        Ok(mut latest) => *latest = Some(snapshot),
        Err(error) => eprintln!("Android engine snapshot lock failed: {error}"),
    }
}

/// The engine thread's egui context, kept so queued actions can wake a tick. The
/// context draws nothing on Android; it is the engine's input/time vehicle for now.
pub fn set_engine_context(context: egui::Context) {
    match ENGINE_CONTEXT.lock() {
        Ok(mut latest) => *latest = Some(context),
        Err(error) => eprintln!("Android engine context lock failed: {error}"),
    }
}

/// The actions Kotlin queued since the last tick.
pub fn take_engine_actions() -> Vec<String> {
    match ENGINE_ACTIONS.lock() {
        Ok(mut actions) => actions.drain(..).collect(),
        Err(error) => {
            eprintln!("Android engine action lock failed: {error}");
            Vec::new()
        }
    }
}

/// Kotlin polls the engine state: the latest snapshot JSON, or null before the first.
#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_daijro_honeydew_HoneydewActivity_engineSnapshot(
    mut env: jni::JNIEnv<'_>,
    _class: jni::objects::JClass<'_>,
) -> jni::sys::jstring {
    let snapshot = match ENGINE_SNAPSHOT.lock() {
        Ok(snapshot) => snapshot.clone(),
        Err(error) => {
            eprintln!("Android engine snapshot lock failed: {error}");
            None
        }
    };
    match snapshot {
        Some(json) => match env.new_string(json) {
            Ok(value) => value.into_raw(),
            Err(error) => {
                eprintln!("Android engine snapshot could not be returned to Kotlin: {error}");
                std::ptr::null_mut()
            }
        },
        None => std::ptr::null_mut(),
    }
}

/// Kotlin sends one engine action (JSON, `{"type": ...}`): queued for the next tick.
/// False when the queue is full or the action is oversized.
#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_daijro_honeydew_HoneydewActivity_engineAction(
    mut env: jni::JNIEnv<'_>,
    _class: jni::objects::JClass<'_>,
    action: jni::objects::JString<'_>,
) -> jni::sys::jboolean {
    let action = match env.get_string(&action) {
        Ok(action) => action.to_string_lossy().into_owned(),
        Err(error) => {
            eprintln!("Android engine action could not be read: {error}");
            return jni::sys::JNI_FALSE;
        }
    };
    if action.len() > MAX_ENGINE_ACTION_BYTES {
        eprintln!("Android engine action exceeded the size limit");
        return jni::sys::JNI_FALSE;
    }
    let queued = match ENGINE_ACTIONS.lock() {
        Ok(mut actions) if actions.len() < MAX_ENGINE_ACTIONS => {
            actions.push_back(action);
            true
        }
        Ok(_) => false,
        Err(error) => {
            eprintln!("Android engine action lock failed: {error}");
            false
        }
    };
    if queued {
        let context = match ENGINE_CONTEXT.lock() {
            Ok(context) => context.clone(),
            Err(error) => {
                eprintln!("Android engine context lock failed: {error}");
                None
            }
        };
        if let Some(context) = context {
            context.request_repaint();
        }
    }
    if queued {
        jni::sys::JNI_TRUE
    } else {
        jni::sys::JNI_FALSE
    }
}

pub fn display_dpi() -> f32 {
    f32::from_bits(DISPLAY_DPI.load(Ordering::Relaxed))
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_daijro_honeydew_HoneydewActivity_onDisplayDpi(
    _env: jni::JNIEnv<'_>,
    _class: jni::objects::JClass<'_>,
    dpi: jni::sys::jfloat,
) {
    DISPLAY_DPI.store(dpi.to_bits(), Ordering::Relaxed);
}

/// The microphone permission (`RECORD_AUDIO`): not asked (or the last answer was no, already told), asking, allowed,
/// denied.
static MIC: AtomicU8 = AtomicU8::new(UNASKED);
const UNASKED: u8 = 0;
const ASKING: u8 = 1;
const GRANTED: u8 = 2;
const DENIED: u8 = 3;

/// Whether the app may record. The first call asks (`HoneydewActivity.askMic`): allowed already, else the system's
/// question shows and its answer comes back (`onMic`). A denial is told once; the next call asks again (after two
/// denials Android answers at once, without the question).
pub fn mic() -> Mic {
    match MIC.load(Ordering::Acquire) {
        GRANTED => Mic::Granted,
        ASKING => Mic::Asking,
        DENIED => {
            let _ = MIC.compare_exchange(DENIED, UNASKED, Ordering::AcqRel, Ordering::Acquire);
            Mic::Denied
        }
        _ => {
            MIC.store(ASKING, Ordering::Release);
            let mut granted = false;
            let asked = with_activity(|env, activity| {
                granted = env.call_method(activity, "askMic", "()Z", &[])?.z()?;
                Ok(())
            });
            match asked {
                Ok(()) if granted => {
                    MIC.store(GRANTED, Ordering::Release);
                    Mic::Granted
                }
                Ok(()) => Mic::Asking,
                Err(err) => {
                    eprintln!("microphone permission not asked: {err}");
                    MIC.store(UNASKED, Ordering::Release);
                    Mic::Denied
                }
            }
        }
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_daijro_honeydew_HoneydewActivity_onMic(
    _env: jni::JNIEnv<'_>,
    _class: jni::objects::JClass<'_>,
    granted: jni::sys::jboolean,
) {
    MIC.store(
        if granted != 0 { GRANTED } else { DENIED },
        Ordering::Release,
    );
}

/// Headphones are among the outputs (wired, USB or Bluetooth), as the Activity's device callback last said.
static HEADPHONES: AtomicBool = AtomicBool::new(false);

/// Whether headphones play the sound, not the phone's speaker: monitoring may sound then
/// (`recording::input::may_monitor`).
pub fn headphones() -> bool {
    HEADPHONES.load(Ordering::Acquire)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_daijro_honeydew_HoneydewActivity_onHeadphones(
    _env: jni::JNIEnv<'_>,
    _class: jni::objects::JClass<'_>,
    on: jni::sys::jboolean,
) {
    HEADPHONES.store(on != 0, Ordering::Release);
}

/// The inputs `Audio input:` lists (`HoneydewActivity.inputs`), as (device id, label): the phone's mics, a wired
/// headset's and USB audio. None when the Activity cannot say.
pub fn inputs() -> Vec<(i32, String)> {
    let mut list = String::new();
    let listed = with_activity(|env, activity| {
        let got = env.call_method(activity, "inputs", "()Ljava/lang/String;", &[])?;
        list = text(env, &got.l()?.into()).unwrap_or_default();
        Ok(())
    });
    if let Err(err) = listed {
        eprintln!("audio inputs not listed: {err}");
    }
    let parts: Vec<&str> = list.split_terminator('\0').collect();
    let pairs = parts.chunks_exact(2);
    pairs
        .filter_map(|p| Some((p[0].parse().ok()?, p[1].to_owned())))
        .collect()
}

/// Opens the input labelled `label` (one of [`inputs`]) at `rate` into a new ring: stereo float, else mono, at the
/// default input preset and in the performance mode of cpal's default input, the Sound mode's (Honeydew change, #130;
/// `honeydew_audio::device::low_latency`, 0.5.6). Through AAudio by its device id, as cpal opens a device by its name
/// only, which a headset's mic shares with its earphones. (ndk's `audio` feature is cpal's, for its AAudio host.)
pub fn open_input(
    label: &str,
    rate: u32,
) -> Result<(Arc<InputRing>, ndk::audio::AudioStream), String> {
    use ndk::audio::{
        AudioCallbackResult, AudioDirection, AudioFormat, AudioPerformanceMode, AudioStreamBuilder,
    };
    let (id, _) = (inputs().into_iter())
        .find(|(_, l)| l == label)
        .ok_or_else(|| format!("{label} is not connected."))?;
    let mut error = String::new();
    for channels in [2_usize, 1] {
        // Two seconds, as cpal's: the engine drains it once per render call.
        let ring = Arc::new(InputRing::new(channels, rate, 2 * rate as usize));
        let (fill, failed) = (ring.clone(), ring.clone());
        let builder = AudioStreamBuilder::new().map_err(|err| format!("{err:?}"))?;
        let opened = builder
            .direction(AudioDirection::Input)
            .device_id(id)
            .channel_count(channels as i32)
            .format(AudioFormat::PCM_Float)
            .sample_rate(rate as i32)
            .performance_mode(match honeydew_audio::device::low_latency() {
                true => AudioPerformanceMode::LowLatency,
                false => AudioPerformanceMode::None,
            })
            .data_callback(Box::new(move |_, data, frames| {
                let len = frames.max(0) as usize * channels;
                // SAFETY: AAudio hands `frames` frames of `channels` floats, the format asked for.
                let samples = unsafe { std::slice::from_raw_parts(data.cast::<f32>(), len) };
                fill.push(samples.iter().copied());
                AudioCallbackResult::Continue
            }))
            .error_callback(Box::new(move |_, _| failed.set_failed()))
            .open_stream();
        match opened {
            Ok(stream) => {
                stream.request_start().map_err(|err| format!("{err:?}"))?;
                return Ok((ring, stream));
            }
            Err(err) => error = format!("{err:?}"),
        }
    }
    Err(error)
}

/// The tap of the recording under way. No frame runs while the app is in the background, so an interruption ends the
/// take from Java's thread by disarming it (`onInterrupted`), and the app's next frame stops the transport
/// ([`interrupted`]).
static RECORDING: Mutex<Option<Arc<RecordTap>>> = Mutex::new(None);
static INTERRUPTED: AtomicBool = AtomicBool::new(false);

/// The recording under way, `tap` (each frame): while one runs, the app holds the audio focus
/// (`HoneydewActivity.recording`), and a call, another app taking the focus, or the app leaving the screen ends its
/// take there and then.
pub fn recording(tap: Option<&Arc<RecordTap>>) {
    let mut held = RECORDING.lock().expect("recording lock");
    if held.as_ref().map(Arc::as_ptr) == tap.map(Arc::as_ptr) {
        return;
    }
    *held = tap.cloned();
    drop(held);
    INTERRUPTED.store(false, Ordering::Release);
    let on = tap.is_some();
    let focus = with_activity(|env, activity| {
        env.call_method(activity, "recording", "(Z)V", &[on.into()])
            .map(drop)
    });
    if let Err(err) = focus {
        eprintln!("audio focus not changed: {err}");
    }
}

/// An interruption ended the recording's take since the last call.
pub fn interrupted() -> bool {
    INTERRUPTED.swap(false, Ordering::AcqRel)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_daijro_honeydew_HoneydewActivity_onInterrupted(
    _env: jni::JNIEnv<'_>,
    _class: jni::objects::JClass<'_>,
) {
    if let Some(tap) = RECORDING.lock().ok().as_deref().and_then(Option::as_ref) {
        tap.disarm();
        INTERRUPTED.store(true, Ordering::Release);
    }
}

/// `onPause`: the engine tick that
/// writes the song's unsaved changes ([`crate::project_files::leave`]) runs first, waited for up to half a second.
#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_daijro_honeydew_HoneydewActivity_onLeaving(
    _env: jni::JNIEnv<'_>,
    _class: jni::objects::JClass<'_>,
) {
    crate::project_files::leave();
    // ponytail: polled every 5 ms; a condvar if the wait ever shows.
    for _ in 0..100 {
        if !crate::project_files::leaving() {
            break;
        }
        std::thread::sleep(std::time::Duration::from_millis(5));
    }
}

/// Back was pressed (the Activity's back callback) and waits for the next engine tick
/// ([`take_back`]).
static BACK: AtomicBool = AtomicBool::new(false);

/// Back was pressed since the last call.
pub fn take_back() -> bool {
    BACK.swap(false, Ordering::AcqRel)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_daijro_honeydew_HoneydewActivity_onBack(
    _env: jni::JNIEnv<'_>,
    _class: jni::objects::JClass<'_>,
) {
    BACK.store(true, Ordering::Release);
}

/// Android sends Back to the activity's back callback (Android 13 and up, `HoneydewActivity.onCreate`): its key event,
/// which comes too, is then not a second press.
pub fn back_callback() -> bool {
    SDK_VERSION.load(Ordering::Relaxed) >= 33
}

/// The app is quitting: Back's `Exit` (Honeydew change, #147), once the app's own exit wrote what it keeps. The
/// activity finishes with its task and the process ends with it (`HoneydewActivity.quit`): the engine thread starts
/// once per process.
pub fn quit() {
    let quit =
        with_activity(|env, activity| env.call_method(activity, "quit", "()V", &[]).map(drop));
    if let Err(err) = quit {
        eprintln!("could not quit: {err}");
    }
}

/// What a document pick finishes with: the copy of the picked file, an error, or `None` when it was cancelled.
pub type Picked = Option<Result<PathBuf, String>>;
/// What a folder pick finishes with: each file in the picked folder or below, as its path from the folder's parent
/// (`Drums/Kit/Kick.wav`) and its document URI; an error; or `None` when it was cancelled.
pub type PickedFolder = Option<Result<Vec<(String, String)>, String>>;
/// Where a Java call's result goes once it comes, on a Java thread.
type Waiting<T> = Mutex<Option<Box<dyn FnOnce(T) + Send>>>;
static PICKING: Waiting<Picked> = Mutex::new(None);
static PICKING_FOLDER: Waiting<PickedFolder> = Mutex::new(None);
static COPYING: Waiting<Option<String>> = Mutex::new(None);

fn finish<T>(waiting: &Waiting<T>, result: T) {
    let done = waiting.lock().ok().and_then(|mut done| done.take());
    if let Some(done) = done {
        done(result);
    }
}

/// A Java string, `None` for `null`.
fn text(env: &mut jni::JNIEnv<'_>, s: &jni::objects::JString<'_>) -> Option<String> {
    (!s.is_null()).then(|| env.get_string(s).map(String::from).unwrap_or_default())
}

/// Opens the system document picker (`HoneydewActivity.openDocument`); `done` gets the pick, copied into the app's
/// cache (at most `max_bytes` + 1 bytes), on a Java thread.
pub fn pick_document(max_bytes: u64, done: impl FnOnce(Picked) + Send + 'static) {
    *PICKING.lock().expect("picker lock") = Some(Box::new(done));
    let max = jni::sys::jlong::try_from(max_bytes).unwrap_or(jni::sys::jlong::MAX - 1);
    let opened = with_activity(|env, activity| {
        env.call_method(activity, "openDocument", "(J)V", &[max.into()])
            .map(drop)
    });
    if let Err(err) = opened {
        finish(&PICKING, Some(Err(err)));
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_daijro_honeydew_HoneydewActivity_onDocumentPicked(
    mut env: jni::JNIEnv<'_>,
    _class: jni::objects::JClass<'_>,
    path: jni::objects::JString<'_>,
    error: jni::objects::JString<'_>,
) {
    let picked = match (text(&mut env, &path), text(&mut env, &error)) {
        (Some(path), _) => Some(Ok(path.into())),
        (None, Some(error)) => Some(Err(error)),
        (None, None) => None,
    };
    finish(&PICKING, picked);
}

/// Opens the system folder picker (`HoneydewActivity.openFolder`); `done` gets the files of the folder picked, listed
/// on a Java thread.
pub fn pick_folder(done: impl FnOnce(PickedFolder) + Send + 'static) {
    *PICKING_FOLDER.lock().expect("picker lock") = Some(Box::new(done));
    let opened = with_activity(|env, activity| {
        env.call_method(activity, "openFolder", "()V", &[])
            .map(drop)
    });
    if let Err(err) = opened {
        finish(&PICKING_FOLDER, Some(Err(err)));
    }
}

/// `files` alternates a path and its URI, each ending in `\0` (no name holds one).
#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_daijro_honeydew_HoneydewActivity_onFolderPicked(
    mut env: jni::JNIEnv<'_>,
    _class: jni::objects::JClass<'_>,
    files: jni::objects::JString<'_>,
    error: jni::objects::JString<'_>,
) {
    let picked = match (text(&mut env, &files), text(&mut env, &error)) {
        (Some(files), _) => {
            let parts: Vec<&str> = files.split_terminator('\0').collect();
            let pairs = parts
                .chunks_exact(2)
                .map(|p| (p[0].to_owned(), p[1].to_owned()));
            Some(Ok(pairs.collect()))
        }
        (None, Some(error)) => Some(Err(error)),
        (None, None) => None,
    };
    finish(&PICKING_FOLDER, picked);
}

/// Copies each file `(document URI, user file)` on a Java thread (`HoneydewActivity.copyFiles`); `done` gets `None`
/// once all are in, else why the copy stopped.
pub fn copy_files(files: &[(String, PathBuf)], done: impl FnOnce(Option<String>) + Send + 'static) {
    *COPYING.lock().expect("copy lock") = Some(Box::new(done));
    let list: String = (files.iter())
        .map(|(from, to)| format!("{from}\0{}\0", to.display()))
        .collect();
    let started = with_activity(|env, activity| {
        let list = env.auto_local(env.new_string(list)?);
        env.call_method(
            activity,
            "copyFiles",
            "(Ljava/lang/String;)V",
            &[jni::objects::JValue::Object(list.as_ref())],
        )
        .map(drop)
    });
    if let Err(err) = started {
        finish(&COPYING, Some(err));
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_daijro_honeydew_HoneydewActivity_onFilesCopied(
    mut env: jni::JNIEnv<'_>,
    _class: jni::objects::JClass<'_>,
    error: jni::objects::JString<'_>,
) {
    finish(&COPYING, text(&mut env, &error));
}

/// Asks the Activity for a screen orientation (`ActivityInfo.SCREEN_ORIENTATION_*`, from
/// `Settings::android_orientation`). The window then turns and resizes like a rotation (the manifest's `configChanges`
/// keep the Activity), and the next frame lays out at the new size. A failure is only logged.
///
/// PR #87: the Activity posts the request to its UI thread itself (`HoneydewActivity.requestOrientation`): changing a
/// window's orientation from the app's own thread is not the UI thread's to do, and on some devices it wedges the
/// window until the app is killed.
pub fn request_orientation(orientation: i32) {
    let requested = with_activity(|env, activity| {
        env.call_method(
            activity,
            "requestOrientation",
            "(I)V",
            &[orientation.into()],
        )
        .map(drop)
    });
    if let Err(err) = requested {
        eprintln!("screen orientation not set: {err}");
    }
}

/// Opens `folder`, in the user folder, in the system Files app (`HoneydewActivity.showFolder`, through the app's
/// documents provider, `HoneydewDocuments`), which itself tells the user when no app can.
pub fn show_folder(folder: &std::path::Path) -> Result<(), String> {
    with_activity(|env, activity| {
        let path = env.auto_local(env.new_string(folder.to_string_lossy())?);
        env.call_method(
            activity,
            "showFolder",
            "(Ljava/lang/String;)V",
            &[jni::objects::JValue::Object(path.as_ref())],
        )
        .map(drop)
    })
}

/// `Send` (#72): `files`, in the user folder, to the system's chooser as `mime` (`HoneydewActivity.share`), each by
/// its document in `HoneydewDocuments` with a read grant only. Why not, when one is not in the user folder.
pub fn share(files: &[PathBuf], mime: &str) -> Result<(), String> {
    let list: String = files.iter().map(|f| format!("{}\0", f.display())).collect();
    let mut failed = None;
    with_activity(|env, activity| {
        let list = env.auto_local(env.new_string(list)?);
        let mime = env.auto_local(env.new_string(mime)?);
        let why = env.call_method(
            activity,
            "share",
            "(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",
            &[
                jni::objects::JValue::Object(list.as_ref()),
                jni::objects::JValue::Object(mime.as_ref()),
            ],
        )?;
        let why = env.auto_local(jni::objects::JString::from(why.l()?));
        failed = text(env, &why);
        Ok(())
    })?;
    failed.map_or(Ok(()), Err)
}

/// The app may read the phone's whole storage, for the library folders (Honeydew change, #144, #155, #165): All files
/// access from Android 11 up, the storage permission before (`HoneydewActivity.allFiles`).
pub fn all_files_access() -> bool {
    let mut granted = false;
    let asked = with_activity(|env, activity| {
        granted = env.call_method(activity, "allFiles", "()Z", &[])?.z()?;
        Ok(())
    });
    asked.is_ok() && granted
}

/// Opens the system's All files access screen for the app, or before Android 11 asks for the storage permission
/// (`HoneydewActivity.askAllFiles`). SETTINGS reads the answer again as it shows ([`all_files_access`]).
pub fn ask_all_files_access() {
    let asked = with_activity(|env, activity| {
        env.call_method(activity, "askAllFiles", "()V", &[])
            .map(drop)
    });
    if let Err(err) = asked {
        eprintln!("all files access not asked: {err}");
    }
}

/// A library folder picked ([`pick_library_folder`]): its path, or why there is none, until [`take_library_folder`].
static LIBRARY_FOLDER: Mutex<Option<Result<String, String>>> = Mutex::new(None);

/// Opens the system folder picker for a library folder (`HoneydewActivity.openLibraryFolder`): its path on the phone
/// comes to [`take_library_folder`]; a cancel brings nothing.
pub fn pick_library_folder() {
    let opened = with_activity(|env, activity| {
        env.call_method(activity, "openLibraryFolder", "()V", &[])
            .map(drop)
    });
    if let Err(err) = opened {
        *LIBRARY_FOLDER.lock().expect("library folder lock") = Some(Err(err));
    }
}

/// The library folder picked since the last call: its path, or why it has none (another app's folder).
pub fn take_library_folder() -> Option<Result<String, String>> {
    LIBRARY_FOLDER.lock().ok()?.take()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_daijro_honeydew_HoneydewActivity_onLibraryFolderPicked(
    mut env: jni::JNIEnv<'_>,
    _class: jni::objects::JClass<'_>,
    path: jni::objects::JString<'_>,
    error: jni::objects::JString<'_>,
) {
    let picked = match (text(&mut env, &path), text(&mut env, &error)) {
        (Some(path), _) => Ok(path),
        (None, Some(error)) => Err(error),
        (None, None) => return,
    };
    if let Ok(mut held) = LIBRARY_FOLDER.lock() {
        *held = Some(picked);
    }
}

/// The network the phone is on: the sound library's download waits for an unmetered one (`update`).
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Network {
    /// None, or none that reaches the internet.
    None,
    /// Wi-Fi or Ethernet.
    Unmetered,
    /// Mobile data, or a hotspot.
    Metered,
}

/// The network the phone is on (`HoneydewActivity.network`).
pub fn network() -> Network {
    let mut kind = 0;
    let asked = with_activity(|env, activity| {
        kind = env.call_method(activity, "network", "()I", &[])?.i()?;
        Ok(())
    });
    match (asked, kind) {
        (Ok(()), 1) => Network::Unmetered,
        (Ok(()), 2) => Network::Metered,
        _ => Network::None,
    }
}

/// Downloads `url` into the file at `path`, going on from the bytes it holds (`HoneydewActivity.download`), on this
/// thread, which it blocks for as long: `None` once it is in, else why not (`offline` without a network).
pub fn download(url: &str, path: &str) -> Option<String> {
    let mut failed = None;
    let called = with_activity_unlocked(|env, activity| {
        let url = env.auto_local(env.new_string(url)?);
        let path = env.auto_local(env.new_string(path)?);
        let why = env.call_method(
            activity,
            "download",
            "(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",
            &[
                jni::objects::JValue::Object(url.as_ref()),
                jni::objects::JValue::Object(path.as_ref()),
            ],
        )?;
        let why = env.auto_local(jni::objects::JString::from(why.l()?));
        failed = text(env, &why);
        Ok(())
    });
    called.err().or(failed)
}

/// The bytes free for the app's files (`HoneydewActivity.usableSpace`): what the sounds' copy out of the full APK
/// checks first (`update`).
pub fn usable_space() -> Option<u64> {
    let mut free = -1;
    with_activity(|env, activity| {
        free = env.call_method(activity, "usableSpace", "()J", &[])?.j()?;
        Ok(())
    })
    .ok()?;
    u64::try_from(free).ok()
}

/// Where an update's APK downloads to (`update`): `update` in the app's files, which `HoneydewUpdate` serves to the
/// system's installer.
pub fn update_dir() -> Option<PathBuf> {
    Some(data_dir()?.join("update"))
}

/// Hands the APK at `path`, in [`update_dir`], to the system's installer (`HoneydewActivity.installApk`): `false` when
/// the app may not install apps yet, and the setting that allows it opened instead.
pub fn install_apk(path: &std::path::Path) -> Result<bool, String> {
    let name = path.file_name().map(|n| n.to_string_lossy().into_owned());
    let name = name.ok_or("no APK")?;
    let mut opened = false;
    with_activity(|env, activity| {
        let name = env.auto_local(env.new_string(&name)?);
        let args = [jni::objects::JValue::Object(name.as_ref())];
        opened = (env.call_method(activity, "installApk", "(Ljava/lang/String;)Z", &args)?).z()?;
        Ok(())
    })?;
    Ok(opened)
}

/// Android gives each install an absolute, private data directory; no storage permission is needed.
/// Kotlin passes it at `engineInit` (`Context.getFilesDir`).
pub fn data_dir() -> Option<PathBuf> {
    HOST.lock()
        .ok()?
        .as_ref()?
        .data_dir
        .clone()
        .filter(|path| path.is_absolute())
}

/// The app's external files folder (`Android/data/<package>/files`), which a computer sees over USB: the user folder
/// (`ui::main_menu::user_dir`). Kotlin passes it at `engineInit` (`Context.getExternalFilesDir`).
pub fn external_dir() -> Option<PathBuf> {
    HOST.lock()
        .ok()?
        .as_ref()?
        .external_dir
        .clone()
        .filter(|path| path.is_absolute())
}

/// Assets are opened separately on each reader thread, so no non-thread-safe asset handle is shared.
pub fn asset(path: &str) -> Option<Asset> {
    let name = CString::new(path).ok()?;
    let ptr = HOST.lock().ok()?.as_ref()?.asset_manager;
    let manager = std::ptr::NonNull::new(ptr as *mut ndk_sys::AAssetManager)?;
    // SAFETY: the pointer came from AAssetManager_fromJava on the activity's
    // AssetManager, kept alive by the activity global reference in HOST.
    let manager = unsafe { ndk::asset::AssetManager::from_ptr(manager) };
    manager.open(&name)
}

pub fn asset_bytes(path: &str, limit: usize) -> Option<Vec<u8>> {
    let mut asset = asset(path)?;
    if asset.length() > limit {
        return None;
    }
    let mut bytes = Vec::new();
    asset.read_to_end(&mut bytes).ok()?;
    Some(bytes)
}

/// Kotlin starts the engine once, from `HoneydewActivity.onCreate`: hands over the
/// activity, its files folders and asset manager, then the engine thread ticks
/// headless. A second call (activity recreated) only refreshes the host.
#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_daijro_honeydew_HoneydewActivity_engineInit(
    mut env: jni::JNIEnv<'_>,
    _class: jni::objects::JClass<'_>,
    activity: jni::objects::JObject<'_>,
    files_dir: jni::objects::JString<'_>,
    external_dir: jni::objects::JString<'_>,
    asset_manager: jni::objects::JObject<'_>,
    dpi: jni::sys::jfloat,
    sdk: jni::sys::jint,
    width_px: jni::sys::jint,
    height_px: jni::sys::jint,
) {
    DISPLAY_DPI.store(dpi.to_bits(), Ordering::Relaxed);
    SDK_VERSION.store(sdk, Ordering::Relaxed);
    if width_px > 0 && height_px > 0 {
        if let Ok(mut surface) = SURFACE_PX.lock() {
            *surface = (width_px as f32, height_px as f32);
        }
    }
    let vm = match env.get_java_vm() {
        Ok(vm) => vm.get_java_vm_pointer() as usize,
        Err(error) => {
            eprintln!("engine init: no JavaVM: {error}");
            return;
        }
    };
    let activity_ref = match env.new_global_ref(&activity) {
        Ok(reference) => reference,
        Err(error) => {
            eprintln!("engine init: activity not kept: {error}");
            return;
        }
    };
    // SAFETY: AAssetManager_fromJava on the activity's own AssetManager; the global
    // activity reference in HOST keeps it alive for the process.
    let asset_manager =
        unsafe { ndk_sys::AAssetManager_fromJava(env.get_raw(), asset_manager.as_raw()) } as usize;
    let host = EngineHost {
        vm,
        activity: activity_ref,
        data_dir: text(&mut env, &files_dir).map(PathBuf::from),
        external_dir: text(&mut env, &external_dir).map(PathBuf::from),
        asset_manager,
    };
    let first = !ENGINE_STARTED.swap(true, Ordering::AcqRel);
    if first {
        // cpal's AAudio host reads the VM/activity from ndk-context; NativeActivity
        // glue used to initialise it, now Kotlin's engineInit does.
        // SAFETY: called once, with the live VM and activity pointers.
        unsafe {
            ndk_context::initialize_android_context(
                vm as *mut std::ffi::c_void,
                host.activity.as_obj().as_raw() as *mut std::ffi::c_void,
            );
        }
    }
    match HOST.lock() {
        Ok(mut held) => *held = Some(host),
        Err(error) => {
            eprintln!("engine init: host lock failed: {error}");
            return;
        }
    }
    if first {
        crate::android_text::reset();
        if let Some(index) = asset_bytes(
            "content/index.json",
            crate::content::bundle::MAX_INDEX_BYTES,
        )
        .and_then(|bytes| crate::content::bundle::Index::parse(&bytes))
        {
            crate::content::bundle::install(index);
        }
        let spawned = std::thread::Builder::new()
            .name("strewberry-engine".into())
            .spawn(engine_loop);
        if let Err(error) = spawned {
            eprintln!("engine thread not started: {error}");
        }
    }
}

/// The surface changed size/density (rotation, fold): the engine's metrics follow.
#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_daijro_honeydew_HoneydewActivity_engineResize(
    _env: jni::JNIEnv<'_>,
    _class: jni::objects::JClass<'_>,
    dpi: jni::sys::jfloat,
    width_px: jni::sys::jint,
    height_px: jni::sys::jint,
) {
    DISPLAY_DPI.store(dpi.to_bits(), Ordering::Relaxed);
    if width_px > 0 && height_px > 0 {
        if let Ok(mut surface) = SURFACE_PX.lock() {
            *surface = (width_px as f32, height_px as f32);
        }
    }
}

/// Kotlin lifecycle: 0 = resumed (foreground), 1 = paused (background; `onLeaving`
/// already wrote what the song keeps). The engine ticks slowly while paused so
/// autosave/export still finish, and at display rate in the foreground.
#[unsafe(no_mangle)]
pub extern "system" fn Java_dev_daijro_honeydew_HoneydewActivity_engineLifecycle(
    _env: jni::JNIEnv<'_>,
    _class: jni::objects::JClass<'_>,
    state: jni::sys::jint,
) {
    ENGINE_PAUSED.store(state != 0, Ordering::Release);
}

/// The headless engine loop: tick the app (audio, actions, snapshot, autosave,
/// export) without drawing any egui view. Gemini's Compose UI polls the snapshot.
fn engine_loop() {
    let ctx = egui::Context::default();
    let mut app = crate::app::HoneydewApp::new_headless(&ctx);
    let started = std::time::Instant::now();
    loop {
        let paused = ENGINE_PAUSED.load(Ordering::Acquire);
        let (width_px, height_px) = SURFACE_PX.lock().map(|s| *s).unwrap_or((1080.0, 2400.0));
        let dpi = display_dpi();
        let ppp = if dpi > 0.0 { dpi / 160.0 } else { 1.0 };
        let mut raw = egui::RawInput {
            time: Some(started.elapsed().as_secs_f64()),
            screen_rect: Some(egui::Rect::from_min_size(
                egui::Pos2::ZERO,
                egui::vec2(width_px / ppp, height_px / ppp),
            )),
            focused: !paused,
            ..Default::default()
        };
        raw.viewports
            .entry(egui::ViewportId::ROOT)
            .or_default()
            .native_pixels_per_point = Some(ppp);
        let _ = ctx.run(raw, |ctx| app.tick(ctx));
        std::thread::sleep(std::time::Duration::from_millis(if paused {
            200
        } else {
            16
        }));
    }
}

/// [`with_activity`] for a call that blocks (a download): the host lock is not held
/// through it, and a global reference keeps the activity object alive.
fn with_activity_unlocked(
    f: impl FnOnce(&mut jni::JNIEnv<'_>, &jni::objects::JObject<'_>) -> jni::errors::Result<()>,
) -> Result<(), String> {
    let (vm, activity) = {
        let held = HOST.lock().map_err(|err| err.to_string())?;
        let host = held.as_ref().ok_or("No Android Activity")?;
        // SAFETY: the VM pointer came from JNIEnv::get_java_vm at engineInit and
        // lives for the process.
        let vm = unsafe { jni::JavaVM::from_raw(host.vm as *mut jni::sys::JavaVM) }
            .map_err(|err| err.to_string())?;
        let env = vm.attach_current_thread().map_err(|err| err.to_string())?;
        let global = env
            .new_global_ref(host.activity.as_obj())
            .map_err(|err| err.to_string())?;
        drop(env);
        (vm, global)
    };
    let mut env = vm.attach_current_thread().map_err(|err| err.to_string())?;
    let result = f(&mut env, activity.as_obj()).map_err(|err| err.to_string());
    if result.is_err() {
        let _ = env.exception_clear();
    }
    result
}

/// Runs a JNI call on the activity Kotlin handed the engine.
pub fn with_activity(
    f: impl FnOnce(&mut jni::JNIEnv<'_>, &jni::objects::JObject<'_>) -> jni::errors::Result<()>,
) -> Result<(), String> {
    let held = HOST.lock().map_err(|err| err.to_string())?;
    let host = held.as_ref().ok_or("No Android Activity")?;
    // SAFETY: as in `with_activity_unlocked`; the host lock is held for the call.
    let vm = unsafe { jni::JavaVM::from_raw(host.vm as *mut jni::sys::JavaVM) }
        .map_err(|err| err.to_string())?;
    let mut env = vm.attach_current_thread().map_err(|err| err.to_string())?;
    let result = f(&mut env, host.activity.as_obj()).map_err(|err| err.to_string());
    if result.is_err() {
        let _ = env.exception_clear();
    }
    result
}
