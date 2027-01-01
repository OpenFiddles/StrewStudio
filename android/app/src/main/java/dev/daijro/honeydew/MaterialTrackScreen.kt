package dev.daijro.honeydew

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import org.json.JSONException
import org.json.JSONObject
import kotlinx.coroutines.delay
import kotlin.math.pow
import kotlin.math.roundToInt

private const val TICKS_PER_BEAT = 128.0
private const val TICKS_PER_QUARTER = 32
private const val HEADER_WIDTH_DP = 132
private const val TRACK_HEIGHT_DP = 76

fun installMaterialTrackScreen(activity: HoneydewActivity) {
    val host = FrameLayout(activity)
    var legacyVisible by mutableStateOf(false)
    val restoreButton = Button(activity).apply {
        text = "Strewberry Studio"
        isAllCaps = false
        visibility = View.GONE
    }
    val view = ComposeView(activity).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        setContent {
            val dark = isSystemInDarkTheme()
            val colors = when {
                android.os.Build.VERSION.SDK_INT >= 31 && dark -> dynamicDarkColorScheme(activity)
                android.os.Build.VERSION.SDK_INT >= 31 -> dynamicLightColorScheme(activity)
                dark -> darkColorScheme()
                else -> lightColorScheme()
            }
            MaterialTheme(colorScheme = colors) {
                TrackScreen(activity, legacyVisible) { showLegacy ->
                    legacyVisible = showLegacy
                    visibility = if (showLegacy) View.GONE else View.VISIBLE
                    restoreButton.visibility = if (showLegacy) View.VISIBLE else View.GONE
                }
            }
        }
    }
    host.addView(
        view,
        FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT,
        ),
    )
    host.addView(
        restoreButton,
        FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.END,
        ),
    )
    restoreButton.setOnClickListener {
        HoneydewActivity.submitTrackAction(JSONObject().put("type", "showMaterial").toString())
        legacyVisible = false
        view.visibility = View.VISIBLE
        restoreButton.visibility = View.GONE
    }
    activity.addContentView(
        host,
        android.view.ViewGroup.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackScreen(
    activity: HoneydewActivity,
    initiallyLegacyVisible: Boolean,
    onLegacyVisibility: (Boolean) -> Unit,
) {
    var snapshot by remember { mutableStateOf<TrackSnapshot?>(null) }
    var readError by remember { mutableStateOf<String?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var selectedTrack by remember { mutableIntStateOf(0) }
    var scrollBeats by remember { mutableFloatStateOf(0f) }
    var pixelsPerBeat by remember { mutableFloatStateOf(24f) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var legacyVisible by remember { mutableStateOf(initiallyLegacyVisible) }
    var selectedClip by remember { mutableStateOf<TrackSnapshot.ClipRef?>(null) }
    var addTrackMenu by remember { mutableStateOf(false) }

    LaunchedEffect(activity) {
        while (true) {
            val json = HoneydewActivity.trackSnapshot()
            if (json == null || json == "null") {
                snapshot = null
                readError = null
            } else {
                try {
                    snapshot = TrackSnapshot.parse(json)
                    readError = null
                    val shouldShowLegacy = snapshot?.legacyUi == true
                    if (legacyVisible != shouldShowLegacy) {
                        legacyVisible = shouldShowLegacy
                        onLegacyVisibility(shouldShowLegacy)
                    }
                } catch (error: JSONException) {
                    readError = error.message ?: "The Rust track snapshot was invalid."
                }
            }
            delay(100)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            snapshot?.title?.ifBlank { "Untitled song" } ?: "Strewberry Studio",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        snapshot?.let {
                            Text(
                                "${it.tempo.toInt()} BPM  ·  ${it.beatsPerBar}/4",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                },
                actions = {
                    if (selectedTab == 0) {
                        TextButton(onClick = { pixelsPerBeat = (pixelsPerBeat * 1.25f).coerceAtMost(120f) }) {
                            Text("+")
                        }
                        TextButton(onClick = { pixelsPerBeat = (pixelsPerBeat / 1.25f).coerceAtLeast(8f) }) {
                            Text("−")
                        }
                    }
                    if (selectedTab == 0) {
                        Box {
                            TextButton(onClick = { addTrackMenu = true }) { Text("+ Track") }
                            DropdownMenu(
                                expanded = addTrackMenu,
                                onDismissRequest = { addTrackMenu = false },
                            ) {
                                listOf("synth" to "Synth", "drums" to "Drums", "audio" to "Audio", "record" to "Audio record")
                                    .forEach { (kind, label) ->
                                        DropdownMenuItem(
                                            text = { Text(label) },
                                            onClick = {
                                                addTrackMenu = false
                                                send(
                                                    activity,
                                                    JSONObject().put("type", "addTrack").put("kind", kind),
                                                ) { actionError = it }
                                            },
                                        )
                                    }
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            Column {
                ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 0.dp) {
                    listOf("Tracks", "Mixer", "Rack", "Project", "Settings", "Editor").forEachIndexed { index, label ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = { Text(label, maxLines = 1) },
                        )
                    }
                }
                TransportBar(activity, snapshot, selectedTrack) { actionError = it }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (readError != null || actionError != null) {
                Text(
                    readError ?: actionError.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            val song = snapshot
            if (song == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(readError?.let { "Track view unavailable: $it" } ?: "Opening project…")
                }
            } else when (selectedTab) {
                0 -> {
                Ruler(song, scrollBeats, pixelsPerBeat)
                LazyColumn(Modifier.fillMaxSize()) {
                    items(song.tracks, key = { "${it.channelId}:${it.lane}" }) { track ->
                        val index = song.tracks.indexOf(track)
                        TrackRow(
                            activity = activity,
                            song = song,
                            track = track,
                            selected = selectedTrack == index,
                            onSelect = { selectedTrack = index },
                            onSelectClip = { track, clip ->
                                selectedClip = TrackSnapshot.ClipRef(track.channelId, track.lane, clip.id)
                            },
                            scrollBeats = scrollBeats,
                            onScroll = { scrollBeats = it.coerceAtLeast(0f) },
                            pixelsPerBeat = pixelsPerBeat,
                            onActionError = { actionError = it },
                        )
                    }
                }
                }
                1 -> MixerScreen(activity, song) { actionError = it }
                2 -> RackScreen(activity, song.channels) { actionError = it }
                3 -> ProjectScreen(activity, song) { actionError = it }
                4 -> SettingsScreen(activity, song) { actionError = it }
                else -> EditorScreen(activity, song, selectedClip) { actionError = it }
            }
        }
    }
}

@Composable
private fun TransportBar(
    activity: HoneydewActivity,
    song: TrackSnapshot?,
    selectedTrack: Int,
    onError: (String?) -> Unit,
) {
    Surface(tonalElevation = 3.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = { send(activity, JSONObject().put("type", "togglePlay"), onError) },
            ) {
                Text(if (song?.playing == true) "Stop" else "Play")
            }
            Text(
                song?.let { "Bar ${it.tick / it.ticksPerBar + 1}" } ?: "Opening project…",
                style = MaterialTheme.typography.labelLarge,
            )
            Spacer(Modifier.weight(1f))
            TextButton(
                enabled = song?.tracks?.isNotEmpty() == true,
                onClick = {
                    val project = song ?: return@TextButton
                    val track = project.tracks.getOrNull(selectedTrack) ?: return@TextButton
                    if (track.kind !in setOf("notes", "drums", "audio")) {
                        onError("Choose a notes, drum, or audio track first.")
                    } else {
                        val end = track.clips.maxOfOrNull {
                            it.startTick + it.visibleTicks.toLong()
                        } ?: project.tick
                        val start = ((end + project.ticksPerBar - 1) / project.ticksPerBar) * project.ticksPerBar
                        send(
                            activity,
                            JSONObject()
                                .put("type", "addClip")
                                .put("channelId", track.channelId)
                                .put("lane", track.lane)
                                .put("startTick", start),
                            onError,
                        )
                    }
                },
            ) { Text("Add clip") }
        }
    }
}

@Composable
private fun MixerScreen(activity: HoneydewActivity, song: TrackSnapshot, onError: (String?) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(song.channels, key = { it.id }) { channel ->
            Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(channel.name, style = MaterialTheme.typography.titleMedium)
                    Text(channel.kind, style = MaterialTheme.typography.labelSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Level", modifier = Modifier.width(60.dp))
                        var level by remember(channel.id, channel.level) { mutableFloatStateOf(channel.level) }
                        Slider(
                            value = level,
                            onValueChange = { level = it },
                            onValueChangeFinished = {
                                send(
                                    activity,
                                    JSONObject().put("type", "setChannelParam")
                                        .put("channelId", channel.id).put("param", 0).put("value", level),
                                    onError,
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Pan", modifier = Modifier.width(60.dp))
                        var pan by remember(channel.id, channel.pan) { mutableFloatStateOf(channel.pan) }
                        Slider(
                            value = pan,
                            valueRange = -1f..1f,
                            onValueChange = { pan = it },
                            onValueChangeFinished = {
                                send(
                                    activity,
                                    JSONObject().put("type", "setChannelParam")
                                        .put("channelId", channel.id).put("param", 1).put("value", pan),
                                    onError,
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Mute")
                        Spacer(Modifier.weight(1f))
                        Switch(
                            checked = channel.muted,
                            onCheckedChange = {
                                send(
                                    activity,
                                    JSONObject().put("type", "setChannelParam")
                                        .put("channelId", channel.id).put("param", 2)
                                        .put("value", if (it) 1 else 0),
                                    onError,
                                )
                            },
                        )
                        Text("Solo")
                        Switch(
                            checked = channel.solo,
                            onCheckedChange = {
                                send(
                                    activity,
                                    JSONObject().put("type", "setChannelParam")
                                        .put("channelId", channel.id).put("param", 3)
                                        .put("value", if (it) 1 else 0),
                                    onError,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RackScreen(
    activity: HoneydewActivity,
    channels: List<TrackSnapshot.Channel>,
    onError: (String?) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(channels, key = { it.id }) { channel ->
            Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            channel.name,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        var addMenu by remember(channel.id) { mutableStateOf(false) }
                        Box {
                            TextButton(
                                enabled = channel.availableModules.isNotEmpty(),
                                onClick = { addMenu = true },
                            ) { Text("Add module") }
                            DropdownMenu(
                                expanded = addMenu,
                                onDismissRequest = { addMenu = false },
                            ) {
                                channel.availableModules.forEach { moduleType ->
                                    DropdownMenuItem(
                                        text = { Text(moduleType.title) },
                                        onClick = {
                                            addMenu = false
                                            send(
                                                activity,
                                                JSONObject()
                                                    .put("type", "addModule")
                                                    .put("channelId", channel.id)
                                                    .put("typeId", moduleType.typeId),
                                                onError,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                    if (channel.modules.isEmpty()) {
                        Text("No modules in this channel's rack.")
                    }
                    channel.modules.forEach { module ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    module.title,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                var presetMenu by remember(channel.id, module.instanceId) {
                                    mutableStateOf(false)
                                }
                                Box {
                                    TextButton(
                                        enabled = module.presets.isNotEmpty(),
                                        onClick = { presetMenu = true },
                                    ) { Text("Preset") }
                                    DropdownMenu(
                                        expanded = presetMenu,
                                        onDismissRequest = { presetMenu = false },
                                    ) {
                                        module.presets.forEach { preset ->
                                            DropdownMenuItem(
                                                text = { Text(preset) },
                                                onClick = {
                                                    presetMenu = false
                                                    send(
                                                        activity,
                                                        JSONObject()
                                                            .put("type", "loadBuiltinPreset")
                                                            .put("channelId", channel.id)
                                                            .put("instanceId", module.instanceId)
                                                            .put("presetName", preset),
                                                        onError,
                                                    )
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                            module.parameters.forEach { param ->
                                if (param.toggle) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(param.name, modifier = Modifier.weight(1f))
                                        Switch(
                                            checked = param.value >= 0.5f,
                                            onCheckedChange = { enabled ->
                                                sendModuleParam(
                                                    activity,
                                                    channel.id,
                                                    module.instanceId,
                                                    param.index,
                                                    if (enabled) 1f else 0f,
                                                    onError,
                                                )
                                            },
                                        )
                                    }
                                } else {
                                    var value by remember(
                                        channel.id,
                                        module.instanceId,
                                        param.index,
                                        param.value,
                                    ) { mutableFloatStateOf(param.value) }
                                    Text("${param.name} · ${param.display}")
                                    Slider(
                                        value = value,
                                        onValueChange = { value = it },
                                        onValueChangeFinished = {
                                            sendModuleParam(
                                                activity,
                                                channel.id,
                                                module.instanceId,
                                                param.index,
                                                value,
                                                onError,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun sendModuleParam(
    activity: HoneydewActivity,
    channelId: Int,
    instanceId: Int,
    paramIndex: Int,
    value: Float,
    onError: (String?) -> Unit,
) {
    send(
        activity,
        JSONObject()
            .put("type", "setModuleParam")
            .put("channelId", channelId)
            .put("instanceId", instanceId)
            .put("param", paramIndex)
            .put("value", value),
        onError,
    )
}

@Composable
private fun ProjectScreen(activity: HoneydewActivity, song: TrackSnapshot, onError: (String?) -> Unit) {
    var tempo by remember(song.tempo) { mutableFloatStateOf(song.tempo.toFloat()) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Project", style = MaterialTheme.typography.headlineSmall)
        Text(song.title.ifBlank { "Untitled song" })
        Text(if (song.modified) "Unsaved changes" else "Saved", style = MaterialTheme.typography.labelMedium)
        Text("Tempo · ${tempo.toInt()} BPM")
        Slider(
            value = tempo,
            valueRange = 10f..999f,
            onValueChange = { tempo = it },
            onValueChangeFinished = {
                send(activity, JSONObject().put("type", "setTempo").put("value", tempo), onError)
            },
        )
        OutlinedButton(onClick = {
            send(activity, JSONObject().put("type", "save"), onError)
        }) { Text("Save") }
        OutlinedButton(onClick = {
            send(activity, JSONObject().put("type", "saveAs"), onError)
        }) { Text("Save as…") }
        OutlinedButton(onClick = {
            send(activity, JSONObject().put("type", "open"), onError)
        }) { Text("Open project…") }
        OutlinedButton(onClick = {
            send(activity, JSONObject().put("type", "newSong"), onError)
        }) { Text("New song") }
        OutlinedButton(onClick = {
            send(activity, JSONObject().put("type", "showLegacy"), onError)
        }) { Text("More project tools") }
    }
}

@Composable
private fun SettingsScreen(activity: HoneydewActivity, song: TrackSnapshot, onError: (String?) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall)
        song.settings.forEach { (key, label, value) ->
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, modifier = Modifier.weight(1f))
                Switch(
                    checked = value,
                    onCheckedChange = {
                        send(
                            activity,
                            JSONObject().put("type", "setSetting").put("key", key).put("value", it),
                            onError,
                        )
                    },
                )
            }
        }
        OutlinedButton(onClick = {
            send(activity, JSONObject().put("type", "showLegacy"), onError)
        }) { Text("More settings") }
    }
}

@Composable
private fun EditorScreen(
    activity: HoneydewActivity,
    song: TrackSnapshot,
    selectedClip: TrackSnapshot.ClipRef?,
    onError: (String?) -> Unit,
) {
    val track = selectedClip?.let { ref ->
        song.tracks.firstOrNull { it.channelId == ref.channelId && it.lane == ref.lane }
    }
    when (track?.kind) {
        "notes" -> PianoRollScreen(activity, song, selectedClip, onError)
        "drums" -> DrumPatternScreen(activity, song, selectedClip, onError)
        "automation" -> AutomationEditorScreen(activity, selectedClip, track, onError)
        "audio" -> AudioClipEditorScreen(activity, selectedClip, track, onError)
        null -> Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Track editor", style = MaterialTheme.typography.headlineSmall)
            Text("Tap a clip on the playlist to open its native editor.")
        }
        else -> track?.let { selectedTrack ->
            Column(
                Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("${selectedTrack.name} editor", style = MaterialTheme.typography.headlineSmall)
                Text("This track type's full editor is available in More.")
                OutlinedButton(onClick = {
                    send(activity, JSONObject().put("type", "showLegacy"), onError)
                }) { Text("Open specialist editor") }
            }
        }
    }
}

@Composable
private fun AutomationEditorScreen(
    activity: HoneydewActivity,
    selectedClip: TrackSnapshot.ClipRef?,
    track: TrackSnapshot.Track?,
    onError: (String?) -> Unit,
) {
    val clip = track?.clips?.firstOrNull { it.id == selectedClip?.clipId }
    var selectedPoint by remember(clip?.id) { mutableIntStateOf(-1) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Automation editor", style = MaterialTheme.typography.headlineSmall)
        if (track == null || clip == null || track.kind != "automation") {
            Text("Tap an automation clip on the playlist to edit its control points.")
        } else if (clip.loopTicks <= 0.0) {
            Text("This clip has no editable loop.")
        } else {
            Text("${track.name} · ${clip.automationPoints.size} control points")
            Text("Tap the graph to add a point. Select a point to adjust its value.")
            val grid = MaterialTheme.colorScheme.outlineVariant
            val paper = MaterialTheme.colorScheme.surfaceVariant
            val line = MaterialTheme.colorScheme.primary
            val pointColor = MaterialTheme.colorScheme.tertiary
            Canvas(
                Modifier.fillMaxWidth()
                    .height(220.dp)
                    .background(paper)
                    .pointerInput(track.channelId, track.lane, clip.id, clip.loopTicks, clip.automationPoints) {
                        detectTapGestures { tap ->
                            val points = clip.automationPoints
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
                                dx * dx + dy * dy <= 20.dp.toPx() * 20.dp.toPx()
                            }
                            if (hit != null) {
                                selectedPoint = hit
                            } else {
                                val pos = (tap.x / size.width * clip.loopTicks)
                                    .toLong()
                                    .coerceIn(0, minOf(clip.loopTicks.toLong() - 1, 4_294_967_294L))
                                send(
                                    activity,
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
                for (step in 0..4) {
                    val y = step * size.height / 4f
                    drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                }
                val points = clip.automationPoints
                for (index in 1 until points.size) {
                    val previous = points[index - 1]
                    val current = points[index]
                    var last = Offset(
                        (previous.pos / clip.loopTicks * size.width).toFloat(),
                        ((1.0 - previous.value) * size.height).toFloat(),
                    )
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
                        val next = Offset(
                            (tick / clip.loopTicks * size.width).toFloat(),
                            ((1.0 - value) * size.height).toFloat(),
                        )
                        drawLine(line, last, next, 2.dp.toPx())
                        last = next
                    }
                }
                points.forEachIndexed { index, point ->
                    drawCircle(
                        color = if (index == selectedPoint) pointColor else line,
                        radius = if (index == selectedPoint) 7.dp.toPx() else 5.dp.toPx(),
                        center = Offset(
                            (point.pos / clip.loopTicks * size.width).toFloat(),
                            ((1.0 - point.value) * size.height).toFloat(),
                        ),
                    )
                }
            }
            val point = clip.automationPoints.getOrNull(selectedPoint)
            if (point != null) {
                Text("Point ${selectedPoint + 1} · ${point.pos} ticks")
                var value by remember(clip.id, selectedPoint, point.value) {
                    mutableFloatStateOf(point.value)
                }
                var shape by remember(clip.id, selectedPoint, point.shape) {
                    mutableStateOf(point.shape)
                }
                var tension by remember(clip.id, selectedPoint, point.tension) {
                    mutableIntStateOf(point.tension)
                }
                var shapeMenu by remember(clip.id, selectedPoint) { mutableStateOf(false) }
                Text("Value · ${(value * 100).toInt()}%")
                Slider(
                    value = value,
                    onValueChange = { value = it },
                    onValueChangeFinished = {
                        sendAutomationUpdate(
                            activity, track, clip, selectedPoint, value, shape, tension, onError,
                        )
                    },
                )
                Box {
                    TextButton(onClick = { shapeMenu = true }) {
                        Text("Curve · ${shape.replaceFirstChar { it.uppercase() }}")
                    }
                    DropdownMenu(
                        expanded = shapeMenu,
                        onDismissRequest = { shapeMenu = false },
                    ) {
                        listOf("linear", "square", "smooth", "stairs").forEach { next ->
                            DropdownMenuItem(
                                text = { Text(next.replaceFirstChar { it.uppercase() }) },
                                onClick = {
                                    shapeMenu = false
                                    shape = next
                                    sendAutomationUpdate(
                                        activity, track, clip, selectedPoint, value, next, tension, onError,
                                    )
                                },
                            )
                        }
                    }
                }
                Text("Tension · $tension%")
                Slider(
                    value = tension.toFloat(),
                    valueRange = 0f..100f,
                    steps = 99,
                    onValueChange = { tension = it.roundToInt() },
                    onValueChangeFinished = {
                        sendAutomationUpdate(
                            activity, track, clip, selectedPoint, value, shape, tension, onError,
                        )
                    },
                )
                OutlinedButton(onClick = {
                    send(
                        activity,
                        JSONObject()
                            .put("type", "deleteAutomationPoint")
                            .put("channelId", track.channelId)
                            .put("lane", track.lane)
                            .put("clipId", clip.id)
                            .put("pointIndex", selectedPoint),
                        onError,
                    )
                    selectedPoint = -1
                }) { Text("Delete point") }
            }
        }
    }
}

private fun sendAutomationUpdate(
    activity: HoneydewActivity,
    track: TrackSnapshot.Track,
    clip: TrackSnapshot.Clip,
    pointIndex: Int,
    value: Float,
    shape: String,
    tension: Int,
    onError: (String?) -> Unit,
) {
    send(
        activity,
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

private fun automationCurveValue(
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
            (smooth(x) - smooth(0.0)) / (smooth(1.0) - smooth(0.0))
        }
        "stairs" -> {
            val steps = 16.0.pow(t).roundToInt().coerceAtLeast(2)
            kotlin.math.floor(x * steps) / steps
        }
        else -> if (tension == 50) x else x.pow(exponent)
    }
    val first = start.toDouble()
    return (first + (end.toDouble() - first) * amount).toFloat()
}

@Composable
private fun AudioClipEditorScreen(
    activity: HoneydewActivity,
    selectedClip: TrackSnapshot.ClipRef?,
    track: TrackSnapshot.Track?,
    onError: (String?) -> Unit,
) {
    val clip = track?.clips?.firstOrNull { it.id == selectedClip?.clipId }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Audio clip editor", style = MaterialTheme.typography.headlineSmall)
        if (track == null || clip == null || track.kind != "audio") {
            Text("Tap an audio clip on the playlist to edit it.")
        } else if (clip.sampleName.isBlank()) {
            Text("This audio clip has no loaded sample.")
        } else {
            Text(clip.sampleName, style = MaterialTheme.typography.titleMedium)
            Text("Source length · ${"%.2f".format(clip.sourceLengthBeats)} beats")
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
            Text("Visible length · ${"%.2f".format(visibleLength)} beats")
            Slider(
                value = visibleLength,
                valueRange = 0.25f..maxBeats,
                onValueChange = { visibleLength = it },
                onValueChangeFinished = {
                    send(
                        activity,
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
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Reverse sample", modifier = Modifier.weight(1f))
                Switch(
                    checked = clip.reverse,
                    onCheckedChange = { reverse ->
                        send(
                            activity,
                            JSONObject()
                                .put("type", "setAudioClip")
                                .put("channelId", track.channelId)
                                .put("lane", track.lane)
                                .put("clipId", clip.id)
                                .put("reverse", reverse),
                            onError,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun DrumPatternScreen(
    activity: HoneydewActivity,
    song: TrackSnapshot,
    selectedClip: TrackSnapshot.ClipRef?,
    onError: (String?) -> Unit,
) {
    val track = selectedClip?.let { ref ->
        song.tracks.firstOrNull { it.channelId == ref.channelId && it.lane == ref.lane }
    }
    val clip = track?.clips?.firstOrNull { it.id == selectedClip?.clipId }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Drum pattern", style = MaterialTheme.typography.headlineSmall)
        if (track == null || clip == null || track.kind != "drums") {
            Text("Tap a clip on a drum track to edit its pattern.")
        } else if (clip.loopTicks <= 0.0) {
            Text("This clip has no editable loop.")
        } else {
            Text("${track.name} · ${clip.drumHits.size} hits")
            Text("Tap a pad and step to add or remove a real drum hit.")
            val stepTicks = TICKS_PER_QUARTER.toDouble()
            val columns = kotlin.math.ceil(clip.loopTicks / stepTicks).toInt().coerceIn(1, 128)
            val cellHeight = 24.dp
            val canvasHeight = cellHeight * 32
            val grid = MaterialTheme.colorScheme.outlineVariant
            val paper = MaterialTheme.colorScheme.surfaceVariant
            val active = MaterialTheme.colorScheme.primary
            val ink = MaterialTheme.colorScheme.onPrimary
            Canvas(
                Modifier.fillMaxWidth()
                    .height(canvasHeight)
                    .background(paper)
                    .pointerInput(track.channelId, track.lane, clip.id, columns) {
                        detectTapGestures { point ->
                            val column = (point.x / size.width * columns).toInt().coerceIn(0, columns - 1)
                            val pad = (point.y / (size.height / 32f)).toInt().coerceIn(0, 31)
                            send(
                                activity,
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
                val rowHeight = size.height / 32f
                val columnWidth = size.width / columns
                for (row in 0..32) {
                    val y = row * rowHeight
                    drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                }
                for (column in 0..columns) {
                    val x = column * columnWidth
                    drawLine(grid, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                }
                for (hit in clip.drumHits) {
                    val column = (hit.pos / stepTicks).toInt()
                    if (column !in 0 until columns || hit.pad !in 0..31) continue
                    drawRoundRect(
                        color = active,
                        topLeft = Offset(column * columnWidth + 2.dp.toPx(), hit.pad * rowHeight + 2.dp.toPx()),
                        size = Size(
                            (columnWidth - 4.dp.toPx()).coerceAtLeast(2f),
                            (rowHeight - 4.dp.toPx()).coerceAtLeast(2f),
                        ),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
                    )
                }
                for (pad in 0..31) {
                    drawContext.canvas.nativeCanvas.drawText(
                        "${pad + 1}",
                        5.dp.toPx(),
                        pad * rowHeight + rowHeight * 0.68f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = ink.toArgb()
                            textSize = 10.sp.toPx()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PianoRollScreen(
    activity: HoneydewActivity,
    song: TrackSnapshot,
    selectedClip: TrackSnapshot.ClipRef?,
    onError: (String?) -> Unit,
) {
    val track = selectedClip?.let { ref ->
        song.tracks.firstOrNull { it.channelId == ref.channelId && it.lane == ref.lane }
    }
    val clip = track?.clips?.firstOrNull { it.id == selectedClip?.clipId }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Piano roll", style = MaterialTheme.typography.headlineSmall)
        if (track == null || clip == null) {
            Text("Tap a clip on a notes track to edit it.")
        } else if (track.kind != "notes") {
            Text("The piano roll edits note tracks. Open this track's editor from More.")
        } else {
            Text("${track.name} · ${clip.notes.size} notes")
            var selectedNote by remember(clip.id) { mutableStateOf<TrackSnapshot.Note?>(null) }
            Text("Tap an empty grid cell to add a quarter-beat note. Tap a note to select it.")
            OutlinedButton(
                enabled = selectedNote != null,
                onClick = {
                    selectedNote?.let { note ->
                        send(
                            activity,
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
            ) { Text("Delete note") }
            val rowHeight = 8.dp
            val canvasHeight = rowHeight * 49
            val grid = MaterialTheme.colorScheme.outlineVariant
            val paper = MaterialTheme.colorScheme.surfaceVariant
            val ink = MaterialTheme.colorScheme.primary
            val noteInk = MaterialTheme.colorScheme.onPrimary
            Canvas(
                Modifier.fillMaxWidth()
                    .height(canvasHeight)
                    .background(paper)
                    .pointerInput(track.channelId, track.lane, clip.id, clip.loopTicks) {
                        detectTapGestures { point ->
                            if (clip.loopTicks <= 0.0) {
                                onError("This clip has no editable loop.")
                                return@detectTapGestures
                            }
                            val row = size.height / 49f
                            val midiKey = (84 - (point.y / row).toInt()).coerceIn(36, 84)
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
                            val pos = (((point.x / size.width) * clip.loopTicks) / snapTicks)
                                .toLong() * TICKS_PER_QUARTER.toLong()
                            if (pos.toDouble() >= clip.loopTicks) {
                                onError("Tap inside the clip loop to add a note.")
                            } else {
                                send(
                                    activity,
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
                val row = size.height / 49f
                for (index in 0..48) {
                    val y = index * row
                    val key = 84 - index
                    val isNatural = (key % 12) in setOf(0, 2, 4, 5, 7, 9, 11)
                    drawLine(
                        color = if (isNatural) grid.copy(alpha = 0.7f) else grid,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                val beats = (clip.loopTicks / TICKS_PER_BEAT).coerceAtLeast(1.0)
                val subdivisions = beats.toInt().coerceAtMost(128)
                for (beat in 0..subdivisions) {
                    val x = (beat / beats * size.width).toFloat()
                    drawLine(
                        color = grid,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = if (beat % song.beatsPerBar == 0) 1.5.dp.toPx() else 0.7.dp.toPx(),
                    )
                }
                for (note in clip.notes) {
                    if (note.key !in 36..84) continue
                    val x = (note.pos / clip.loopTicks * size.width).toFloat()
                    val width = (note.lengthTicks / clip.loopTicks * size.width).toFloat().coerceAtLeast(3.dp.toPx())
                    val y = (84 - note.key) * row
                    drawRoundRect(
                        color = ink,
                        topLeft = Offset(x, y + 0.5.dp.toPx()),
                        size = Size(width.coerceAtMost((size.width - x).coerceAtLeast(2f)), row - 1.dp.toPx()),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                    )
                    if (note == selectedNote) {
                        drawRoundRect(
                            color = noteInk,
                            topLeft = Offset(x, y + 0.5.dp.toPx()),
                            size = Size(
                                width.coerceAtMost((size.width - x).coerceAtLeast(2f)),
                                row - 1.dp.toPx(),
                            ),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                            style = Stroke(1.dp.toPx()),
                        )
                    }
                    if (width > 18.dp.toPx()) {
                        drawLine(
                            color = noteInk.copy(alpha = 0.55f),
                            start = Offset(x + 3.dp.toPx(), y + row - 1.dp.toPx()),
                            end = Offset((x + width - 3.dp.toPx()).coerceAtLeast(x + 3.dp.toPx()), y + row - 1.dp.toPx()),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Ruler(song: TrackSnapshot, scrollBeats: Float, pixelsPerBeat: Float) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val background = MaterialTheme.colorScheme.surface
    Canvas(
        Modifier.fillMaxWidth()
            .height(32.dp)
            .background(background),
    ) {
        val headerWidth = HEADER_WIDTH_DP.dp.toPx()
        val barWidth = song.beatsPerBar * pixelsPerBeat
        val first = (scrollBeats / song.beatsPerBar).toInt()
        val count = (size.width / barWidth).toInt() + 3
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color.toArgb()
            textSize = 11.sp.toPx()
        }
        for (bar in first until first + count) {
            val x = headerWidth + (bar * song.beatsPerBar - scrollBeats) * pixelsPerBeat
            drawLine(color, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
            drawContext.canvas.nativeCanvas.drawText("${bar + 1}", x + 4.dp.toPx(), size.height * 0.68f, paint)
        }
        drawLine(color.copy(alpha = 0.35f), Offset(headerWidth, size.height - 1f), Offset(size.width, size.height - 1f), 1.dp.toPx())
    }
}

@Composable
private fun TrackRow(
    activity: HoneydewActivity,
    song: TrackSnapshot,
    track: TrackSnapshot.Track,
    selected: Boolean,
    onSelect: () -> Unit,
    onSelectClip: (TrackSnapshot.Track, TrackSnapshot.Clip) -> Unit,
    scrollBeats: Float,
    onScroll: (Float) -> Unit,
    pixelsPerBeat: Float,
    onActionError: (String?) -> Unit,
) {
    val headerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
    val clipColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
    val clipInk = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onTertiary
    val lineColor = MaterialTheme.colorScheme.outlineVariant
    val playheadColor = MaterialTheme.colorScheme.error
    Row(Modifier.fillMaxWidth().height(TRACK_HEIGHT_DP.dp)) {
        Column(
            modifier = Modifier.width(HEADER_WIDTH_DP.dp)
                .height(TRACK_HEIGHT_DP.dp)
                .background(headerColor)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(track.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
            if (track.label.isNotBlank()) {
                Text(track.label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
            }
        }
        Canvas(
            Modifier.weight(1f)
                .height(TRACK_HEIGHT_DP.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                .pointerInput(track.channelId, track.lane, pixelsPerBeat) {
                    detectTapGestures(onTap = { point ->
                        onSelect()
                        val beat = scrollBeats + point.x / pixelsPerBeat
                        val tickAtTap = (beat * TICKS_PER_BEAT).toLong().coerceAtLeast(0)
                        val bar = kotlin.math.floor(beat / song.beatsPerBar).toLong()
                        val start = bar * song.ticksPerBar
                        val clip = track.clips.firstOrNull {
                            tickAtTap >= it.startTick && tickAtTap < it.startTick + it.visibleTicks
                        }
                        if (clip != null) {
                            onSelectClip(track, clip)
                            send(activity, JSONObject().put("type", "seek").put("tick", tickAtTap)) {
                                onActionError(it)
                            }
                        } else if (track.kind in setOf("notes", "drums", "audio")) {
                            send(
                                activity,
                                JSONObject()
                                    .put("type", "addClip")
                                    .put("channelId", track.channelId)
                                    .put("lane", track.lane)
                                    .put("startTick", start),
                            ) { onActionError(it) }
                        }
                    })
                }
                .pointerInput(pixelsPerBeat) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        onScroll(scrollBeats - drag.x / pixelsPerBeat)
                    }
                },
        ) {
            val beatWidth = pixelsPerBeat
            val firstBar = (scrollBeats / song.beatsPerBar).toInt()
            val barWidth = song.beatsPerBar * beatWidth
            val count = (size.width / barWidth).toInt() + 3
            for (bar in firstBar until firstBar + count) {
                val x = (bar * song.beatsPerBar - scrollBeats) * beatWidth
                drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
            }
            for (clip in track.clips) {
                val leftBeat = clip.startTick / TICKS_PER_BEAT
                val left = ((leftBeat - scrollBeats.toDouble()) * beatWidth).toFloat()
                val width = (clip.visibleTicks / TICKS_PER_BEAT * beatWidth.toDouble()).toFloat().coerceAtLeast(8f)
                if (left + width < 0f || left > size.width) continue
                drawRoundRect(
                    color = clipColor,
                    topLeft = Offset(left + 2.dp.toPx(), 8.dp.toPx()),
                    size = Size((width - 4.dp.toPx()).coerceAtLeast(2f), size.height - 16.dp.toPx()),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()),
                )
                for (note in clip.notes) {
                    val x = left + (note.pos / TICKS_PER_BEAT * beatWidth.toDouble()).toFloat()
                    val noteWidth = (note.lengthTicks / TICKS_PER_BEAT * beatWidth.toDouble()).toFloat().coerceAtLeast(2f)
                    val rowHeight = (size.height - 20.dp.toPx()) / 48f
                    val y = size.height - 10.dp.toPx() - (note.key.coerceIn(36, 84) - 36) * rowHeight
                    drawRoundRect(
                        color = clipInk.copy(alpha = 0.92f),
                        topLeft = Offset(x, y),
                        size = Size(noteWidth.coerceAtMost((left + width - x).coerceAtLeast(2f)), maxOf(2f, rowHeight * 0.65f)),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                    )
                }
            }
            val playheadX = ((song.tick / TICKS_PER_BEAT - scrollBeats.toDouble()) * beatWidth).toFloat()
            if (playheadX in 0f..size.width) {
                drawLine(playheadColor, Offset(playheadX, 0f), Offset(playheadX, size.height), 2.dp.toPx())
            }
            drawLine(lineColor, Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f), 1.dp.toPx())
        }
    }
}

private fun send(
    activity: HoneydewActivity,
    action: JSONObject,
    onError: (String?) -> Unit,
) {
    val accepted = HoneydewActivity.submitTrackAction(action.toString())
    onError(if (accepted) null else "The track action could not be queued.")
}

private data class TrackSnapshot(
    val title: String,
    val tempo: Double,
    val beatsPerBar: Int,
    val tick: Long,
    val playing: Boolean,
    val modified: Boolean,
    val legacyUi: Boolean,
    val tracks: List<Track>,
    val channels: List<Channel>,
    val settings: List<Triple<String, String, Boolean>>,
) {
    val ticksPerBar: Long get() = (TICKS_PER_BEAT * beatsPerBar).toLong()

    data class Track(
        val channelId: Int,
        val lane: Int,
        val name: String,
        val label: String,
        val kind: String,
        val clips: List<Clip>,
    )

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
    data class ClipRef(val channelId: Int, val lane: Int, val clipId: Int)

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
                        clip.getString("sampleName"),
                        clip.getDouble("sourceLengthBeats"),
                        clip.getDouble("visibleLengthBeats"),
                        clip.getBoolean("reverse"),
                        notes,
                        hits,
                        points,
                    )
                }
                Track(
                    track.getInt("channelId"),
                    track.getInt("lane"),
                    track.getString("name"),
                    track.getString("label"),
                    track.getString("kind"),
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
                            param.getString("name"),
                            param.getDouble("value").toFloat(),
                            param.getString("display"),
                            param.getBoolean("toggle"),
                        )
                    }
                    val presetsJson = module.getJSONArray("presets")
                    val presets = List(presetsJson.length()) { k -> presetsJson.getString(k) }
                    Module(
                        module.getInt("instanceId"),
                        module.getString("title"),
                        presets,
                        params,
                    )
                }
                val availableJson = channel.getJSONArray("availableModules")
                val availableModules = List(availableJson.length()) { j ->
                    val module = availableJson.getJSONObject(j)
                    ModuleType(module.getInt("typeId"), module.getString("title"))
                }
                Channel(
                    channel.getInt("id"),
                    channel.getString("name"),
                    channel.getString("kind"),
                    channel.getDouble("level").toFloat(),
                    channel.getDouble("pan").toFloat(),
                    channel.getBoolean("muted"),
                    channel.getBoolean("solo"),
                    modules,
                    availableModules,
                )
            }
            val settingsJson = root.getJSONObject("settings")
            val settings = listOf(
                Triple("multiCore", "Multi-core audio", settingsJson.getBoolean("multiCore")),
                Triple("playTruncatedNotes", "Play notes crossing the playhead", settingsJson.getBoolean("playTruncatedNotes")),
                Triple("countIn", "Count-in when recording", settingsJson.getBoolean("countIn")),
                Triple("recMetronome", "Metronome while recording", settingsJson.getBoolean("recMetronome")),
                Triple("ghostNotes", "Show ghost notes", settingsJson.getBoolean("ghostNotes")),
                Triple("continuousScroll", "Follow playback", settingsJson.getBoolean("continuousScroll")),
                Triple("showHiddenTracks", "Show hidden tracks", settingsJson.getBoolean("showHiddenTracks")),
            )
            return TrackSnapshot(
                root.getString("title"),
                root.getDouble("tempo"),
                root.getInt("beatsPerBar"),
                root.getLong("tick"),
                root.getBoolean("playing"),
                root.getBoolean("modified"),
                root.getBoolean("legacyUi"),
                tracks,
                channels,
                settings,
            )
        }
    }
}
