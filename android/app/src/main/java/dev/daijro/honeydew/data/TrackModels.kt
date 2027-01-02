package dev.daijro.honeydew.data

import dev.daijro.honeydew.HoneydewActivity
import org.json.JSONObject
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

const val TICKS_PER_BEAT = 128.0
const val TICKS_PER_QUARTER = 32

// org.json's optString turns a JSON null into the string "null", so a snapshot field the
// engine left unset (saveDialogName, busyTitle, flash, confirm labels) would show up in the
// UI as a literal "null" popup. Read nullable snapshot strings through here instead.
private fun JSONObject.optNullableString(name: String): String? =
    if (isNull(name)) null else optString(name).ifEmpty { null }

data class TrackSnapshot(
    val title: String,
    val tempo: Double,
    val beatsPerBar: Int,
    val tick: Long,
    val playing: Boolean,
    val modified: Boolean,
    val message: EngineMessage?,
    val saveDialogName: String?,
    val busyTitle: String?,
    val flash: String?,
    val sounds: SoundLibrary,
    val tracks: List<Track>,
    val channels: List<Channel>,
    val settings: List<SettingItem>,
) {
    val safeBeatsPerBar: Int get() = beatsPerBar.coerceAtLeast(1)
    val ticksPerBar: Long get() = (TICKS_PER_BEAT * safeBeatsPerBar).toLong().coerceAtLeast(1L)

    data class Track(
        val channelId: Int,
        val lane: Int,
        val name: String,
        val label: String,
        val kind: String,
        val clips: List<Clip>,
    ) {
        val key: String get() = "$channelId:$lane"
    }

    data class Clip(
        val id: Int,
        val startTick: Long,
        val loopTicks: Double,
        val visibleTicks: Long,
        val sampleName: String,
        val sourceLengthBeats: Double,
        val visibleLengthBeats: Double,
        val reverse: Boolean,
        val notes: List<Note>,
        val drumHits: List<DrumHit>,
        val automationPoints: List<AutomationPoint>,
    )

    data class Note(val pos: Long, val lengthTicks: Double, val key: Int)
    data class DrumHit(val pos: Long, val pad: Int)
    data class AutomationPoint(val pos: Long, val value: Float, val shape: String, val tension: Int)
    /** A question/message the Rust engine is waiting on (exit, unsaved changes, errors). */
    data class EngineMessage(
        val lines: List<String>,
        val confirmYes: String?,
        val confirmNo: String?,
        val extra: String?,
    )

    data class ClipRef(val channelId: Int, val lane: Int, val clipId: Int)

    /**
     * The sound library as the engine reports it. The base APK starts without one
     * ([state] "missing"); [doneBytes]/[totalBytes] are the download job's own numbers
     * (total 0 while the engine does not know it yet), never estimated here.
     */
    data class SoundLibrary(
        val state: String,
        val doneBytes: Long,
        val totalBytes: Long,
        val error: String?,
        val message: String?,
        val sizeMb: String?,
    ) {
        val missing: Boolean get() = state == "missing"
        val downloading: Boolean get() = state == "downloading"
        val waitingWifi: Boolean get() = state == "waitingWifi"
        val failed: Boolean get() = state == "failed"
        val done: Boolean get() = state == "done"
        val installed: Boolean get() = state == "installed"
        /** 0f..1f when the engine knows the total, else null (show indeterminate). */
        val fraction: Float?
            get() = if (totalBytes > 0) {
                (doneBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else {
                null
            }
    }

    data class Channel(
        val id: Int,
        val name: String,
        val kind: String,
        val level: Float,
        val pan: Float,
        val muted: Boolean,
        val solo: Boolean,
        val modules: List<Module>,
        val availableModules: List<ModuleType>,
    )

    data class ModuleType(val typeId: Int, val title: String)

    data class Module(
        val instanceId: Int,
        val title: String,
        val presets: List<String>,
        val parameters: List<ModuleParam>,
    )

    data class ModuleParam(
        val index: Int,
        val name: String,
        val value: Float,
        val display: String,
        val toggle: Boolean,
    )

    data class SettingItem(
        val key: String,
        val label: String,
        val description: String,
        val category: String,
        val value: Boolean,
    )

    companion object {
        fun parse(json: String): TrackSnapshot {
            val root = JSONObject(json)
            val tracksJson = root.getJSONArray("tracks")
            val tracks = List(tracksJson.length()) { i ->
                val track = tracksJson.getJSONObject(i)
                val clipsJson = track.getJSONArray("clips")
                val clips = List(clipsJson.length()) { j ->
                    val clip = clipsJson.getJSONObject(j)
                    val notesJson = clip.getJSONArray("notes")
                    val notes = List(notesJson.length()) { k ->
                        val note = notesJson.getJSONObject(k)
                        Note(note.getLong("pos"), note.getDouble("lengthTicks"), note.getInt("key"))
                    }
                    val hitsJson = clip.getJSONArray("drumHits")
                    val hits = List(hitsJson.length()) { k ->
                        val hit = hitsJson.getJSONObject(k)
                        DrumHit(hit.getLong("pos"), hit.getInt("pad"))
                    }
                    val pointsJson = clip.getJSONArray("automationPoints")
                    val points = List(pointsJson.length()) { k ->
                        val point = pointsJson.getJSONObject(k)
                        AutomationPoint(
                            point.getLong("pos"),
                            point.getDouble("value").toFloat(),
                            point.getString("shape"),
                            point.getInt("tension"),
                        )
                    }
                    Clip(
                        clip.getInt("id"),
                        clip.getLong("startTick"),
                        clip.getDouble("loopTicks"),
                        clip.getLong("visibleTicks"),
                        clip.optString("sampleName", ""),
                        clip.optDouble("sourceLengthBeats", 0.0),
                        clip.optDouble("visibleLengthBeats", 0.0),
                        clip.optBoolean("reverse", false),
                        notes,
                        hits,
                        points,
                    )
                }
                Track(
                    track.getInt("channelId"),
                    track.getInt("lane"),
                    track.optString("name", "Track"),
                    track.optString("label", ""),
                    track.optString("kind", "notes"),
                    clips,
                )
            }
            val channelsJson = root.getJSONArray("channels")
            val channels = List(channelsJson.length()) { i ->
                val channel = channelsJson.getJSONObject(i)
                val modulesJson = channel.getJSONArray("modules")
                val modules = List(modulesJson.length()) { j ->
                    val module = modulesJson.getJSONObject(j)
                    val paramsJson = module.getJSONArray("parameters")
                    val params = List(paramsJson.length()) { k ->
                        val param = paramsJson.getJSONObject(k)
                        ModuleParam(
                            param.getInt("index"),
                            param.optString("name", "Param"),
                            param.getDouble("value").toFloat(),
                            param.optString("display", ""),
                            param.optBoolean("toggle", false),
                        )
                    }
                    val presetsJson = module.getJSONArray("presets")
                    val presets = List(presetsJson.length()) { k -> presetsJson.getString(k) }
                    Module(
                        module.getInt("instanceId"),
                        module.optString("title", "Module"),
                        presets,
                        params,
                    )
                }
                val availableJson = channel.getJSONArray("availableModules")
                val availableModules = List(availableJson.length()) { j ->
                    val module = availableJson.getJSONObject(j)
                    ModuleType(module.getInt("typeId"), module.optString("title", "Module"))
                }
                Channel(
                    channel.getInt("id"),
                    channel.optString("name", "Channel"),
                    channel.optString("kind", "Instrument"),
                    channel.getDouble("level").toFloat(),
                    channel.getDouble("pan").toFloat(),
                    channel.optBoolean("muted", false),
                    channel.optBoolean("solo", false),
                    modules,
                    availableModules,
                )
            }
            val settingsJson = root.getJSONObject("settings")
            val settings = listOf(
                SettingItem(
                    key = "multiCore",
                    label = "Multi-core audio",
                    description = "Process independent channels across CPU cores for lower dropouts",
                    category = "Audio & Performance",
                    value = settingsJson.optBoolean("multiCore", false),
                ),
                SettingItem(
                    key = "playTruncatedNotes",
                    label = "Play notes crossing the playhead",
                    description = "Trigger sustained notes when playback starts mid-note",
                    category = "Audio & Performance",
                    value = settingsJson.optBoolean("playTruncatedNotes", false),
                ),
                SettingItem(
                    key = "countIn",
                    label = "Count-in when recording",
                    description = "Play one bar before recording starts",
                    category = "Recording",
                    value = settingsJson.optBoolean("countIn", false),
                ),
                SettingItem(
                    key = "recMetronome",
                    label = "Metronome while recording",
                    description = "Keep a steady click running during audio and note takes",
                    category = "Recording",
                    value = settingsJson.optBoolean("recMetronome", false),
                ),
                SettingItem(
                    key = "ghostNotes",
                    label = "Show ghost notes",
                    description = "Preview notes from other tracks inside editors",
                    category = "Display & Playlist",
                    value = settingsJson.optBoolean("ghostNotes", false),
                ),
                SettingItem(
                    key = "continuousScroll",
                    label = "Follow playback",
                    description = "Scroll the playlist continuously as the playhead advances",
                    category = "Display & Playlist",
                    value = settingsJson.optBoolean("continuousScroll", true),
                ),
                SettingItem(
                    key = "soundsOverMobileData",
                    label = "Download sounds over mobile data",
                    description = "Let the sound library download on a metered connection instead of waiting for Wi-Fi",
                    category = "Sound library",
                    value = settingsJson.optBoolean("soundsOverMobileData", false),
                ),
                SettingItem(
                    key = "showHiddenTracks",
                    label = "Show hidden tracks",
                    description = "Display collapsed or hidden lanes inside the playlist",
                    category = "Display & Playlist",
                    value = settingsJson.optBoolean("showHiddenTracks", false),
                ),
            )
            return TrackSnapshot(
                title = root.optString("title", "Untitled song"),
                tempo = root.optDouble("tempo", 120.0),
                beatsPerBar = root.optInt("beatsPerBar", 4),
                tick = root.optLong("tick", 0L),
                playing = root.optBoolean("playing", false),
                modified = root.optBoolean("modified", false),
                message = root.optJSONObject("message")?.let { msg ->
                    val linesJson = msg.optJSONArray("lines")
                    EngineMessage(
                        lines = if (linesJson == null) emptyList() else List(linesJson.length()) { linesJson.optString(it) },
                        confirmYes = msg.optNullableString("confirmYes"),
                        confirmNo = msg.optNullableString("confirmNo"),
                        extra = msg.optNullableString("extra"),
                    )
                },
                saveDialogName = root.optNullableString("saveDialogName"),
                busyTitle = root.optNullableString("busyTitle"),
                flash = root.optNullableString("flash"),
                sounds = root.optJSONObject("sounds")?.let { sounds ->
                    SoundLibrary(
                        state = sounds.optNullableString("state") ?: "missing",
                        doneBytes = sounds.optLong("doneBytes", 0L),
                        totalBytes = sounds.optLong("totalBytes", 0L),
                        error = sounds.optNullableString("error"),
                        message = sounds.optNullableString("message"),
                        sizeMb = sounds.optNullableString("sizeMb"),
                    )
                } ?: SoundLibrary("missing", 0L, 0L, null, null, null),
                tracks = tracks,
                channels = channels,
                settings = settings,
            )
        }
    }
}

object EngineBridge {
    fun send(action: JSONObject, onError: (String?) -> Unit) {
        val accepted = HoneydewActivity.engineAction(action.toString())
        onError(if (accepted) null else "Could not queue action. Engine queue may be busy.")
    }

    fun sendChannelParam(channelId: Int, param: Int, value: Float, onError: (String?) -> Unit) {
        send(
            JSONObject()
                .put("type", "setChannelParam")
                .put("channelId", channelId)
                .put("param", param)
                .put("value", value),
            onError,
        )
    }

    fun sendModuleParam(
        channelId: Int,
        instanceId: Int,
        paramIndex: Int,
        value: Float,
        onError: (String?) -> Unit,
    ) {
        send(
            JSONObject()
                .put("type", "setModuleParam")
                .put("channelId", channelId)
                .put("instanceId", instanceId)
                .put("param", paramIndex)
                .put("value", value),
            onError,
        )
    }

    fun sendAutomationUpdate(
        track: TrackSnapshot.Track,
        clip: TrackSnapshot.Clip,
        pointIndex: Int,
        value: Float,
        shape: String,
        tension: Int,
        onError: (String?) -> Unit,
    ) {
        send(
            JSONObject()
                .put("type", "updateAutomationPoint")
                .put("channelId", track.channelId)
                .put("lane", track.lane)
                .put("clipId", clip.id)
                .put("pointIndex", pointIndex)
                .put("value", value)
                .put("shape", shape)
                .put("tension", tension),
            onError,
        )
    }

    fun addClipAfterTrackEnd(
        song: TrackSnapshot,
        track: TrackSnapshot.Track,
        onError: (String?) -> Unit,
    ) {
        if (track.kind !in setOf("notes", "drums", "audio")) {
            onError("Choose a notes, drum, or audio track first.")
            return
        }
        val end = track.clips.maxOfOrNull { it.startTick + it.visibleTicks } ?: song.tick
        val barTicks = song.ticksPerBar
        val start = ((end + barTicks - 1) / barTicks) * barTicks
        send(
            JSONObject()
                .put("type", "addClip")
                .put("channelId", track.channelId)
                .put("lane", track.lane)
                .put("startTick", start),
            onError,
        )
    }
}

fun formatBarBeat(tick: Long, beatsPerBar: Int): String {
    val safeBeats = beatsPerBar.coerceAtLeast(1)
    val totalBeats = (tick / TICKS_PER_BEAT).toLong().coerceAtLeast(0L)
    val bar = (totalBeats / safeBeats) + 1
    val beat = (totalBeats % safeBeats) + 1
    return "%03d.%d".format(bar, beat)
}

fun formatDb(level: Float): String {
    if (level <= 0.001f) return "-∞ dB"
    val db = 20.0 * log10(level.toDouble())
    return if (db >= -0.05) "0.0 dB" else "%.1f dB".format(db)
}

fun formatPan(pan: Float): String {
    val pct = (pan * 100f).roundToInt()
    return when {
        pct in -1..1 -> "C"
        pct < 0 -> "L ${-pct}"
        else -> "R $pct"
    }
}

private val NOTE_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

fun midiNoteName(midiKey: Int): String {
    val clamped = midiKey.coerceIn(0, 127)
    val octave = (clamped / 12) - 1
    return "${NOTE_NAMES[clamped % 12]}$octave"
}

fun isNaturalMidiKey(midiKey: Int): Boolean =
    (midiKey % 12) in intArrayOf(0, 2, 4, 5, 7, 9, 11)

fun automationCurveValue(
    start: Float,
    end: Float,
    shape: String,
    tension: Int,
    fraction: Float,
): Float {
    val x = fraction.toDouble()
    val t = tension.coerceIn(0, 100) / 100.0
    val exponent = 8.0.pow(2.0 * t - 1.0)
    val amount = when (shape) {
        "square" -> if (x >= t) 1.0 else 0.0
        "smooth" -> {
            val smooth = { at: Double ->
                val mapped = (0.5 + exponent * (at - 0.5)).coerceIn(0.0, 1.0)
                mapped * mapped * (3.0 - 2.0 * mapped)
            }
            val span = (smooth(1.0) - smooth(0.0)).takeIf { it != 0.0 } ?: 1.0
            (smooth(x) - smooth(0.0)) / span
        }
        "stairs" -> {
            val steps = 16.0.pow(t).roundToInt().coerceAtLeast(2)
            floor(x * steps) / steps
        }
        else -> if (tension == 50) x else x.pow(exponent)
    }
    val first = start.toDouble()
    return (first + (end.toDouble() - first) * amount).toFloat()
}
