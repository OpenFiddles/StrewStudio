package dev.daijro.honeydew.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.daijro.honeydew.data.EngineBridge
import dev.daijro.honeydew.data.TrackSnapshot
import dev.daijro.honeydew.ui.components.StudioEmptyState
import dev.daijro.honeydew.ui.components.StudioIcons
import org.json.JSONObject

@Composable
fun EditorScreen(
    song: TrackSnapshot,
    selectedClip: TrackSnapshot.ClipRef?,
    onSelectClip: (TrackSnapshot.ClipRef) -> Unit,
    onError: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val allClips = song.tracks.flatMap { track ->
        track.clips.map { clip ->
            Triple(track, clip, TrackSnapshot.ClipRef(track.channelId, track.lane, clip.id))
        }
    }

    val activeEntry = selectedClip?.let { ref ->
        allClips.firstOrNull { (_, _, r) ->
            r.channelId == ref.channelId && r.lane == ref.lane && r.clipId == ref.clipId
        }
    } ?: allClips.firstOrNull()

    Column(modifier = modifier.fillMaxSize()) {
        if (allClips.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                allClips.forEach { (track, clip, ref) ->
                    val isSelected = activeEntry?.third == ref
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectClip(ref) },
                        leadingIcon = {
                            Icon(
                                imageVector = StudioIcons.forTrackKind(track.kind),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = {
                            val bar = (clip.startTick / song.ticksPerBar) + 1
                            Text(
                                text = "${track.name} · B$bar",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        if (activeEntry == null) {
            StudioEmptyState(
                icon = StudioIcons.Editor,
                title = "No clip selected",
                subtitle = "Tap any clip on the playlist (or add one) to edit its notes, drum steps, automation curve, or audio.",
                modifier = Modifier.fillMaxSize(),
            )
            return@Column
        }

        val (track, clip, _) = activeEntry
        when (track.kind) {
            "notes" -> PianoRollEditor(
                song = song,
                track = track,
                clip = clip,
                onError = onError,
                modifier = Modifier.fillMaxSize(),
            )
            "drums" -> DrumPatternEditor(
                song = song,
                track = track,
                clip = clip,
                onError = onError,
                modifier = Modifier.fillMaxSize(),
            )
            "automation" -> AutomationEditor(
                track = track,
                clip = clip,
                onError = onError,
                modifier = Modifier.fillMaxSize(),
            )
            "audio" -> AudioClipEditor(
                track = track,
                clip = clip,
                onError = onError,
                modifier = Modifier.fillMaxSize(),
            )
            else -> StudioEmptyState(
                icon = StudioIcons.OpenLegacy,
                title = "${track.name} editor",
                subtitle = "This track type uses the full desktop editor view.",
                action = {
                    OutlinedButton(
                        onClick = {
                            EngineBridge.send(JSONObject().put("type", "showLegacy"), onError)
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(StudioIcons.OpenLegacy, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open specialist editor")
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
