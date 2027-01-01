package dev.daijro.honeydew.ui.screens

import android.graphics.Paint
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.daijro.honeydew.data.EngineBridge
import dev.daijro.honeydew.data.TICKS_PER_BEAT
import dev.daijro.honeydew.data.TrackSnapshot
import dev.daijro.honeydew.ui.components.StudioEmptyState
import dev.daijro.honeydew.ui.components.StudioIcons
import dev.daijro.honeydew.ui.theme.monoLabelStyle
import dev.daijro.honeydew.ui.theme.trackAccentColor
import org.json.JSONObject
import kotlin.math.floor

@Composable
fun TracksScreen(
    song: TrackSnapshot,
    selectedTrackIndex: Int,
    selectedClip: TrackSnapshot.ClipRef?,
    scrollBeats: Float,
    pixelsPerBeat: Float,
    onSelectTrack: (Int) -> Unit,
    onSelectClip: (TrackSnapshot.Track, TrackSnapshot.Clip, Boolean) -> Unit,
    onScroll: (Float) -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onOpenEditor: () -> Unit,
    onAddTrackKind: (String) -> Unit,
    onError: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val headerWidth = when {
            maxWidth < 400.dp -> 108.dp
            maxWidth < 680.dp -> 132.dp
            else -> 156.dp
        }
        val rowHeight = if (maxHeight < 480.dp) 68.dp else 80.dp

        Column(Modifier.fillMaxSize()) {
            PlaylistToolbar(
                song = song,
                selectedClip = selectedClip,
                scrollBeats = scrollBeats,
                onZoomIn = onZoomIn,
                onZoomOut = onZoomOut,
                onJumpPlayhead = {
                    val beat = (song.tick / TICKS_PER_BEAT).toFloat()
                    onScroll((beat - 2f).coerceAtLeast(0f))
                },
                onOpenEditor = onOpenEditor,
            )

            if (song.tracks.isEmpty()) {
                StudioEmptyState(
                    icon = StudioIcons.Tracks,
                    title = "No tracks yet",
                    subtitle = "Add a synth, drum kit, or audio lane to start arranging your song.",
                    action = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(
                                onClick = { onAddTrackKind("synth") },
                                label = { Text("Synth") },
                                leadingIcon = {
                                    Icon(StudioIcons.MusicNote, null, Modifier.size(18.dp))
                                },
                            )
                            AssistChip(
                                onClick = { onAddTrackKind("drums") },
                                label = { Text("Drums") },
                                leadingIcon = {
                                    Icon(StudioIcons.DrumPad, null, Modifier.size(18.dp))
                                },
                            )
                            AssistChip(
                                onClick = { onAddTrackKind("audio") },
                                label = { Text("Audio") },
                                leadingIcon = {
                                    Icon(StudioIcons.AudioWave, null, Modifier.size(18.dp))
                                },
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                TimelineRuler(
                    song = song,
                    headerWidth = headerWidth,
                    scrollBeats = scrollBeats,
                    pixelsPerBeat = pixelsPerBeat,
                    onSeekTick = { tick ->
                        EngineBridge.send(JSONObject().put("type", "seek").put("tick", tick), onError)
                    },
                    onScroll = onScroll,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(song.tracks, key = { _, track -> track.key }) { index, track ->
                        TrackLaneRow(
                            song = song,
                            track = track,
                            headerWidth = headerWidth,
                            rowHeight = rowHeight,
                            selected = selectedTrackIndex == index,
                            selectedClip = selectedClip,
                            scrollBeats = scrollBeats,
                            pixelsPerBeat = pixelsPerBeat,
                            onSelectTrack = { onSelectTrack(index) },
                            onSelectClip = onSelectClip,
                            onScroll = onScroll,
                            onError = onError,
                        )
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
private fun PlaylistToolbar(
    song: TrackSnapshot,
    selectedClip: TrackSnapshot.ClipRef?,
    scrollBeats: Float,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onJumpPlayhead: () -> Unit,
    onOpenEditor: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "${song.tracks.size} tracks",
                style = monoLabelStyle(MaterialTheme.typography.labelMedium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            if (scrollBeats > 0.5f) {
                TextButton(
                    onClick = onJumpPlayhead,
                    modifier = Modifier.testTag("playlist_jump_playhead"),
                ) {
                    Text("Follow", maxLines = 1)
                }
            }
            if (selectedClip != null) {
                TextButton(
                    onClick = onOpenEditor,
                    modifier = Modifier.testTag("playlist_open_editor"),
                ) {
                    Text("Edit clip", maxLines = 1)
                }
            }
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = onZoomOut,
                modifier = Modifier.testTag("playlist_zoom_out"),
            ) {
                Icon(
                    imageVector = StudioIcons.ZoomOut,
                    contentDescription = "Zoom out timeline",
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = onZoomIn,
                modifier = Modifier.testTag("playlist_zoom_in"),
            ) {
                Icon(
                    imageVector = StudioIcons.ZoomIn,
                    contentDescription = "Zoom in timeline",
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun TimelineRuler(
    song: TrackSnapshot,
    headerWidth: Dp,
    scrollBeats: Float,
    pixelsPerBeat: Float,
    onSeekTick: (Long) -> Unit,
    onScroll: (Float) -> Unit,
) {
    val onSurfaceVar = MaterialTheme.colorScheme.onSurfaceVariant
    val outline = MaterialTheme.colorScheme.outlineVariant
    val surface = MaterialTheme.colorScheme.surfaceContainerLow
    val playheadColor = MaterialTheme.colorScheme.error

    val latestScroll by rememberUpdatedState(scrollBeats)
    val latestPxPerBeat by rememberUpdatedState(pixelsPerBeat)
    val latestOnSeek by rememberUpdatedState(onSeekTick)
    val latestOnScroll by rememberUpdatedState(onScroll)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .background(surface),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(headerWidth)
                .fillMaxHeight()
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = "BAR",
                style = monoLabelStyle(MaterialTheme.typography.labelSmall),
                color = onSurfaceVar,
            )
        }
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .pointerInput(Unit) {
                    detectTapGestures { tap ->
                        val beat = (latestScroll + tap.x / latestPxPerBeat).coerceAtLeast(0f)
                        latestOnSeek((beat * TICKS_PER_BEAT).toLong())
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        latestOnScroll((latestScroll - drag.x / latestPxPerBeat).coerceAtLeast(0f))
                    }
                },
        ) {
            val barWidth = song.safeBeatsPerBar * pixelsPerBeat
            val firstBar = (scrollBeats / song.safeBeatsPerBar).toInt().coerceAtLeast(0)
            val count = (size.width / barWidth).toInt() + 3
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = onSurfaceVar.toArgb()
                textSize = 11.sp.toPx()
                isFakeBoldText = true
            }
            for (bar in firstBar until firstBar + count) {
                val x = (bar * song.safeBeatsPerBar - scrollBeats) * pixelsPerBeat
                if (x < -barWidth) continue
                drawLine(outline, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                drawContext.canvas.nativeCanvas.drawText(
                    "${bar + 1}",
                    x + 6.dp.toPx(),
                    size.height * 0.64f,
                    labelPaint,
                )
            }
            val playheadX = ((song.tick / TICKS_PER_BEAT - scrollBeats.toDouble()) * pixelsPerBeat).toFloat()
            if (playheadX in 0f..size.width) {
                val triangle = Path().apply {
                    moveTo(playheadX - 6.dp.toPx(), 0f)
                    lineTo(playheadX + 6.dp.toPx(), 0f)
                    lineTo(playheadX, 9.dp.toPx())
                    close()
                }
                drawPath(triangle, color = playheadColor)
                drawLine(playheadColor, Offset(playheadX, 0f), Offset(playheadX, size.height), 2.dp.toPx())
            }
        }
    }
}

@Composable
private fun TrackLaneRow(
    song: TrackSnapshot,
    track: TrackSnapshot.Track,
    headerWidth: Dp,
    rowHeight: Dp,
    selected: Boolean,
    selectedClip: TrackSnapshot.ClipRef?,
    scrollBeats: Float,
    pixelsPerBeat: Float,
    onSelectTrack: () -> Unit,
    onSelectClip: (TrackSnapshot.Track, TrackSnapshot.Clip, Boolean) -> Unit,
    onScroll: (Float) -> Unit,
    onError: (String?) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = trackAccentColor(track.channelId, scheme)
    val headerBg by animateColorAsState(
        targetValue = if (selected) scheme.secondaryContainer else scheme.surfaceContainerLow,
        animationSpec = spring(),
        label = "track_header_bg",
    )
    val laneBg by animateColorAsState(
        targetValue = if (selected) scheme.surfaceContainerHigh.copy(alpha = 0.65f) else scheme.surfaceContainerLowest,
        animationSpec = spring(),
        label = "track_lane_bg",
    )
    val lineColor = scheme.outlineVariant.copy(alpha = 0.65f)
    val beatLineColor = scheme.outlineVariant.copy(alpha = 0.28f)
    val playheadColor = scheme.error
    val clipContentColor = scheme.onPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight),
    ) {
        Row(
            modifier = Modifier
                .width(headerWidth)
                .fillMaxHeight()
                .background(headerBg)
                .clickable(onClick = onSelectTrack)
                .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(accent),
            )
            Spacer(Modifier.width(8.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = track.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = StudioIcons.forTrackKind(track.kind),
                        contentDescription = track.kind,
                        tint = accent,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = track.label.ifBlank { track.kind.replaceFirstChar { it.uppercase() } },
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        val latestScroll by rememberUpdatedState(scrollBeats)
        val latestPxPerBeat by rememberUpdatedState(pixelsPerBeat)
        val latestTrack by rememberUpdatedState(track)
        val latestSong by rememberUpdatedState(song)
        val latestSelectedClip by rememberUpdatedState(selectedClip)
        val latestOnSelectTrack by rememberUpdatedState(onSelectTrack)
        val latestOnSelectClip by rememberUpdatedState(onSelectClip)
        val latestOnScroll by rememberUpdatedState(onScroll)
        val latestOnError by rememberUpdatedState(onError)

        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(laneBg)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { point ->
                            latestOnSelectTrack()
                            val currentTrack = latestTrack
                            val currentSong = latestSong
                            val beat = (latestScroll + point.x / latestPxPerBeat).coerceAtLeast(0f)
                            val tickAtTap = (beat * TICKS_PER_BEAT).toLong().coerceAtLeast(0L)
                            val bar = floor(beat / currentSong.safeBeatsPerBar).toLong()
                            val start = bar * currentSong.ticksPerBar
                            val hitClip = currentTrack.clips.firstOrNull {
                                tickAtTap >= it.startTick && tickAtTap < it.startTick + it.visibleTicks
                            }
                            if (hitClip != null) {
                                val sel = latestSelectedClip
                                val alreadySelected = sel?.channelId == currentTrack.channelId &&
                                    sel.lane == currentTrack.lane &&
                                    sel.clipId == hitClip.id
                                latestOnSelectClip(currentTrack, hitClip, alreadySelected)
                                EngineBridge.send(
                                    JSONObject().put("type", "seek").put("tick", tickAtTap),
                                    latestOnError,
                                )
                            } else if (currentTrack.kind in setOf("notes", "drums", "audio")) {
                                EngineBridge.send(
                                    JSONObject()
                                        .put("type", "addClip")
                                        .put("channelId", currentTrack.channelId)
                                        .put("lane", currentTrack.lane)
                                        .put("startTick", start),
                                    latestOnError,
                                )
                            }
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        latestOnScroll((latestScroll - drag.x / latestPxPerBeat).coerceAtLeast(0f))
                    }
                },
        ) {
            val firstBar = (scrollBeats / song.safeBeatsPerBar).toInt().coerceAtLeast(0)
            val barWidth = song.safeBeatsPerBar * pixelsPerBeat
            val count = (size.width / barWidth).toInt() + 3

            for (bar in firstBar until firstBar + count) {
                val barX = (bar * song.safeBeatsPerBar - scrollBeats) * pixelsPerBeat
                drawLine(lineColor, Offset(barX, 0f), Offset(barX, size.height), 1.dp.toPx())
                if (pixelsPerBeat >= 18f) {
                    for (beatInBar in 1 until song.safeBeatsPerBar) {
                        val bx = barX + beatInBar * pixelsPerBeat
                        drawLine(beatLineColor, Offset(bx, 0f), Offset(bx, size.height), 0.7.dp.toPx())
                    }
                }
            }

            val vPad = 8.dp.toPx()
            val clipHeight = (size.height - vPad * 2f).coerceAtLeast(8f)
            val samplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = clipContentColor.toArgb()
                textSize = 10.sp.toPx()
            }

            for (clip in track.clips) {
                val leftBeat = clip.startTick / TICKS_PER_BEAT
                val left = ((leftBeat - scrollBeats.toDouble()) * pixelsPerBeat).toFloat()
                val width = (clip.visibleTicks / TICKS_PER_BEAT * pixelsPerBeat.toDouble())
                    .toFloat()
                    .coerceAtLeast(10.dp.toPx())
                if (left + width < 0f || left > size.width) continue

                val isSelectedClip = selectedClip?.channelId == track.channelId &&
                    selectedClip.lane == track.lane &&
                    selectedClip.clipId == clip.id

                val clipLeft = left + 2.dp.toPx()
                val clipWidth = (width - 4.dp.toPx()).coerceAtLeast(4f)
                val radius = CornerRadius(10.dp.toPx())

                drawRoundRect(
                    color = accent.copy(alpha = if (isSelectedClip) 0.96f else 0.78f),
                    topLeft = Offset(clipLeft, vPad),
                    size = Size(clipWidth, clipHeight),
                    cornerRadius = radius,
                )

                // Mini content previews inside each clip type
                when {
                    clip.notes.isNotEmpty() -> {
                        val innerH = (clipHeight - 10.dp.toPx()).coerceAtLeast(4f)
                        val pitchRow = innerH / 48f
                        for (note in clip.notes) {
                            val nx = clipLeft + (note.pos / TICKS_PER_BEAT * pixelsPerBeat.toDouble()).toFloat()
                            if (nx > clipLeft + clipWidth) continue
                            val nw = (note.lengthTicks / TICKS_PER_BEAT * pixelsPerBeat.toDouble())
                                .toFloat()
                                .coerceAtLeast(2.5.dp.toPx())
                                .coerceAtMost((clipLeft + clipWidth - nx).coerceAtLeast(2f))
                            val ny = vPad + clipHeight - 5.dp.toPx() - (note.key.coerceIn(36, 84) - 36) * pitchRow
                            drawRoundRect(
                                color = clipContentColor.copy(alpha = 0.9f),
                                topLeft = Offset(nx, ny),
                                size = Size(nw, maxOf(2.5f, pitchRow * 0.7f)),
                                cornerRadius = CornerRadius(1.5.dp.toPx()),
                            )
                        }
                    }
                    clip.drumHits.isNotEmpty() -> {
                        val loop = clip.loopTicks.coerceAtLeast(1.0)
                        for (hit in clip.drumHits) {
                            val frac = (hit.pos / loop).toFloat().coerceIn(0f, 1f)
                            val dx = clipLeft + 4.dp.toPx() + frac * (clipWidth - 8.dp.toPx()).coerceAtLeast(1f)
                            val dy = vPad + 6.dp.toPx() + (hit.pad.coerceIn(0, 15) / 15f) * (clipHeight - 12.dp.toPx())
                            drawCircle(
                                color = clipContentColor.copy(alpha = 0.88f),
                                radius = 2.2.dp.toPx(),
                                center = Offset(dx, dy),
                            )
                        }
                    }
                    clip.automationPoints.size >= 2 -> {
                        val loop = clip.loopTicks.coerceAtLeast(1.0)
                        val curvePath = Path()
                        clip.automationPoints.forEachIndexed { idx, pt ->
                            val px = clipLeft + (pt.pos / loop).toFloat().coerceIn(0f, 1f) * clipWidth
                            val py = vPad + (1f - pt.value.coerceIn(0f, 1f)) * (clipHeight - 8.dp.toPx()) + 4.dp.toPx()
                            if (idx == 0) curvePath.moveTo(px, py) else curvePath.lineTo(px, py)
                        }
                        drawPath(
                            path = curvePath,
                            color = clipContentColor.copy(alpha = 0.92f),
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                    clip.sampleName.isNotBlank() && clipWidth > 42.dp.toPx() -> {
                        drawContext.canvas.nativeCanvas.drawText(
                            clip.sampleName.take(18),
                            clipLeft + 6.dp.toPx(),
                            vPad + clipHeight * 0.6f,
                            samplePaint,
                        )
                    }
                }

                if (isSelectedClip) {
                    drawRoundRect(
                        color = scheme.onSurface,
                        topLeft = Offset(clipLeft, vPad),
                        size = Size(clipWidth, clipHeight),
                        cornerRadius = radius,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }

            val playheadX = ((song.tick / TICKS_PER_BEAT - scrollBeats.toDouble()) * pixelsPerBeat).toFloat()
            if (playheadX in 0f..size.width) {
                drawLine(playheadColor, Offset(playheadX, 0f), Offset(playheadX, size.height), 2.dp.toPx())
            }
            drawLine(lineColor, Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f), 1.dp.toPx())
        }
    }
}
