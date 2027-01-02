package dev.daijro.honeydew

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.daijro.honeydew.data.EngineBridge
import dev.daijro.honeydew.data.TrackSnapshot
import dev.daijro.honeydew.ui.components.SoundLibraryBanner
import dev.daijro.honeydew.ui.components.StudioDestination
import dev.daijro.honeydew.ui.components.StudioEmptyState
import dev.daijro.honeydew.ui.components.StudioErrorBanner
import dev.daijro.honeydew.ui.components.StudioIcons
import dev.daijro.honeydew.ui.components.StudioNavigationBar
import dev.daijro.honeydew.ui.components.StudioNavigationRail
import dev.daijro.honeydew.ui.components.StudioTopBar
import dev.daijro.honeydew.ui.components.StudioWindowSize
import dev.daijro.honeydew.ui.components.TransportBar
import dev.daijro.honeydew.ui.screens.EditorScreen
import dev.daijro.honeydew.ui.screens.MixerScreen
import dev.daijro.honeydew.ui.screens.ProjectScreen
import dev.daijro.honeydew.ui.screens.RackScreen
import dev.daijro.honeydew.ui.screens.SettingsScreen
import dev.daijro.honeydew.ui.screens.TempoInputDialog
import dev.daijro.honeydew.ui.screens.TracksScreen
import dev.daijro.honeydew.ui.theme.StudioTheme
import kotlinx.coroutines.delay
import org.json.JSONException
import org.json.JSONObject

/**
 * Strewberry Studio's only UI: Gemini's Material 3 Compose screens, talking to the
 * headless Rust engine through [HoneydewActivity.engineSnapshot] / engine actions.
 * There is no eframe/egui view underneath and no legacy UI to fall back to.
 */
@Composable
fun StrewberryStudio() {
    StudioTheme {
        StudioRoot()
    }
}

@Composable
private fun StudioRoot() {
    var snapshot by remember { mutableStateOf<TrackSnapshot?>(null) }
    var readError by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }

    var destination by remember { mutableStateOf(StudioDestination.TRACKS) }
    var selectedTrackIndex by remember { mutableIntStateOf(0) }
    var selectedClip by remember { mutableStateOf<TrackSnapshot.ClipRef?>(null) }
    var scrollBeats by remember { mutableFloatStateOf(0f) }
    var pixelsPerBeat by remember { mutableFloatStateOf(28f) }
    var showTempoDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            val json = HoneydewActivity.engineSnapshot()
            if (json == null || json == "null") {
                snapshot = null
                readError = null
            } else {
                try {
                    val parsed = TrackSnapshot.parse(json)
                    snapshot = parsed
                    readError = null
                } catch (error: JSONException) {
                    readError = error.message ?: "The audio engine snapshot could not be read."
                }
            }
            delay(100)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            val windowSize = when {
                maxWidth >= 840.dp -> StudioWindowSize.EXPANDED
                maxWidth >= 600.dp -> StudioWindowSize.MEDIUM
                else -> StudioWindowSize.COMPACT
            }
            val compactHeight = maxHeight < 500.dp
            val useRail = windowSize != StudioWindowSize.COMPACT || compactHeight
            val compactWidth = windowSize == StudioWindowSize.COMPACT
            val splitTracksAndEditor = windowSize == StudioWindowSize.EXPANDED && destination == StudioDestination.TRACKS

            Row(Modifier.fillMaxSize()) {
                if (useRail) {
                    StudioNavigationRail(
                        current = destination,
                        onSelect = { destination = it },
                        compactHeight = compactHeight,
                    )
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    StudioTopBar(
                        song = snapshot,
                        destination = destination,
                        showTrackActions = destination == StudioDestination.TRACKS,
                        onError = { actionError = it },
                    )

                    snapshot?.flash?.let { flash ->
                        Surface(
                            color = MaterialTheme.colorScheme.inverseSurface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = flash,
                                color = MaterialTheme.colorScheme.inverseOnSurface,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            )
                        }
                    }

                    StudioErrorBanner(
                        message = readError ?: actionError,
                        onDismiss = {
                            readError = null
                            actionError = null
                        },
                    )

                    // The base APK starts without sounds: say so where she lands, with
                    // the download one tap away, until the library is in.
                    if (destination == StudioDestination.TRACKS) {
                        snapshot?.let { song ->
                            SoundLibraryBanner(
                                sounds = song.sounds,
                                onError = { actionError = it },
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        val song = snapshot
                        if (song == null) {
                            StudioLoadingState(readError)
                        } else {
                            when (destination) {
                                StudioDestination.TRACKS -> {
                                    if (splitTracksAndEditor) {
                                        Row(Modifier.fillMaxSize()) {
                                            TracksScreen(
                                                song = song,
                                                selectedTrackIndex = selectedTrackIndex,
                                                selectedClip = selectedClip,
                                                scrollBeats = scrollBeats,
                                                pixelsPerBeat = pixelsPerBeat,
                                                onSelectTrack = { selectedTrackIndex = it },
                                                onSelectClip = { track, clip, _ ->
                                                    selectedClip = TrackSnapshot.ClipRef(
                                                        track.channelId,
                                                        track.lane,
                                                        clip.id,
                                                    )
                                                },
                                                onScroll = { scrollBeats = it.coerceAtLeast(0f) },
                                                onZoomIn = { pixelsPerBeat = (pixelsPerBeat * 1.25f).coerceAtMost(120f) },
                                                onZoomOut = { pixelsPerBeat = (pixelsPerBeat / 1.25f).coerceAtLeast(8f) },
                                                onOpenEditor = { destination = StudioDestination.EDITOR },
                                                onAddTrackKind = { kind ->
                                                    EngineBridge.send(
                                                        JSONObject().put("type", "addTrack").put("kind", kind),
                                                    ) { actionError = it }
                                                },
                                                onError = { actionError = it },
                                                modifier = Modifier.weight(1.15f).fillMaxHeight(),
                                            )
                                            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                            EditorScreen(
                                                song = song,
                                                selectedClip = selectedClip,
                                                onSelectClip = { selectedClip = it },
                                                onError = { actionError = it },
                                                modifier = Modifier.weight(0.85f).fillMaxHeight(),
                                            )
                                        }
                                    } else {
                                        TracksScreen(
                                            song = song,
                                            selectedTrackIndex = selectedTrackIndex,
                                            selectedClip = selectedClip,
                                            scrollBeats = scrollBeats,
                                            pixelsPerBeat = pixelsPerBeat,
                                            onSelectTrack = { selectedTrackIndex = it },
                                            onSelectClip = { track, clip, alreadySelected ->
                                                selectedClip = TrackSnapshot.ClipRef(
                                                    track.channelId,
                                                    track.lane,
                                                    clip.id,
                                                )
                                                if (alreadySelected) {
                                                    destination = StudioDestination.EDITOR
                                                }
                                            },
                                            onScroll = { scrollBeats = it.coerceAtLeast(0f) },
                                            onZoomIn = { pixelsPerBeat = (pixelsPerBeat * 1.25f).coerceAtMost(120f) },
                                            onZoomOut = { pixelsPerBeat = (pixelsPerBeat / 1.25f).coerceAtLeast(8f) },
                                            onOpenEditor = { destination = StudioDestination.EDITOR },
                                            onAddTrackKind = { kind ->
                                                EngineBridge.send(
                                                    JSONObject().put("type", "addTrack").put("kind", kind),
                                                ) { actionError = it }
                                            },
                                            onError = { actionError = it },
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                                StudioDestination.MIXER -> MixerScreen(
                                    song = song,
                                    onError = { actionError = it },
                                    modifier = Modifier.fillMaxSize(),
                                )
                                StudioDestination.RACK -> RackScreen(
                                    channels = song.channels,
                                    onError = { actionError = it },
                                    modifier = Modifier.fillMaxSize(),
                                )
                                StudioDestination.EDITOR -> EditorScreen(
                                    song = song,
                                    selectedClip = selectedClip,
                                    onSelectClip = { selectedClip = it },
                                    onError = { actionError = it },
                                    modifier = Modifier.fillMaxSize(),
                                )
                                StudioDestination.PROJECT -> ProjectScreen(
                                    song = song,
                                    onError = { actionError = it },
                                    modifier = Modifier.fillMaxSize(),
                                )
                                StudioDestination.SETTINGS -> SettingsScreen(
                                    song = song,
                                    onError = { actionError = it },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }

                    TransportBar(
                        song = snapshot,
                        selectedTrackIndex = selectedTrackIndex,
                        compactWidth = compactWidth,
                        onOpenTempo = { showTempoDialog = true },
                        onError = { actionError = it },
                    )

                    if (!useRail) {
                        StudioNavigationBar(
                            current = destination,
                            onSelect = { destination = it },
                        )
                    }
                }
            }
        }
    }

    if (showTempoDialog) {
        snapshot?.let { song ->
            TempoInputDialog(
                initialBpm = song.tempo.toInt().coerceIn(10, 999),
                onDismiss = { showTempoDialog = false },
                onConfirm = { bpm ->
                    showTempoDialog = false
                    EngineBridge.send(
                        JSONObject().put("type", "setTempo").put("value", bpm.toDouble()),
                    ) { actionError = it }
                },
            )
        }
    }

    // Engine questions (exit, unsaved changes, save errors): the Rust engine waits
    // for this answer; there is no egui message overlay behind the Compose UI.
    snapshot?.message?.let { message ->
        AlertDialog(
            onDismissRequest = {
                EngineBridge.send(
                    JSONObject().put("type", "answerMessage").put("choice", "no"),
                ) { actionError = it }
            },
            text = { Text(message.lines.joinToString("\n")) },
            confirmButton = {
                if (message.confirmYes != null) {
                    TextButton(onClick = {
                        EngineBridge.send(
                            JSONObject().put("type", "answerMessage").put("choice", "yes"),
                        ) { actionError = it }
                    }) { Text(message.confirmYes) }
                } else {
                    TextButton(onClick = {
                        EngineBridge.send(
                            JSONObject().put("type", "answerMessage").put("choice", "yes"),
                        ) { actionError = it }
                    }) { Text("OK") }
                }
            },
            dismissButton = {
                Row {
                    if (message.extra != null) {
                        TextButton(onClick = {
                            EngineBridge.send(
                                JSONObject().put("type", "answerMessage").put("choice", "extra"),
                            ) { actionError = it }
                        }) { Text(message.extra) }
                    }
                    if (message.confirmNo != null) {
                        TextButton(onClick = {
                            EngineBridge.send(
                                JSONObject().put("type", "answerMessage").put("choice", "no"),
                            ) { actionError = it }
                        }) { Text(message.confirmNo) }
                    }
                }
            },
        )
    }

    // The engine's Save dialog (untitled song / Save New), as a Compose dialog.
    snapshot?.saveDialogName?.let { proposed ->
        var name by remember(proposed) { mutableStateOf(proposed) }
        AlertDialog(
            onDismissRequest = {
                EngineBridge.send(JSONObject().put("type", "cancelSave")) { actionError = it }
            },
            title = { Text("Save song") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("File name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    EngineBridge.send(
                        JSONObject().put("type", "confirmSave").put("name", name),
                    ) { actionError = it }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = {
                    EngineBridge.send(JSONObject().put("type", "cancelSave")) { actionError = it }
                }) { Text("Cancel") }
            },
        )
    }

    snapshot?.busyTitle?.let { title ->
        AlertDialog(
            onDismissRequest = {},
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    Text(title)
                }
            },
            confirmButton = {},
        )
    }
}

@Composable
private fun StudioLoadingState(readError: String?) {
    if (readError != null) {
        StudioEmptyState(
            icon = StudioIcons.Tracks,
            title = "Track view unavailable",
            subtitle = readError,
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(modifier = Modifier.size(36.dp))
            Spacer(Modifier.size(16.dp))
            Text(
                text = "Opening project…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
