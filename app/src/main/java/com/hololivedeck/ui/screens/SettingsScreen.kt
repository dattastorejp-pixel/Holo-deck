package com.hololivedeck.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.unit.dp
import com.hololivedeck.data.models.AppSettingsState
import com.hololivedeck.data.models.GraphicsQuality
import com.hololivedeck.ui.theme.CrimsonBreach
import com.hololivedeck.ui.theme.HoloCyan
import com.hololivedeck.ui.theme.OutlineSubtle
import com.hololivedeck.ui.theme.StageDeepNavy
import com.hololivedeck.ui.theme.StageMidnight
import com.hololivedeck.ui.theme.StarlightGold
import com.hololivedeck.ui.theme.TextPrimary
import com.hololivedeck.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    settings: AppSettingsState,
    exportedSaveJson: String?,
    onToggle8WayAdjacency: (Boolean) -> Unit,
    onSelectDefaultSpeed: (Float) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onMusicVolumeChange: (Float) -> Unit,
    onSfxVolumeChange: (Float) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onSelectGraphicsQuality: (GraphicsQuality) -> Unit,
    onExportSave: () -> Unit,
    onClearExportedSave: () -> Unit,
    onResetAllProgress: () -> Unit,
    onBack: () -> Unit
) {
    var showResetConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StageMidnight)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary
                )
            }
            Text(
                text = "STAGE, AUDIO & SAVE SETTINGS",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary
            )
        }

        SettingSwitchRow(
            title = "8-Way Diagonal Adjacency",
            subtitle = "When enabled, adjacent unit auras and placement checks include diagonals (8-way). Disable for strict 4-way orthogonal.",
            checked = settings.use8WayAdjacency,
            onCheckedChange = onToggle8WayAdjacency
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = StageDeepNavy),
            border = BorderStroke(1.dp, OutlineSubtle),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Default Simulation Speed", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        "20 TPS deterministic simulation step rate with 1x or 2x speed multiplier.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1f to "1x Normal", 2f to "2x Fast").forEach { (speed, label) ->
                        FilterChip(
                            selected = settings.defaultSpeedMultiplier == speed,
                            onClick = { onSelectDefaultSpeed(speed) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = HoloCyan,
                                selectedLabelColor = StageMidnight
                            )
                        )
                    }
                }
            }
        }

        SettingSwitchRow(
            title = "Audio Master Toggle",
            subtitle = "Enable procedural synth BGM and combat sound effects.",
            checked = settings.soundEnabled,
            onCheckedChange = onToggleSound
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = StageDeepNavy),
            border = BorderStroke(1.dp, OutlineSubtle),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Stage Synth BGM Volume", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("${(settings.musicVolume * 100).toInt()}%", color = HoloCyan, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = settings.musicVolume,
                    onValueChange = onMusicVolumeChange,
                    enabled = settings.soundEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = HoloCyan,
                        activeTrackColor = HoloCyan
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Combat & UI SFX Volume", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("${(settings.sfxVolume * 100).toInt()}%", color = StarlightGold, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = settings.sfxVolume,
                    onValueChange = onSfxVolumeChange,
                    enabled = settings.soundEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = StarlightGold,
                        activeTrackColor = StarlightGold
                    )
                )
            }
        }

        SettingSwitchRow(
            title = "Haptic Feedback",
            subtitle = "Vibrate on unit lock, deployment, devour/sacrifice, and boss alerts.",
            checked = settings.hapticsEnabled,
            onCheckedChange = onToggleHaptics
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = StageDeepNavy),
            border = BorderStroke(1.dp, OutlineSubtle),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Stage Graphics Quality", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        "Control aura pulses, spotlight gradients, and floating damage text density.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GraphicsQuality.entries.forEach { quality ->
                        FilterChip(
                            selected = settings.graphicsQuality == quality,
                            onClick = { onSelectGraphicsQuality(quality) },
                            label = { Text(quality.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = HoloCyan,
                                selectedLabelColor = StageMidnight
                            )
                        )
                    }
                }
            }
        }

        // Save Data Export & Reset
        Card(
            colors = CardDefaults.cardColors(containerColor = StageDeepNavy),
            border = BorderStroke(1.dp, OutlineSubtle),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Save Data Management", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        "Inspect JSON save summary or reset Room unlocks, decks, and Meta-Souls.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onExportSave,
                        border = BorderStroke(1.dp, HoloCyan.copy(alpha = 0.7f))
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, tint = HoloCyan)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export JSON", color = HoloCyan)
                    }
                    Button(
                        onClick = { showResetConfirm = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrimsonBreach,
                            contentColor = TextPrimary
                        )
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset Save")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Active Enemy Breach Cap: ${settings.breachCap} simultaneous enemies",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary
        )
    }

    if (exportedSaveJson != null) {
        AlertDialog(
            onDismissRequest = onClearExportedSave,
            containerColor = StageDeepNavy,
            title = { Text("Hololive Deck Save Export (JSON)", color = StarlightGold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(exportedSaveJson, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                }
            },
            confirmButton = {
                TextButton(onClick = onClearExportedSave) {
                    Text("Close", color = HoloCyan)
                }
            }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = StageDeepNavy,
            title = { Text("Reset All Saved Progress?", color = CrimsonBreach) },
            text = {
                Text(
                    "This will reset your Meta-Souls, permanent upgrades, unlocked talents, saved decks, and run history back to fresh defaults.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        onResetAllProgress()
                    }
                ) {
                    Text("Reset Everything", color = CrimsonBreach, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel", color = HoloCyan)
                }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = StageDeepNavy),
        border = BorderStroke(1.dp, OutlineSubtle),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = StageMidnight,
                    checkedTrackColor = HoloCyan
                )
            )
        }
    }
}
