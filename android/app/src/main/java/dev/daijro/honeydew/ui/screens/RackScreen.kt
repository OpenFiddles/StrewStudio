package dev.daijro.honeydew.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.daijro.honeydew.data.EngineBridge
import dev.daijro.honeydew.data.TrackSnapshot
import dev.daijro.honeydew.ui.components.StudioEmptyState
import dev.daijro.honeydew.ui.components.StudioIcons
import dev.daijro.honeydew.ui.theme.monoLabelStyle
import dev.daijro.honeydew.ui.theme.trackAccentColor
import org.json.JSONObject

@Composable
fun RackScreen(
    channels: List<TrackSnapshot.Channel>,
    onError: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (channels.isEmpty()) {
        StudioEmptyState(
            icon = StudioIcons.Rack,
            title = "No rack channels",
            subtitle = "Create a track first to load instruments and effects into its rack.",
            modifier = modifier.fillMaxSize(),
        )
        return
    }

    var selectedChannelId by remember(channels.firstOrNull()?.id) {
        mutableIntStateOf(channels.first().id)
    }
    val activeChannel = channels.firstOrNull { it.id == selectedChannelId } ?: channels.first()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val twoPane = maxWidth >= 660.dp

        if (twoPane) {
            Row(Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier
                        .width(248.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(channels, key = { it.id }) { channel ->
                        RackChannelListItem(
                            channel = channel,
                            selected = channel.id == activeChannel.id,
                            onClick = { selectedChannelId = channel.id },
                        )
                    }
                }
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                RackChannelDetail(
                    channel = activeChannel,
                    onError = onError,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    channels.forEach { channel ->
                        FilterChip(
                            selected = channel.id == activeChannel.id,
                            onClick = { selectedChannelId = channel.id },
                            label = {
                                Text(
                                    text = channel.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                RackChannelDetail(
                    channel = activeChannel,
                    onError = onError,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun RackChannelListItem(
    channel: TrackSnapshot.Channel,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val accent = trackAccentColor(channel.id, scheme)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) scheme.secondaryContainer else scheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(32.dp)
                    .background(accent, RoundedCornerShape(2.dp)),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${channel.modules.size} module${if (channel.modules.size == 1) "" else "s"}",
                    style = monoLabelStyle(MaterialTheme.typography.labelSmall),
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RackChannelDetail(
    channel: TrackSnapshot.Channel,
    onError: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var addMenu by remember(channel.id) { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header_${channel.id}") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${channel.kind.replaceFirstChar { it.uppercase() }}  ·  ${channel.modules.size} rack modules",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box {
                    FilledTonalButton(
                        enabled = channel.availableModules.isNotEmpty(),
                        onClick = { addMenu = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("rack_add_module_${channel.id}"),
                    ) {
                        Icon(StudioIcons.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add module")
                    }
                    DropdownMenu(
                        expanded = addMenu,
                        onDismissRequest = { addMenu = false },
                    ) {
                        channel.availableModules.forEach { moduleType ->
                            DropdownMenuItem(
                                text = { Text(moduleType.title) },
                                onClick = {
                                    addMenu = false
                                    EngineBridge.send(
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
        }

        if (channel.modules.isEmpty()) {
            item(key = "empty_${channel.id}") {
                StudioEmptyState(
                    icon = StudioIcons.Tune,
                    title = "Rack is empty",
                    subtitle = "Tap Add module to insert instruments or audio effects on ${channel.name}.",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                )
            }
        } else {
            items(channel.modules, key = { "${channel.id}:${it.instanceId}" }) { module ->
                RackModuleCard(
                    channelId = channel.id,
                    module = module,
                    onError = onError,
                )
            }
        }
    }
}

@Composable
private fun RackModuleCard(
    channelId: Int,
    module: TrackSnapshot.Module,
    onError: (String?) -> Unit,
) {
    var presetMenu by remember(channelId, module.instanceId) { mutableStateOf(false) }

    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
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
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = StudioIcons.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Text(
                    text = module.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box {
                    OutlinedButton(
                        enabled = module.presets.isNotEmpty(),
                        onClick = { presetMenu = true },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Preset", maxLines = 1)
                        Spacer(Modifier.width(4.dp))
                        Icon(StudioIcons.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(
                        expanded = presetMenu,
                        onDismissRequest = { presetMenu = false },
                    ) {
                        module.presets.forEach { preset ->
                            DropdownMenuItem(
                                text = { Text(preset) },
                                onClick = {
                                    presetMenu = false
                                    EngineBridge.send(
                                        JSONObject()
                                            .put("type", "loadBuiltinPreset")
                                            .put("channelId", channelId)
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

            if (module.parameters.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }

            module.parameters.forEach { param ->
                if (param.toggle) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = param.name,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = param.value >= 0.5f,
                            onCheckedChange = { enabled ->
                                EngineBridge.sendModuleParam(
                                    channelId = channelId,
                                    instanceId = module.instanceId,
                                    paramIndex = param.index,
                                    value = if (enabled) 1f else 0f,
                                    onError = onError,
                                )
                            },
                        )
                    }
                } else {
                    var value by remember(channelId, module.instanceId, param.index, param.value) {
                        mutableFloatStateOf(param.value)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(Modifier.fillMaxWidth()) {
                            Text(
                                text = param.name,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = param.display.ifBlank { "${(value * 100f).toInt()}%" },
                                style = monoLabelStyle(MaterialTheme.typography.labelMedium),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = value,
                            onValueChange = { value = it },
                            onValueChangeFinished = {
                                EngineBridge.sendModuleParam(
                                    channelId = channelId,
                                    instanceId = module.instanceId,
                                    paramIndex = param.index,
                                    value = value,
                                    onError = onError,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}
