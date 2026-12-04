package com.aistudio.familygames.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.familygames.ui.theme.scaledSp
import com.aistudio.familygames.R
import com.aistudio.familygames.audio.SoundEngine
import com.aistudio.familygames.data.RecordsStore
import com.aistudio.familygames.data.SettingsStore
import kotlinx.coroutines.launch

/**
 * Settings (SPEC §4.6): mute (persists, §7.3), sound-effects volume,
 * left/right-hand option, font size (Small/Medium/Large), reset records
 * with a confirm dialog, app version line. Arabic only in v1 — no
 * language switcher. No music setting in v1 (no music — coordinator decision).
 */
@Composable
fun SettingsScreen(
    settingsStore: SettingsStore,
    recordsStore: RecordsStore,
    sound: SoundEngine,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val settings by settingsStore.settings.collectAsState(initial = null)
    var confirmReset by remember { mutableStateOf(false) }
    val current = settings

    Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
        Text(
            text = stringResource(R.string.settings),
            fontSize = scaledSp(24f),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.mute),
                modifier = Modifier.weight(1f, fill = false)
            )
            Switch(
                checked = current?.mute == true,
                onCheckedChange = { mute ->
                    scope.launch { settingsStore.setMute(mute) }
                    sound.muted = mute
                }
            )
        }
        Text(
            text = stringResource(R.string.sound_effects),
            fontSize = scaledSp(18f),
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
        )
        Slider(
            value = current?.effectsVolume ?: 0.7f,
            onValueChange = { volume ->
                scope.launch { settingsStore.setEffectsVolume(volume) }
                sound.volume = volume
            },
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.left_handed),
                modifier = Modifier.weight(1f, fill = false)
            )
            Switch(
                checked = current?.leftHanded == true,
                onCheckedChange = { left ->
                    scope.launch { settingsStore.setLeftHanded(left) }
                }
            )
        }
        Text(
            text = stringResource(R.string.font_size),
            fontSize = scaledSp(18f),
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
        )
        Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            for (size in listOf("small", "medium", "large")) {
                val label = when (size) {
                    "small" -> stringResource(R.string.small)
                    "large" -> stringResource(R.string.large)
                    else -> stringResource(R.string.medium)
                }
                Button(
                    onClick = { scope.launch { settingsStore.setFontSize(size) } },
                    modifier = Modifier.weight(1f, fill = false).padding(2.dp)
                ) { Text(text = label) }
            }
        }
        Button(
            onClick = { confirmReset = true },
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
        ) { Text(text = stringResource(R.string.reset_records)) }
        Text(
            text = stringResource(R.string.version),
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
        )
        Text(
            text = stringResource(R.string.language),
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(text = stringResource(R.string.reset_records)) },
            text = { Text(text = stringResource(R.string.reset_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { recordsStore.resetAll() }
                    confirmReset = false
                }) { Text(text = stringResource(R.string.confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) {
                    Text(text = stringResource(R.string.cancel))
                }
            }
        )
    }
}
