package dev.daijro.honeydew.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.daijro.honeydew.data.EngineBridge
import dev.daijro.honeydew.data.TrackSnapshot
import dev.daijro.honeydew.data.formatDb
import dev.daijro.honeydew.data.formatPan
import dev.daijro.honeydew.ui.components.StudioEmptyState
import dev.daijro.honeydew.ui.components.StudioIcons
import dev.daijro.honeydew.ui.theme.monoLabelStyle
import dev.daijro.honeydew.ui.theme.trackAccentColor

@Composable
fun MixerScreen(
    song: TrackSnapshot,
    onError: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (song.channels.isEmpty()) {
        StudioEmptyState(
            icon = StudioIcons.Mixer,
            title = "No mixer channels",
            subtitle = "Add a track in the playlist to adjust its level, pan, mute, and solo.",
            modifier = modifier.fillMaxWidth(),
        )
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 280.dp),
        modifier = modifier,
        contentPadding = PaddingValues(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(song.channels, key = { it.id }) { channel ->
            MixerChannelCard(channel = channel, onError = onError)
        }
    }
}

@Composable
private fun MixerChannelCard(
    channel: TrackSnapshot.Channel,
    onError: (String?) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = trackAccentColor(channel.id, scheme)
    var level by remember(channel.id, channel.level) { mutableFloatStateOf(channel.level) }
    var pan by remember(channel.id, channel.pan) { mutableFloatStateOf(channel.pan) }

    val cardBg by animateColorAsState(
        targetValue = when {
            channel.muted -> scheme.surfaceContainerLow
            channel.solo -> scheme.secondaryContainer.copy(alpha = 0.55f)
            else -> scheme.surfaceContainer
        },
        animationSpec = spring(),
        label = "mixer_card_bg",
    )

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = cardBg),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            // Subtle channel color bar along top edge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(if (channel.muted) scheme.outlineVariant else accent),
            )
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (channel.muted) scheme.surfaceVariant else accent.copy(alpha = 0.18f),
                        modifier = Modifier.size(38.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = StudioIcons.Mixer,
                                contentDescription = null,
                                tint = if (channel.muted) scheme.onSurfaceVariant else accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = channel.kind.replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    Text(
                        text = if (channel.muted) "MUTED" else formatDb(level),
                        style = monoLabelStyle(MaterialTheme.typography.labelMedium),
                        color = if (channel.muted) scheme.error else scheme.primary,
                    )
                }

                // Clean tonal level indicator strip mirroring fader gain
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(scheme.surfaceContainerLowest),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (channel.muted) 0f else level.coerceIn(0f, 1f))
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(accent),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            text = "Level",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "${(level * 100f).toInt()}%",
                            style = monoLabelStyle(MaterialTheme.typography.labelSmall),
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    Slider(
                        value = level,
                        onValueChange = { level = it },
                        onValueChangeFinished = {
                            EngineBridge.sendChannelParam(channel.id, 0, level, onError)
                        },
                        modifier = Modifier.testTag("mixer_level_${channel.id}"),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            text = "Pan",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = formatPan(pan),
                            style = monoLabelStyle(MaterialTheme.typography.labelSmall),
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    Slider(
                        value = pan,
                        valueRange = -1f..1f,
                        onValueChange = { pan = it },
                        onValueChangeFinished = {
                            EngineBridge.sendChannelParam(channel.id, 1, pan, onError)
                        },
                        modifier = Modifier.testTag("mixer_pan_${channel.id}"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilterChip(
                        selected = channel.muted,
                        onClick = {
                            EngineBridge.sendChannelParam(
                                channel.id,
                                2,
                                if (channel.muted) 0f else 1f,
                                onError,
                            )
                        },
                        label = { Text("Mute") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = scheme.errorContainer,
                            selectedLabelColor = scheme.onErrorContainer,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("mixer_mute_${channel.id}"),
                    )
                    FilterChip(
                        selected = channel.solo,
                        onClick = {
                            EngineBridge.sendChannelParam(
                                channel.id,
                                3,
                                if (channel.solo) 0f else 1f,
                                onError,
                            )
                        },
                        label = { Text("Solo") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = scheme.primaryContainer,
                            selectedLabelColor = scheme.onPrimaryContainer,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("mixer_solo_${channel.id}"),
                    )
                }
            }
        }
    }
}
