package dev.daijro.honeydew.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.daijro.honeydew.data.EngineBridge
import dev.daijro.honeydew.data.TrackSnapshot
import dev.daijro.honeydew.data.formatBarBeat
import dev.daijro.honeydew.ui.theme.monoLabelStyle
import org.json.JSONObject

@Composable
fun TransportBar(
    song: TrackSnapshot?,
    selectedTrackIndex: Int,
    compactWidth: Boolean,
    onOpenTempo: () -> Unit,
    onError: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val playing = song?.playing == true
    val playContainer by animateColorAsState(
        targetValue = if (playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
        animationSpec = spring(),
        label = "play_container",
    )
    val playContent by animateColorAsState(
        targetValue = if (playing) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
        animationSpec = spring(),
        label = "play_content",
    )
    val statusDot by animateColorAsState(
        targetValue = if (playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        animationSpec = spring(),
        label = "status_dot",
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = if (compactWidth) 10.dp else 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compactWidth) 6.dp else 10.dp),
        ) {
            IconButton(
                onClick = {
                    EngineBridge.send(JSONObject().put("type", "seek").put("tick", 0L), onError)
                },
                enabled = song != null,
                modifier = Modifier.testTag("transport_rewind_button"),
            ) {
                Icon(
                    imageVector = StudioIcons.SkipStart,
                    contentDescription = "Return to start",
                    modifier = Modifier.size(22.dp),
                )
            }

            FilledIconButton(
                onClick = {
                    EngineBridge.send(JSONObject().put("type", "togglePlay"), onError)
                },
                enabled = song != null,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = playContainer,
                    contentColor = playContent,
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("transport_play_button"),
            ) {
                Icon(
                    imageVector = if (playing) StudioIcons.Stop else StudioIcons.Play,
                    contentDescription = if (playing) "Stop playback" else "Start playback",
                    modifier = Modifier.size(24.dp),
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusDot),
                    )
                    Text(
                        text = song?.let { formatBarBeat(it.tick, it.safeBeatsPerBar) } ?: "---.-",
                        style = monoLabelStyle(MaterialTheme.typography.titleSmall),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }

            if (!compactWidth && song != null) {
                Surface(
                    onClick = onOpenTempo,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("transport_tempo_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${song.tempo.toInt()} BPM",
                            style = monoLabelStyle(MaterialTheme.typography.labelLarge),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            val canAddClip = song?.tracks?.getOrNull(selectedTrackIndex)?.kind in setOf("notes", "drums", "audio")
            if (compactWidth) {
                FilledTonalButton(
                    onClick = {
                        val project = song ?: return@FilledTonalButton
                        val track = project.tracks.getOrNull(selectedTrackIndex) ?: return@FilledTonalButton
                        EngineBridge.addClipAfterTrackEnd(project, track, onError)
                    },
                    enabled = canAddClip,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("transport_add_clip_button"),
                ) {
                    Icon(
                        imageVector = StudioIcons.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Clip", maxLines = 1)
                }
            } else {
                FilledTonalButton(
                    onClick = {
                        val project = song ?: return@FilledTonalButton
                        val track = project.tracks.getOrNull(selectedTrackIndex) ?: return@FilledTonalButton
                        EngineBridge.addClipAfterTrackEnd(project, track, onError)
                    },
                    enabled = canAddClip,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("transport_add_clip_button"),
                ) {
                    Icon(
                        imageVector = StudioIcons.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Add clip", maxLines = 1)
                }
            }
        }
    }
}
