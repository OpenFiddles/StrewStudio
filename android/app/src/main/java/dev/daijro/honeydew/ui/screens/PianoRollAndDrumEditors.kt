package dev.daijro.honeydew.ui.screens

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.daijro.honeydew.data.EngineBridge
import dev.daijro.honeydew.data.TICKS_PER_BEAT
import dev.daijro.honeydew.data.TICKS_PER_QUARTER
import dev.daijro.honeydew.data.TrackSnapshot
import dev.daijro.honeydew.data.isNaturalMidiKey
import dev.daijro.honeydew.data.midiNoteName
import dev.daijro.honeydew.ui.components.StudioEmptyState
import dev.daijro.honeydew.ui.components.StudioIcons
import dev.daijro.honeydew.ui.theme.monoLabelStyle
import org.json.JSONObject
import kotlin.math.ceil

@Composable
fun PianoRollEditor(
    song: TrackSnapshot,
    track: TrackSnapshot.Track,
    clip: TrackSnapshot.Clip,
    onError: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedNote by remember(clip.id) { mutableStateOf<TrackSnapshot.Note?>(null) }
    val scheme = MaterialTheme.colorScheme
    val rowCount = 49 // MIDI 36 (C2) to 84 (C6)
    val rowHeight = 14.dp
    val canvasHeight = rowHeight * rowCount
    val beats = (clip.loopTicks / TICKS_PER_BEAT).coerceAtLeast(1.0)
    val gridWidth = (beats * 64.0).toFloat().coerceIn(320f, 3600f).dp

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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = track.name,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "${clip.notes.size} notes  ·  ${"%.1f".format(beats)} beats  ·  Tap grid to add",
                        style = monoLabelStyle(MaterialTheme.typography.labelSmall),
                        color = scheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    enabled = selectedNote != null,
                    onClick = {
                        selectedNote?.let { note ->
                            EngineBridge.send(
                                JSONObject()
                                    .put("type", "deleteNote")
                                    .put("channelId", track.channelId)
                                    .put("lane", track.lane)
                                    .put("clipId", clip.id)
                                    .put("pos", note.pos)
                                    .put("key", note.key),
                                onError,
                            )
                            selectedNote = null
                        }
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("piano_roll_delete_note"),
                ) {
                    Icon(StudioIcons.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(selectedNote?.let { midiNoteName(it.key) } ?: "Delete")
                }
            }
        }

        if (clip.loopTicks <= 0.0) {
            StudioEmptyState(
                icon = StudioIcons.Editor,
                title = "Empty loop",
                subtitle = "This clip does not have an editable note loop yet.",
                modifier = Modifier.fillMaxWidth(),
            )
            return@Column
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = scheme.surfaceContainerLowest,
            tonalElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp)),
        ) {
            Row(Modifier.fillMaxWidth()) {
                // Fixed pitch key rail on the left
                Canvas(
                    modifier = Modifier
                        .width(46.dp)
                        .height(canvasHeight),
                ) {
                    val rowPx = size.height / rowCount
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        textSize = 9.5.sp.toPx()
                    }
                    for (index in 0 until rowCount) {
                        val key = 84 - index
                        val natural = isNaturalMidiKey(key)
                        val isC = key % 12 == 0
                        drawRect(
                            color = if (natural) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest,
                            topLeft = Offset(0f, index * rowPx),
                            size = Size(size.width, rowPx),
                        )
                        drawLine(
                            color = scheme.outlineVariant.copy(alpha = 0.55f),
                            start = Offset(0f, index * rowPx),
                            end = Offset(size.width, index * rowPx),
                            strokeWidth = if (isC) 1.2.dp.toPx() else 0.5.dp.toPx(),
                        )
                        if (isC || key % 12 == 5 || natural) {
                            paint.color = if (isC) scheme.primary.toArgb() else scheme.onSurfaceVariant.toArgb()
                            paint.isFakeBoldText = isC
                            if (isC || key % 12 == 5 || key % 12 == 9) {
                                drawContext.canvas.nativeCanvas.drawText(
                                    midiNoteName(key),
                                    6.dp.toPx(),
                                    index * rowPx + rowPx * 0.74f,
                                    paint,
                                )
                            }
                        }
                    }
                }

                // Horizontally scrollable note grid
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                ) {
                    Canvas(
                        modifier = Modifier
                            .width(gridWidth)
                            .height(canvasHeight)
                            .pointerInput(track.channelId, track.lane, clip.id, clip.loopTicks, clip.notes) {
                                detectTapGestures { point ->
                                    val rowPx = size.height / rowCount.toFloat()
                                    val midiKey = (84 - (point.y / rowPx).toInt()).coerceIn(36, 84)
                                    val tapTick = point.x / size.width * clip.loopTicks
                                    val hit = clip.notes.firstOrNull { note ->
                                        val left = note.pos.toDouble()
                                        val right = left + note.lengthTicks.coerceAtLeast(TICKS_PER_QUARTER.toDouble())
                                        note.key == midiKey && tapTick in left..right
                                    }
                                    if (hit != null) {
                                        selectedNote = hit
                                        return@detectTapGestures
                                    }
                                    selectedNote = null
                                    val snapTicks = TICKS_PER_QUARTER.toDouble()
                                    val pos = ((tapTick / snapTicks).toLong() * TICKS_PER_QUARTER.toLong())
                                    if (pos.toDouble() < clip.loopTicks) {
                                        EngineBridge.send(
                                            JSONObject()
                                                .put("type", "addNote")
                                                .put("channelId", track.channelId)
                                                .put("lane", track.lane)
                                                .put("clipId", clip.id)
                                                .put("pos", pos)
                                                .put("key", midiKey),
                                            onError,
                                        )
                                    }
                                }
                            },
                    ) {
                        val rowPx = size.height / rowCount
                        for (index in 0 until rowCount) {
                            val key = 84 - index
                            val natural = isNaturalMidiKey(key)
                            drawRect(
                                color = if (natural) scheme.surfaceContainerLow else scheme.surfaceContainerLowest,
                                topLeft = Offset(0f, index * rowPx),
                                size = Size(size.width, rowPx),
                            )
                            drawLine(
                                color = scheme.outlineVariant.copy(alpha = if (key % 12 == 0) 0.7f else 0.3f),
                                start = Offset(0f, index * rowPx),
                                end = Offset(size.width, index * rowPx),
                                strokeWidth = if (key % 12 == 0) 1.dp.toPx() else 0.5.dp.toPx(),
                            )
                        }
                        val subdivisions = beats.toInt().coerceAtMost(128)
                        for (beat in 0..subdivisions) {
                            val x = (beat / beats * size.width).toFloat()
                            val isBar = beat % song.safeBeatsPerBar == 0
                            drawLine(
                                color = scheme.outlineVariant.copy(alpha = if (isBar) 0.85f else 0.4f),
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = if (isBar) 1.5.dp.toPx() else 0.7.dp.toPx(),
                            )
                        }
                        val relTick = song.tick - clip.startTick
                        if (relTick in 0L..clip.loopTicks.toLong()) {
                            val px = (relTick / clip.loopTicks * size.width).toFloat()
                            drawLine(scheme.error, Offset(px, 0f), Offset(px, size.height), 1.8.dp.toPx())
                        }
                        for (note in clip.notes) {
                            if (note.key !in 36..84) continue
                            val x = (note.pos / clip.loopTicks * size.width).toFloat()
                            val w = (note.lengthTicks / clip.loopTicks * size.width)
                                .toFloat()
                                .coerceAtLeast(6.dp.toPx())
                                .coerceAtMost((size.width - x).coerceAtLeast(4f))
                            val y = (84 - note.key) * rowPx
                            val isSel = note == selectedNote
                            drawRoundRect(
                                color = if (isSel) scheme.tertiary else scheme.primary,
                                topLeft = Offset(x + 1f, y + 1f),
                                size = Size((w - 2f).coerceAtLeast(3f), (rowPx - 2f).coerceAtLeast(3f)),
                                cornerRadius = CornerRadius(3.dp.toPx()),
                            )
                            if (isSel) {
                                drawRoundRect(
                                    color = scheme.onTertiary,
                                    topLeft = Offset(x + 1f, y + 1f),
                                    size = Size((w - 2f).coerceAtLeast(3f), (rowPx - 2f).coerceAtLeast(3f)),
                                    cornerRadius = CornerRadius(3.dp.toPx()),
                                    style = Stroke(1.5.dp.toPx()),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DrumPatternEditor(
    song: TrackSnapshot,
    track: TrackSnapshot.Track,
    clip: TrackSnapshot.Clip,
    onError: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val stepTicks = TICKS_PER_QUARTER.toDouble()
    val columns = ceil(clip.loopTicks / stepTicks).toInt().coerceIn(1, 128)
    val cellWidth = 34.dp
    val cellHeight = 30.dp
    val padCount = 32
    val gridWidth = cellWidth * columns
    val gridHeight = cellHeight * padCount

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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(track.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${clip.drumHits.size} hits  ·  $columns steps  ·  Tap pad to toggle",
                        style = monoLabelStyle(MaterialTheme.typography.labelSmall),
                        color = scheme.onSurfaceVariant,
                    )
                }
                AssistChip(
                    onClick = {},
                    label = {
                        Text(
                            "${clip.drumHits.size}",
                            style = monoLabelStyle(MaterialTheme.typography.labelMedium),
                        )
                    },
                    leadingIcon = {
                        Icon(StudioIcons.DrumPad, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                )
            }
        }

        if (clip.loopTicks <= 0.0) {
            StudioEmptyState(
                icon = StudioIcons.DrumPad,
                title = "Empty drum loop",
                subtitle = "This clip does not have an editable drum pattern yet.",
                modifier = Modifier.fillMaxWidth(),
            )
            return@Column
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = scheme.surfaceContainerLowest,
            tonalElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp)),
        ) {
            Row(Modifier.fillMaxWidth()) {
                // Fixed numbered pad rail
                Canvas(
                    modifier = Modifier
                        .width(42.dp)
                        .height(gridHeight),
                ) {
                    val rowPx = size.height / padCount
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = scheme.onSurfaceVariant.toArgb()
                        textSize = 10.sp.toPx()
                        isFakeBoldText = true
                    }
                    for (pad in 0 until padCount) {
                        val bg = if (pad % 2 == 0) scheme.surfaceContainer else scheme.surfaceContainerLow
                        drawRect(bg, Offset(0f, pad * rowPx), Size(size.width, rowPx))
                        drawLine(
                            scheme.outlineVariant.copy(alpha = 0.45f),
                            Offset(0f, pad * rowPx),
                            Offset(size.width, pad * rowPx),
                            0.6.dp.toPx(),
                        )
                        drawContext.canvas.nativeCanvas.drawText(
                            "%02d".format(pad + 1),
                            11.dp.toPx(),
                            pad * rowPx + rowPx * 0.64f,
                            paint,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                ) {
                    Canvas(
                        modifier = Modifier
                            .width(gridWidth)
                            .height(gridHeight)
                            .pointerInput(track.channelId, track.lane, clip.id, columns) {
                                detectTapGestures { point ->
                                    val column = (point.x / size.width * columns).toInt().coerceIn(0, columns - 1)
                                    val pad = (point.y / (size.height / padCount)).toInt().coerceIn(0, padCount - 1)
                                    EngineBridge.send(
                                        JSONObject()
                                            .put("type", "toggleDrumHit")
                                            .put("channelId", track.channelId)
                                            .put("lane", track.lane)
                                            .put("clipId", clip.id)
                                            .put("pos", (column * stepTicks).toLong())
                                            .put("pad", pad),
                                        onError,
                                    )
                                }
                            },
                    ) {
                        val rowPx = size.height / padCount
                        val colPx = size.width / columns
                        val relStep = ((song.tick - clip.startTick) / stepTicks).toInt()
                        val hitSet = clip.drumHits.mapTo(HashSet()) { hit ->
                            ((hit.pos / stepTicks).toInt() to hit.pad)
                        }

                        for (col in 0 until columns) {
                            val groupTint = (col / 4) % 2 == 0
                            val bg = when {
                                relStep == col -> scheme.errorContainer.copy(alpha = 0.35f)
                                groupTint -> scheme.surfaceContainerLow
                                else -> scheme.surfaceContainerLowest
                            }
                            drawRect(bg, Offset(col * colPx, 0f), Size(colPx, size.height))
                        }

                        for (pad in 0 until padCount) {
                            for (col in 0 until columns) {
                                val active = (col to pad) in hitSet
                                val padLeft = col * colPx + 3.dp.toPx()
                                val padTop = pad * rowPx + 3.dp.toPx()
                                val padSize = Size(
                                    (colPx - 6.dp.toPx()).coerceAtLeast(4f),
                                    (rowPx - 6.dp.toPx()).coerceAtLeast(4f),
                                )
                                drawRoundRect(
                                    color = if (active) scheme.primary else scheme.surfaceContainerHigh.copy(alpha = 0.65f),
                                    topLeft = Offset(padLeft, padTop),
                                    size = padSize,
                                    cornerRadius = CornerRadius(6.dp.toPx()),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
