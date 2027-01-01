package dev.daijro.honeydew.ui.screens

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.daijro.honeydew.data.EngineBridge
import dev.daijro.honeydew.data.TICKS_PER_BEAT
import dev.daijro.honeydew.data.TrackSnapshot
import dev.daijro.honeydew.data.automationCurveValue
import dev.daijro.honeydew.ui.components.StudioEmptyState
import dev.daijro.honeydew.ui.components.StudioIcons
import dev.daijro.honeydew.ui.theme.monoLabelStyle
import org.json.JSONObject
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutomationEditor(
    track: TrackSnapshot.Track,
    clip: TrackSnapshot.Clip,
    onError: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    var selectedPoint by remember(clip.id) { mutableIntStateOf(-1) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ElevatedCard(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = scheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(track.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${clip.automationPoints.size} control points  ·  Tap graph to add or select",
                    style = monoLabelStyle(MaterialTheme.typography.labelSmall),
                    color = scheme.onSurfaceVariant,
                )
            }
        }

        if (clip.loopTicks <= 0.0) {
            StudioEmptyState(
                icon = StudioIcons.AutoCurve,
                title = "No editable loop",
                subtitle = "This automation clip does not have a valid loop range.",
                modifier = Modifier.fillMaxWidth(),
            )
            return@Column
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = scheme.surfaceContainerLowest,
            tonalElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp)),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .padding(start = 8.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)
                    .pointerInput(track.channelId, track.lane, clip.id, clip.loopTicks, clip.automationPoints) {
                        detectTapGestures { tap ->
                            val points = clip.automationPoints
                            val hitRadiusSq = 24.dp.toPx() * 24.dp.toPx()
                            val hit = points.indices.minByOrNull { index ->
                                val point = points[index]
                                val x = point.pos / clip.loopTicks * size.width
                                val y = (1.0 - point.value) * size.height
                                val dx = tap.x - x.toFloat()
                                val dy = tap.y - y.toFloat()
                                dx * dx + dy * dy
                            }?.takeIf { index ->
                                val point = points[index]
                                val x = point.pos / clip.loopTicks * size.width
                                val y = (1.0 - point.value) * size.height
                                val dx = tap.x - x.toFloat()
                                val dy = tap.y - y.toFloat()
                                dx * dx + dy * dy <= hitRadiusSq
                            }
                            if (hit != null) {
                                selectedPoint = hit
                            } else {
                                val pos = (tap.x / size.width * clip.loopTicks)
                                    .toLong()
                                    .coerceIn(0L, minOf((clip.loopTicks.toLong() - 1L).coerceAtLeast(0L), 4_294_967_294L))
                                EngineBridge.send(
                                    JSONObject()
                                        .put("type", "addAutomationPoint")
                                        .put("channelId", track.channelId)
                                        .put("lane", track.lane)
                                        .put("clipId", clip.id)
                                        .put("pos", pos)
                                        .put("value", (1.0 - tap.y / size.height).coerceIn(0.0, 1.0)),
                                    onError,
                                )
                                selectedPoint = -1
                            }
                        }
                    },
            ) {
                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = scheme.onSurfaceVariant.toArgb()
                    textSize = 9.5.sp.toPx()
                }
                for (step in 0..4) {
                    val y = step * size.height / 4f
                    drawLine(
                        color = scheme.outlineVariant.copy(alpha = 0.5f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                    drawContext.canvas.nativeCanvas.drawText(
                        "${100 - step * 25}%",
                        2.dp.toPx(),
                        (y - 3.dp.toPx()).coerceAtLeast(10.dp.toPx()),
                        labelPaint,
                    )
                }

                val points = clip.automationPoints
                if (points.size >= 2) {
                    val strokePath = Path()
                    val fillPath = Path()
                    val firstX = (points.first().pos / clip.loopTicks * size.width).toFloat()
                    val firstY = ((1.0 - points.first().value) * size.height).toFloat()
                    strokePath.moveTo(firstX, firstY)
                    fillPath.moveTo(firstX, size.height)
                    fillPath.lineTo(firstX, firstY)

                    for (index in 1 until points.size) {
                        val previous = points[index - 1]
                        val current = points[index]
                        for (step in 1..32) {
                            val fraction = step / 32f
                            val value = automationCurveValue(
                                previous.value,
                                current.value,
                                previous.shape,
                                previous.tension,
                                fraction,
                            )
                            val tick = previous.pos.toDouble() +
                                (current.pos - previous.pos).toDouble() * fraction
                            val x = (tick / clip.loopTicks * size.width).toFloat()
                            val y = ((1.0 - value) * size.height).toFloat()
                            strokePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                    }

                    val lastX = (points.last().pos / clip.loopTicks * size.width).toFloat()
                    fillPath.lineTo(lastX, size.height)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                scheme.primary.copy(alpha = 0.28f),
                                scheme.primary.copy(alpha = 0.02f),
                            ),
                        ),
                    )
                    drawPath(
                        path = strokePath,
                        color = scheme.primary,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                points.forEachIndexed { index, point ->
                    val center = Offset(
                        (point.pos / clip.loopTicks * size.width).toFloat(),
                        ((1.0 - point.value) * size.height).toFloat(),
                    )
                    val isSelected = index == selectedPoint
                    if (isSelected) {
                        drawCircle(
                            color = scheme.tertiary.copy(alpha = 0.28f),
                            radius = 14.dp.toPx(),
                            center = center,
                        )
                    }
                    drawCircle(
                        color = if (isSelected) scheme.tertiary else scheme.primary,
                        radius = if (isSelected) 7.5.dp.toPx() else 5.5.dp.toPx(),
                        center = center,
                    )
                }
            }
        }

        val point = clip.automationPoints.getOrNull(selectedPoint)
        if (point != null) {
            var value by remember(clip.id, selectedPoint, point.value) { mutableFloatStateOf(point.value) }
            var shape by remember(clip.id, selectedPoint, point.shape) { mutableStateOf(point.shape) }
            var tension by remember(clip.id, selectedPoint, point.tension) { mutableIntStateOf(point.tension) }

            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = scheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Point ${selectedPoint + 1}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${point.pos} ticks",
                                style = monoLabelStyle(MaterialTheme.typography.labelSmall),
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                EngineBridge.send(
                                    JSONObject()
                                        .put("type", "deleteAutomationPoint")
                                        .put("channelId", track.channelId)
                                        .put("lane", track.lane)
                                        .put("clipId", clip.id)
                                        .put("pointIndex", selectedPoint),
                                    onError,
                                )
                                selectedPoint = -1
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("automation_delete_point"),
                        ) {
                            Icon(StudioIcons.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Delete")
                        }
                    }

                    Row(Modifier.fillMaxWidth()) {
                        Text("Value", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                        Text(
                            "${(value * 100f).toInt()}%",
                            style = monoLabelStyle(MaterialTheme.typography.labelMedium),
                            color = scheme.primary,
                        )
                    }
                    Slider(
                        value = value,
                        onValueChange = { value = it },
                        onValueChangeFinished = {
                            EngineBridge.sendAutomationUpdate(
                                track, clip, selectedPoint, value, shape, tension, onError,
                            )
                        },
                    )

                    val shapes = listOf("linear", "square", "smooth", "stairs")
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        shapes.forEachIndexed { idx, next ->
                            SegmentedButton(
                                selected = shape == next,
                                onClick = {
                                    shape = next
                                    EngineBridge.sendAutomationUpdate(
                                        track, clip, selectedPoint, value, next, tension, onError,
                                    )
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = shapes.size),
                                label = {
                                    Text(
                                        text = next.replaceFirstChar { it.uppercase() },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }
                    }

                    Row(Modifier.fillMaxWidth()) {
                        Text("Tension", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                        Text(
                            "$tension%",
                            style = monoLabelStyle(MaterialTheme.typography.labelMedium),
                            color = scheme.primary,
                        )
                    }
                    Slider(
                        value = tension.toFloat(),
                        valueRange = 0f..100f,
                        steps = 99,
                        onValueChange = { tension = it.roundToInt() },
                        onValueChangeFinished = {
                            EngineBridge.sendAutomationUpdate(
                                track, clip, selectedPoint, value, shape, tension, onError,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun AudioClipEditor(
    track: TrackSnapshot.Track,
    clip: TrackSnapshot.Clip,
    onError: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (clip.sampleName.isBlank()) {
            StudioEmptyState(
                icon = StudioIcons.AudioWave,
                title = "No loaded sample",
                subtitle = "Assign an audio sample to ${track.name} to edit its length and direction.",
                modifier = Modifier.fillMaxWidth(),
            )
            return@Column
        }

        val maxBeats = (if (clip.sourceLengthBeats > 0.0) {
            clip.sourceLengthBeats
        } else {
            clip.loopTicks / TICKS_PER_BEAT
        }).toFloat().coerceIn(0.5f, 65_536f)
        var visibleLength by remember(clip.id, clip.visibleLengthBeats, clip.sourceLengthBeats) {
            val effectiveLength = when {
                clip.visibleLengthBeats > 0.0 -> clip.visibleLengthBeats
                clip.sourceLengthBeats > 0.0 -> clip.sourceLengthBeats
                else -> clip.loopTicks / TICKS_PER_BEAT
            }
            mutableFloatStateOf(effectiveLength.toFloat().coerceIn(0.25f, maxBeats))
        }

        ElevatedCard(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.elevatedCardColors(containerColor = scheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = scheme.primaryContainer,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                StudioIcons.AudioWave,
                                contentDescription = null,
                                tint = scheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = clip.sampleName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Source · ${"%.2f".format(clip.sourceLengthBeats)} beats",
                            style = monoLabelStyle(MaterialTheme.typography.labelSmall),
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }

                // Stylized audio clip trim indicator bar
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(scheme.surfaceContainerLowest),
                ) {
                    val bars = 48
                    val step = size.width / bars
                    val ratio = (visibleLength / maxBeats).coerceIn(0f, 1f)
                    val activeLimit = if (clip.reverse) ((1f - ratio) * bars).toInt() else (ratio * bars).toInt()
                    for (i in 0 until bars) {
                        val t = if (clip.reverse) (bars - 1 - i) / bars.toFloat() else i / bars.toFloat()
                        val amp = (0.2f + 0.72f * kotlin.math.abs(sin(t * 14f) * sin(t * 5.3f + 0.7f)))
                        val h = amp * (size.height - 16.dp.toPx())
                        val isActive = if (clip.reverse) i >= activeLimit else i <= activeLimit
                        drawRoundRect(
                            color = if (isActive) scheme.primary else scheme.outlineVariant.copy(alpha = 0.45f),
                            topLeft = Offset(i * step + 2f, (size.height - h) / 2f),
                            size = Size((step - 4f).coerceAtLeast(2f), h),
                            cornerRadius = CornerRadius(2.dp.toPx()),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        Text("Visible length", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(
                            "${"%.2f".format(visibleLength)} beats",
                            style = monoLabelStyle(MaterialTheme.typography.labelMedium),
                            color = scheme.primary,
                        )
                    }
                    Slider(
                        value = visibleLength,
                        valueRange = 0.25f..maxBeats,
                        onValueChange = { visibleLength = it },
                        onValueChangeFinished = {
                            EngineBridge.send(
                                JSONObject()
                                    .put("type", "setAudioClip")
                                    .put("channelId", track.channelId)
                                    .put("lane", track.lane)
                                    .put("clipId", clip.id)
                                    .put("visibleLengthBeats", visibleLength),
                                onError,
                            )
                        },
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Reverse sample", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Play audio clip backwards inside this region",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = clip.reverse,
                        onCheckedChange = { reverse ->
                            EngineBridge.send(
                                JSONObject()
                                    .put("type", "setAudioClip")
                                    .put("channelId", track.channelId)
                                    .put("lane", track.lane)
                                    .put("clipId", clip.id)
                                    .put("reverse", reverse),
                                onError,
                            )
                        },
                        modifier = Modifier.testTag("audio_clip_reverse_switch"),
                    )
                }
            }
        }
    }
}
