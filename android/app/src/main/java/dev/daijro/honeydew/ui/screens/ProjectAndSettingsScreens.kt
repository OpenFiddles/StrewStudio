package dev.daijro.honeydew.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.daijro.honeydew.data.EngineBridge
import dev.daijro.honeydew.data.TrackSnapshot
import dev.daijro.honeydew.ui.components.StudioIcons
import dev.daijro.honeydew.ui.theme.monoLabelStyle
import org.json.JSONObject

@Composable
fun ProjectScreen(
    song: TrackSnapshot,
    onError: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showTempoDialog by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter,
    ) {
        val wide = maxWidth >= 720.dp
        Column(
            modifier = Modifier
                .widthIn(max = 920.dp)
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (wide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        ProjectHeroCard(song)
                        TempoControlCard(
                            song = song,
                            onEditExact = { showTempoDialog = true },
                            onError = onError,
                        )
                    }
                    ProjectFilesCard(
                        onError = onError,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                ProjectHeroCard(song)
                TempoControlCard(
                    song = song,
                    onEditExact = { showTempoDialog = true },
                    onError = onError,
                )
                ProjectFilesCard(onError = onError)
            }
        }
    }

    if (showTempoDialog) {
        TempoInputDialog(
            initialBpm = song.tempo.toInt().coerceIn(10, 999),
            onDismiss = { showTempoDialog = false },
            onConfirm = { bpm ->
                showTempoDialog = false
                EngineBridge.send(JSONObject().put("type", "setTempo").put("value", bpm.toDouble()), onError)
            },
        )
    }
}

@Composable
private fun ProjectHeroCard(song: TrackSnapshot) {
    val scheme = MaterialTheme.colorScheme
    ElevatedCard(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = scheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = StudioIcons.Project,
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp),
                )
                Text(
                    text = song.title.ifBlank { "Untitled song" },
                    style = MaterialTheme.typography.headlineSmall,
                    color = scheme.onPrimaryContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Badge(
                    containerColor = if (song.modified) scheme.tertiaryContainer else scheme.surfaceContainerLowest,
                    contentColor = if (song.modified) scheme.onTertiaryContainer else scheme.onSurface,
                ) {
                    Text(if (song.modified) "Unsaved changes" else "Saved")
                }
                Text(
                    text = "${song.tracks.size} tracks  ·  ${song.channels.size} channels  ·  ${song.safeBeatsPerBar}/4",
                    style = monoLabelStyle(MaterialTheme.typography.labelSmall),
                    color = scheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
private fun TempoControlCard(
    song: TrackSnapshot,
    onEditExact: () -> Unit,
    onError: (String?) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var tempo by remember(song.tempo) { mutableFloatStateOf(song.tempo.toFloat().coerceIn(10f, 999f)) }

    ElevatedCard(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = scheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Tempo", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Tap BPM value to enter an exact tempo",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                FilledTonalIconButton(
                    onClick = {
                        val next = (song.tempo - 1.0).coerceIn(10.0, 999.0)
                        EngineBridge.send(JSONObject().put("type", "setTempo").put("value", next), onError)
                    },
                    modifier = Modifier.testTag("tempo_minus_button"),
                ) {
                    Icon(StudioIcons.Remove, contentDescription = "Decrease BPM", modifier = Modifier.size(20.dp))
                }
                Surface(
                    onClick = onEditExact,
                    shape = RoundedCornerShape(14.dp),
                    color = scheme.surfaceContainerLowest,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("tempo_exact_button"),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${tempo.toInt()} BPM",
                            style = monoLabelStyle(MaterialTheme.typography.titleSmall),
                            color = scheme.primary,
                        )
                    }
                }
                FilledTonalIconButton(
                    onClick = {
                        val next = (song.tempo + 1.0).coerceIn(10.0, 999.0)
                        EngineBridge.send(JSONObject().put("type", "setTempo").put("value", next), onError)
                    },
                    modifier = Modifier.testTag("tempo_plus_button"),
                ) {
                    Icon(StudioIcons.Add, contentDescription = "Increase BPM", modifier = Modifier.size(20.dp))
                }
            }
            Slider(
                value = tempo,
                valueRange = 10f..999f,
                onValueChange = { tempo = it },
                onValueChangeFinished = {
                    EngineBridge.send(JSONObject().put("type", "setTempo").put("value", tempo), onError)
                },
                modifier = Modifier.testTag("tempo_slider"),
            )
        }
    }
}

@Composable
private fun ProjectFilesCard(
    onError: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Files", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProjectActionButton(
                    label = "Save",
                    icon = StudioIcons.Save,
                    primary = true,
                    onClick = { EngineBridge.send(JSONObject().put("type", "save"), onError) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("project_save_button"),
                )
                ProjectActionButton(
                    label = "Save as…",
                    icon = StudioIcons.SaveAs,
                    primary = false,
                    onClick = { EngineBridge.send(JSONObject().put("type", "saveAs"), onError) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("project_save_as_button"),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ProjectActionButton(
                    label = "Open…",
                    icon = StudioIcons.FolderOpen,
                    primary = false,
                    onClick = { EngineBridge.send(JSONObject().put("type", "open"), onError) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("project_open_button"),
                )
                ProjectActionButton(
                    label = "New song",
                    icon = StudioIcons.NoteAdd,
                    primary = false,
                    onClick = { EngineBridge.send(JSONObject().put("type", "newSong"), onError) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("project_new_song_button"),
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            )
            OutlinedButton(
                onClick = { EngineBridge.send(JSONObject().put("type", "showLegacy"), onError) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("project_more_tools_button"),
            ) {
                Icon(StudioIcons.OpenLegacy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("More project tools")
            }
        }
    }
}

@Composable
private fun ProjectActionButton(
    label: String,
    icon: ImageVector,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (primary) {
        FilledTonalButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = 52.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, maxLines = 1)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = 52.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, maxLines = 1)
        }
    }
}

@Composable
fun TempoInputDialog(
    initialBpm: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var text by remember(initialBpm) { mutableStateOf(initialBpm.toString()) }
    val parsed = text.toIntOrNull()
    val valid = parsed != null && parsed in 10..999

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set tempo (BPM)") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= 3) text = it.filter(Char::isDigit) },
                label = { Text("BPM (10–999)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = !valid,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tempo_dialog_input"),
            )
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = { parsed?.let(onConfirm) },
            ) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun SettingsScreen(
    song: TrackSnapshot,
    onError: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val grouped = remember(song.settings) {
        song.settings.groupBy { it.category }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            grouped.forEach { (category, items) ->
                ElevatedCard(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = category,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                        items.forEachIndexed { idx, setting ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp)
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = setting.label,
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                    Text(
                                        text = setting.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = setting.value,
                                    onCheckedChange = { enabled ->
                                        EngineBridge.send(
                                            JSONObject()
                                                .put("type", "setSetting")
                                                .put("key", setting.key)
                                                .put("value", enabled),
                                            onError,
                                        )
                                    },
                                    modifier = Modifier.testTag("setting_${setting.key}"),
                                )
                            }
                            if (idx < items.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                )
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { EngineBridge.send(JSONObject().put("type", "showLegacy"), onError) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("settings_more_button"),
            ) {
                Icon(StudioIcons.OpenLegacy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("More settings")
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}
