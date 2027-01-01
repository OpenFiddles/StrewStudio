package dev.daijro.honeydew

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import dev.daijro.honeydew.data.EngineBridge
import dev.daijro.honeydew.data.TrackSnapshot
import dev.daijro.honeydew.ui.components.LegacyRestorePill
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

fun installMaterialTrackScreen(activity: HoneydewActivity) {
    val host = FrameLayout(activity)
    var legacyVisible by mutableStateOf(false)
    lateinit var studioView: ComposeView
    lateinit var restoreView: ComposeView

    fun applyLegacyVisibility(showLegacy: Boolean) {
        legacyVisible = showLegacy
        studioView.visibility = if (showLegacy) View.GONE else View.VISIBLE
        restoreView.visibility = if (showLegacy) View.VISIBLE else View.GONE
    }

    studioView = ComposeView(activity).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        setContent {
            StudioTheme {
                StudioRoot(
                    activity = activity,
                    onLegacyChanged = ::applyLegacyVisibility,
                )
            }
        }
    }

    restoreView = ComposeView(activity).apply {
        visibility = View.GONE
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        setContent {
            StudioTheme {
                Box(
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(12.dp),
                ) {
                    LegacyRestorePill(
                        onRestore = {
                            EngineBridge.send(JSONObject().put("type", "showMaterial")) {}
                            applyLegacyVisibility(false)
                        },
                    )
                }
            }
        }
    }

    host.addView(
        studioView,
        FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        ),
    )
    host.addView(
        restoreView,
        FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.END,
        ),
    )
    activity.addContentView(
        host,
        ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        ),
    )
}

@Composable
private fun StudioRoot(
    activity: HoneydewActivity,
    onLegacyChanged: (Boolean) -> Unit,
) {
    var snapshot by remember { mutableStateOf<TrackSnapshot?>(null) }
    var readError by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var legacyVisible by remember { mutableStateOf(false) }

    var destination by remember { mutableStateOf(StudioDestination.TRACKS) }
    var selectedTrackIndex by remember { mutableIntStateOf(0) }
    var selectedClip by remember { mutableStateOf<TrackSnapshot.ClipRef?>(null) }
    var scrollBeats by remember { mutableFloatStateOf(0f) }
    var pixelsPerBeat by remember { mutableFloatStateOf(28f) }
    var showTempoDialog by remember { mutableStateOf(false) }

    LaunchedEffect(activity) {
        while (true) {
            val json = HoneydewActivity.trackSnapshot()
            if (json == null || json == "null") {
                snapshot = null
                readError = null
            } else {
                try {
                    val parsed = TrackSnapshot.parse(json)
                    snapshot = parsed
                    readError = null
                    if (legacyVisible != parsed.legacyUi) {
                        legacyVisible = parsed.legacyUi
                        onLegacyChanged(parsed.legacyUi)
                    }
                } catch (error: JSONException) {
                    readError = error.message ?: "The audio engine snapshot could not be read."
                }
            }
            delay(100)
        }
    }

    if (legacyVisible) return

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
                        showLegacyAction = true,
                        onError = { actionError = it },
                    )

                    StudioErrorBanner(
                        message = readError ?: actionError,
                        onDismiss = {
                            readError = null
                            actionError = null
                        },
                    )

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
