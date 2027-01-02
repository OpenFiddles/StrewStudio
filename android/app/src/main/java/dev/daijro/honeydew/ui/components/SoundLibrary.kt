package dev.daijro.honeydew.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.daijro.honeydew.data.EngineBridge
import dev.daijro.honeydew.data.TrackSnapshot
import org.json.JSONObject

/**
 * The sound library download, in Gemini's UI: the base APK starts without sounds, so this
 * is how they arrive. State and progress come from the engine snapshot; tapping Download
 * sends `downloadSounds`, which the engine treats as consent for this one download even
 * over mobile data.
 */
@Composable
fun SoundLibraryCard(
    sounds: TrackSnapshot.SoundLibrary,
    onError: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    ElevatedCard(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = scheme.surfaceContainer),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = StudioIcons.MusicNote,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(24.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text("Sound library", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = soundLibraryStatus(sounds),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (sounds.failed) scheme.error else scheme.onSurfaceVariant,
                    )
                }
            }
            SoundLibraryProgress(sounds)
            if (!sounds.installed && !sounds.done) {
                FilledTonalButton(
                    onClick = { downloadSounds(onError) },
                    enabled = !sounds.downloading,
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("download_sounds_button"),
                ) {
                    Text(
                        when {
                            sounds.downloading -> "Downloading…"
                            sounds.waitingWifi -> "Download now (use mobile data)"
                            sounds.failed -> "Try again"
                            else -> "Download sounds"
                        },
                    )
                }
            }
        }
    }
}

/** A slim banner for the Tracks screen while sounds are missing or on their way. */
@Composable
fun SoundLibraryBanner(
    sounds: TrackSnapshot.SoundLibrary,
    onError: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (sounds.installed || sounds.done) return
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = scheme.secondaryContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = StudioIcons.MusicNote,
                    contentDescription = null,
                    tint = scheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = soundLibraryStatus(sounds),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f),
                )
                if (!sounds.downloading) {
                    FilledTonalButton(
                        onClick = { downloadSounds(onError) },
                        modifier = Modifier.testTag("download_sounds_banner_button"),
                    ) {
                        Text(if (sounds.failed) "Retry" else "Download")
                    }
                }
            }
            SoundLibraryProgress(sounds)
        }
    }
}

@Composable
private fun SoundLibraryProgress(sounds: TrackSnapshot.SoundLibrary) {
    if (!sounds.downloading && !sounds.waitingWifi) return
    val fraction = sounds.fraction
    if (fraction != null) {
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "${formatMb(sounds.doneBytes)} of ${formatMb(sounds.totalBytes)}" +
                " · ${(fraction * 100).toInt()}%",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        if (sounds.doneBytes > 0) {
            Text(
                text = "${formatMb(sounds.doneBytes)} so far",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun downloadSounds(onError: (String?) -> Unit) {
    EngineBridge.send(JSONObject().put("type", "downloadSounds"), onError)
}

private fun soundLibraryStatus(sounds: TrackSnapshot.SoundLibrary): String = when {
    sounds.installed -> "Instruments, kits and loops are installed."
    sounds.done -> sounds.message ?: "Downloaded. Restart Strewberry Studio to use it."
    sounds.downloading -> "Downloading instruments, kits and loops…"
    sounds.waitingWifi ->
        "Waiting for Wi-Fi. Tap Download to use mobile data for this download instead."
    sounds.failed -> sounds.error?.let { "Download failed: $it" }
        ?: "The sound library could not be downloaded."
    else -> sounds.sizeMb?.let {
        "No sounds yet — download about $it MB of instruments, kits and loops."
    } ?: "No sounds yet — download the instruments, kits and loops."
}

private fun formatMb(bytes: Long): String {
    val mb = bytes / 1_000_000.0
    return if (mb >= 100) "${mb.toInt()} MB" else "%.1f MB".format(mb)
}
