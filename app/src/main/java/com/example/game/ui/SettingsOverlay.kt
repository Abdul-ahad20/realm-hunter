package com.example.game.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.game.model.GraphicsQuality
import com.example.game.model.PlayerSettings
import com.example.ui.theme.RealmAmber
import com.example.ui.theme.RealmBgDark
import com.example.ui.theme.RealmCoral
import com.example.ui.theme.RealmCyan
import com.example.ui.theme.RealmSurfaceHigh
import com.example.ui.theme.RealmTextPrimary
import com.example.ui.theme.RealmTextSecondary

@Composable
fun SettingsOverlay(
    settings: PlayerSettings,
    onChange: (PlayerSettings) -> Unit,
    onTestSound: () -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBackdrop(title = "Settings & Controls", onDismiss = onDismiss) {
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Graphics Quality", style = MaterialTheme.typography.labelLarge, color = RealmTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GraphicsQuality.entries.forEach { q ->
                        val sel = settings.graphicsQuality == q
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (sel) RealmAmber else RealmSurfaceHigh,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable { onChange(settings.copy(graphicsQuality = q)) }
                                .testTag("graphics_${q.name.lowercase()}"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(q.label, color = if (sel) RealmBgDark else RealmTextPrimary, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("Camera Sensitivity (${"%.1f".format(settings.cameraSensitivity)}x)", style = MaterialTheme.typography.labelMedium, color = RealmTextPrimary)
                Slider(
                    value = settings.cameraSensitivity,
                    onValueChange = { onChange(settings.copy(cameraSensitivity = it)) },
                    valueRange = 0.4f..2.2f,
                )
                Text("Control Size (${(settings.controlScale * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium, color = RealmTextPrimary)
                Slider(
                    value = settings.controlScale,
                    onValueChange = { onChange(settings.copy(controlScale = it)) },
                    valueRange = 0.75f..1.35f,
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = RealmSurfaceHigh,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                ) {
                    Text(
                        "PC / Windows Controls: WASD or Arrows move • Shift sprint • Space jump • C crouch • E hide/check/catch • M mic • L speaker • +/- zoom • Mouse drag look",
                        style = MaterialTheme.typography.labelSmall,
                        color = RealmTextSecondary,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Music Volume (${(settings.musicVolume * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium, color = RealmTextPrimary)
                Slider(value = settings.musicVolume, onValueChange = { onChange(settings.copy(musicVolume = it)) })
                Text("SFX Volume (${(settings.sfxVolume * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium, color = RealmTextPrimary)
                Slider(value = settings.sfxVolume, onValueChange = { onChange(settings.copy(sfxVolume = it)) })
                Text("Voice Volume (${(settings.voiceVolume * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium, color = RealmTextPrimary)
                Slider(value = settings.voiceVolume, onValueChange = { onChange(settings.copy(voiceVolume = it)) })
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Push-to-Talk (Hold)", style = MaterialTheme.typography.bodyMedium, color = RealmTextPrimary)
                    Switch(
                        checked = settings.pushToTalkEnabled,
                        onCheckedChange = { onChange(settings.copy(pushToTalkEnabled = it)) },
                    )
                }
                OutlinedButton(
                    onClick = onTestSound,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_test_sound_button"),
                ) {
                    Text("Test Speaker Sound", style = MaterialTheme.typography.labelLarge, color = RealmCyan)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onSignOut,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = RealmCoral),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_sign_out_button"),
        ) {
            Text("Sign Out", style = MaterialTheme.typography.labelLarge, color = RealmCoral)
        }
    }
}
