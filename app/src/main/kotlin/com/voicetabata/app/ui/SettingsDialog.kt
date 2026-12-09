package com.voicetabata.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.voicetabata.app.ui.theme.TextSecondary

@Composable
fun SettingsDialog(
    initialApiKey: String,
    initialModel: String,
    initialTtsEnabled: Boolean,
    initialBeepsEnabled: Boolean,
    initialVibrationEnabled: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        apiKey: String,
        model: String,
        ttsEnabled: Boolean,
        beepsEnabled: Boolean,
        vibrationEnabled: Boolean,
    ) -> Unit,
) {
    var apiKey by remember { mutableStateOf(initialApiKey) }
    var model by remember { mutableStateOf(initialModel) }
    var showKey by remember { mutableStateOf(false) }
    var ttsEnabled by remember { mutableStateOf(initialTtsEnabled) }
    var beepsEnabled by remember { mutableStateOf(initialBeepsEnabled) }
    var vibrationEnabled by remember { mutableStateOf(initialVibrationEnabled) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Voice & AI Settings",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("Gemini API Key") },
                    placeholder = { Text("AIza...") },
                    singleLine = true,
                    visualTransformation = if (showKey) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showKey) "Hide API key" else "Show API key",
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Get a free Gemini API key at aistudio.google.com. Leave blank to use Offline Smart Parser.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )

                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("Gemini Model") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(4.dp))

                SettingSwitchRow(
                    label = "Voice Cues (Text-to-Speech)",
                    subtitle = "Announce exercise names, Work, Rest, Halfway",
                    checked = ttsEnabled,
                    onCheckedChange = { ttsEnabled = it },
                )
                SettingSwitchRow(
                    label = "Countdown Beeps & Horns",
                    subtitle = "3-2-1 beeps and start/rest audio tones",
                    checked = beepsEnabled,
                    onCheckedChange = { beepsEnabled = it },
                )
                SettingSwitchRow(
                    label = "Vibration Cues",
                    subtitle = "Short pulse when work or rest starts",
                    checked = vibrationEnabled,
                    onCheckedChange = { vibrationEnabled = it },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(apiKey, model, ttsEnabled, beepsEnabled, vibrationEnabled)
                }
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun SettingSwitchRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
