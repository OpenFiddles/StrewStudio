package dev.daijro.honeydew.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.daijro.honeydew.data.EngineBridge
import dev.daijro.honeydew.data.TrackSnapshot
import dev.daijro.honeydew.ui.theme.monoLabelStyle
import org.json.JSONObject

enum class StudioDestination(
    val label: String,
    val shortLabel: String,
    val icon: ImageVector,
    val testTag: String,
) {
    TRACKS("Tracks", "Tracks", StudioIcons.Tracks, "nav_tracks"),
    MIXER("Mixer", "Mixer", StudioIcons.Mixer, "nav_mixer"),
    RACK("Rack", "Rack", StudioIcons.Rack, "nav_rack"),
    EDITOR("Editor", "Editor", StudioIcons.Editor, "nav_editor"),
    PROJECT("Project", "Project", StudioIcons.Project, "nav_project"),
    SETTINGS("Settings", "Setup", StudioIcons.Settings, "nav_settings"),
}

enum class StudioWindowSize {
    COMPACT,   // < 600dp width (phones portrait)
    MEDIUM,    // 600..839dp width (foldables / small tablets / phone landscape)
    EXPANDED,  // >= 840dp width (tablets / unfolded foldables / desktop)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioTopBar(
    song: TrackSnapshot?,
    destination: StudioDestination,
    showTrackActions: Boolean,
    showLegacyAction: Boolean,
    onError: (String?) -> Unit,
) {
    var addTrackMenu by remember { mutableStateOf(false) }

    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
        ),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = song?.title?.ifBlank { "Untitled song" } ?: "Strewberry Studio",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (song?.modified == true) {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        ) {
                            Text("Edited")
                        }
                    }
                }
                val subtitle = when {
                    song == null -> "Connecting to audio engine…"
                    else -> "${destination.label}  ·  ${song.tempo.toInt()} BPM  ·  ${song.safeBeatsPerBar}/4"
                }
                Text(
                    text = subtitle,
                    style = monoLabelStyle(MaterialTheme.typography.labelSmall),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        actions = {
            if (showTrackActions) {
                Box {
                    FilledTonalButton(
                        onClick = { addTrackMenu = true },
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .heightIn(min = 48.dp)
                            .testTag("add_track_button"),
                    ) {
                        Icon(
                            imageVector = StudioIcons.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Track", maxLines = 1)
                    }
                    DropdownMenu(
                        expanded = addTrackMenu,
                        onDismissRequest = { addTrackMenu = false },
                    ) {
                        listOf(
                            Triple("synth", "Synth instrument", StudioIcons.MusicNote),
                            Triple("drums", "Drum machine", StudioIcons.DrumPad),
                            Triple("audio", "Audio clip lane", StudioIcons.AudioWave),
                            Triple("record", "Audio recorder", StudioIcons.Mic),
                        ).forEach { (kind, label, icon) ->
                            DropdownMenuItem(
                                leadingIcon = {
                                    Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                                },
                                text = { Text(label) },
                                onClick = {
                                    addTrackMenu = false
                                    EngineBridge.send(
                                        JSONObject().put("type", "addTrack").put("kind", kind),
                                        onError,
                                    )
                                },
                            )
                        }
                    }
                }
            }
            if (showLegacyAction) {
                IconButton(
                    onClick = {
                        EngineBridge.send(JSONObject().put("type", "showLegacy"), onError)
                    },
                    modifier = Modifier.testTag("open_legacy_ui_button"),
                ) {
                    Icon(
                        imageVector = StudioIcons.OpenLegacy,
                        contentDescription = "Open full desktop view",
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
    )
}

@Composable
fun StudioNavigationBar(
    current: StudioDestination,
    onSelect: (StudioDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBar(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
    ) {
        StudioDestination.entries.forEach { dest ->
            NavigationBarItem(
                selected = current == dest,
                onClick = { onSelect(dest) },
                icon = {
                    Icon(
                        imageVector = dest.icon,
                        contentDescription = dest.label,
                        modifier = Modifier.size(22.dp),
                    )
                },
                label = {
                    Text(
                        text = dest.shortLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                alwaysShowLabel = true,
                modifier = Modifier.testTag(dest.testTag),
            )
        }
    }
}

@Composable
fun StudioNavigationRail(
    current: StudioDestination,
    onSelect: (StudioDestination) -> Unit,
    compactHeight: Boolean,
    modifier: Modifier = Modifier,
) {
    NavigationRail(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        if (!compactHeight) {
            Spacer(Modifier.height(8.dp))
        }
        StudioDestination.entries.forEach { dest ->
            NavigationRailItem(
                selected = current == dest,
                onClick = { onSelect(dest) },
                icon = {
                    Icon(
                        imageVector = dest.icon,
                        contentDescription = dest.label,
                        modifier = Modifier.size(22.dp),
                    )
                },
                label = if (compactHeight) null else {
                    {
                        Text(
                            text = dest.shortLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                modifier = Modifier.testTag(dest.testTag),
            )
        }
    }
}

@Composable
fun StudioErrorBanner(
    message: String?,
    onDismiss: () -> Unit,
) {
    AnimatedVisibility(visible = message != null) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = message.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = StudioIcons.Close,
                        contentDescription = "Dismiss message",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun StudioEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    action: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(64.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (action != null) {
            Spacer(Modifier.height(18.dp))
            action()
        }
    }
}

@Composable
fun LegacyRestorePill(
    onRestore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ElevatedButton(
        onClick = onRestore,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("restore_material_ui_button"),
    ) {
        Icon(
            imageVector = StudioIcons.Tracks,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text("Strewberry Studio", maxLines = 1)
    }
}
