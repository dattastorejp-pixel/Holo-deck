package com.hololivedeck.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hololivedeck.data.catalog.RelicCatalog
import com.hololivedeck.data.catalog.TalentCatalog
import com.hololivedeck.data.models.CursorPowerType
import com.hololivedeck.data.models.GraphicsQuality
import com.hololivedeck.data.models.RelicDef
import com.hololivedeck.game.CursorPowerStatus
import com.hololivedeck.game.EnemyInstance
import com.hololivedeck.game.GamePhase
import com.hololivedeck.game.GameState
import com.hololivedeck.game.WaveModifierType
import com.hololivedeck.ui.components.BattlefieldCanvas
import com.hololivedeck.ui.components.RewardDraftOverlay
import com.hololivedeck.ui.components.TalentPortraitCanvas
import com.hololivedeck.ui.theme.CrimsonBreach
import com.hololivedeck.ui.theme.EmeraldHeal
import com.hololivedeck.ui.theme.HoloCyan
import com.hololivedeck.ui.theme.IdolMagenta
import com.hololivedeck.ui.theme.OutlineSubtle
import com.hololivedeck.ui.theme.StageDeepNavy
import com.hololivedeck.ui.theme.StageMidnight
import com.hololivedeck.ui.theme.StageSurface
import com.hololivedeck.ui.theme.StarlightGold
import com.hololivedeck.ui.theme.TextPrimary
import com.hololivedeck.ui.theme.TextSecondary

@Composable
fun BattleScreen(
    state: GameState,
    graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    lastAwardedMetaSouls: Int? = null,
    onCellTap: (Int, Int) -> Unit,
    onCellLongPress: (Int, Int) -> Unit,
    onTriggerCursorPower: (CursorPowerType) -> Unit,
    onSelectReward: (String) -> Unit,
    onToggleLockSelectedCell: () -> Unit,
    onDeployNext: () -> Unit,
    onSkipDeploy: () -> Unit,
    onTogglePause: () -> Unit,
    onToggleSpeed: () -> Unit,
    onRestartRun: () -> Unit,
    onExitToMenu: () -> Unit
) {
    var showRetreatConfirm by remember { mutableStateOf(false) }
    var inspectedRelic by remember { mutableStateOf<RelicDef?>(null) }

    BackHandler {
        if (state.phase == GamePhase.VICTORY || state.phase == GamePhase.DEFEAT) {
            onExitToMenu()
        } else {
            showRetreatConfirm = true
        }
    }

    val selectedCellData = state.selectedCell?.let { coord ->
        state.cells.firstOrNull { it.col == coord.col && it.row == coord.row }
    }
    val selectedUnit = state.selectedCell?.let { coord ->
        state.units.firstOrNull { it.col == coord.col && it.row == coord.row }
    }
    val nextCardDef = state.nextDrawCardId?.let { TalentCatalog.getCharacter(it) }
    val activeBoss = state.enemies.firstOrNull { it.isBoss }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StageMidnight)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            BattleTopHud(
                state = state,
                onInspectRelic = { inspectedRelic = it },
                onTogglePause = onTogglePause,
                onToggleSpeed = onToggleSpeed,
                onRequestExit = { showRetreatConfirm = true }
            )

            if (state.activeWaveModifier.type != WaveModifierType.NONE) {
                Spacer(modifier = Modifier.height(4.dp))
                WaveModifierBanner(state = state)
            }

            if (activeBoss != null) {
                Spacer(modifier = Modifier.height(4.dp))
                BossHpBar(boss = activeBoss)
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Left/Center: Grid Arena + Cursor Powers HUD
                Column(
                    modifier = Modifier
                        .weight(1.68f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        colors = CardDefaults.cardColors(containerColor = StageDeepNavy),
                        border = BorderStroke(1.dp, OutlineSubtle),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            BattlefieldCanvas(
                                state = state,
                                graphicsQuality = graphicsQuality,
                                onCellTap = onCellTap,
                                onCellLongPress = onCellLongPress,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(StageSurface.copy(alpha = 0.85f))
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = state.lastEventBanner ?: "Stage Ready",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                val activeSynSummary = state.activeSynergies
                                    .filter { it.isActive }
                                    .take(3)
                                    .joinToString(" • ") { "${it.tag} (${it.count})" }
                                if (activeSynSummary.isNotEmpty()) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = activeSynSummary,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = StarlightGold,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // 5 Touchscreen Cursor Powers HUD Bar
                    CursorPowerHudBar(
                        powers = state.cursorPowers,
                        armedPower = state.armedCursorPower,
                        onTriggerPower = onTriggerCursorPower
                    )
                }

                // Right: Deck Draw + Unit Inspector Dock
                Column(
                    modifier = Modifier
                        .weight(0.72f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = StageDeepNavy),
                        border = BorderStroke(1.dp, HoloCyan.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("NEXT DRAW", style = MaterialTheme.typography.labelMedium, color = HoloCyan)
                                Text(
                                    text = "Deck ${state.drawPileIds.size} | Disc ${state.discardPileIds.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                            }

                            if (nextCardDef != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TalentPortraitCanvas(character = nextCardDef, size = 36.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = nextCardDef.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${nextCardDef.placementPreference.name} • ${if (nextCardDef.isAlumna) "Eternal Legend" else nextCardDef.generation}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (nextCardDef.isAlumna) StarlightGold else TextSecondary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            val isDeploying = state.phase == GamePhase.DEPLOYING
                            Button(
                                onClick = onDeployNext,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp),
                                enabled = state.phase == GamePhase.DEPLOYING ||
                                    (state.phase == GamePhase.COMBAT && state.souls >= 4),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDeploying) HoloCyan else IdolMagenta,
                                    contentColor = if (isDeploying) StageMidnight else TextPrimary
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isDeploying) "Deploy Free" else "Deploy (4 Souls)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (isDeploying) {
                                OutlinedButton(
                                    onClick = onSkipDeploy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(32.dp),
                                    border = BorderStroke(1.dp, StarlightGold.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "Start Wave (${(state.waveInfo.deployCountdownTicks / 20f).let { String.format("%.1fs", it) }})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = StarlightGold
                                    )
                                }
                            }
                        }
                    }

                    // Selected Cell / Unit Inspector
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        colors = CardDefaults.cardColors(containerColor = StageDeepNavy),
                        border = BorderStroke(1.dp, OutlineSubtle),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (selectedUnit != null && selectedCellData != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${selectedUnit.name} Lv.${selectedUnit.level}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${selectedUnit.branch.name} • ${selectedUnit.generation}" +
                                                if (selectedUnit.isEvolved) " • EVOLVED" else "",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selectedUnit.isAlumna) StarlightGold else HoloCyan
                                        )
                                    }
                                    IconButton(onClick = onToggleLockSelectedCell, modifier = Modifier.size(30.dp)) {
                                        Icon(
                                            imageVector = if (selectedCellData.isPositionLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                            contentDescription = "Toggle Cell Lock",
                                            tint = if (selectedCellData.isPositionLocked) StarlightGold else TextSecondary
                                        )
                                    }
                                }

                                Text(
                                    text = "HP ${selectedUnit.hp}/${selectedUnit.maxHp}  •  ATK ${selectedUnit.effectiveAtk}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldHeal
                                )
                                Text(
                                    text = "SPD ${String.format("%.2f", selectedUnit.effectiveAttackSpeed)}  •  RNG ${String.format("%.1f", selectedUnit.range)}  •  KO ${selectedUnit.kills}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                                if (selectedUnit.gluttonyStacks > 0) {
                                    Text(
                                        text = "[Gluttony] Stacks: ${selectedUnit.gluttonyStacks} (+${selectedUnit.inheritedAtkBonus} ATK absorbed)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = StarlightGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (selectedUnit.pacifiedForWave) {
                                    Text(
                                        text = "CURSED [The Pacifist]: Forced to heal enemies this wave",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldHeal,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "Passive: ${selectedUnit.passiveName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = HoloCyan
                                )
                                Text(
                                    text = selectedUnit.passiveDescription,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                                Text(
                                    text = "Active: ${selectedUnit.activeName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = IdolMagenta
                                )
                                Text(
                                    text = selectedUnit.activeDescription,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            } else if (selectedCellData != null) {
                                Text(
                                    text = "CELL (${selectedCellData.col + 1}, ${selectedCellData.row + 1})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = HoloCyan
                                )
                                Text(
                                    text = "Tile Type: ${selectedCellData.tileType.name}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                                if (selectedCellData.hasFlesh) {
                                    Text(
                                        text = "Flesh Item: +${selectedCellData.fleshAtkValue} ATK / +${selectedCellData.fleshAtkValue * 2} HP on consume",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFFF43F5E),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (selectedCellData.isDestroyed) {
                                    Text(
                                        text = "VOID: Tile destroyed by The Destroyer until defeated.",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CrimsonBreach,
                                        fontWeight = FontWeight.Bold
                                    )
                                } else {
                                    OutlinedButton(
                                        onClick = onToggleLockSelectedCell,
                                        modifier = Modifier.fillMaxWidth(),
                                        border = BorderStroke(1.dp, StarlightGold.copy(alpha = 0.6f))
                                    ) {
                                        Text(
                                            text = if (selectedCellData.isPositionLocked) "Unlock Cell" else "Lock Cell",
                                            color = StarlightGold
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "STAGE INTEL (${state.gridCols}×${state.gridRows})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = StarlightGold
                                )
                                Text(
                                    text = "Tap any cell to inspect. Long-press any cell to Lock/Unlock (Manager's Command).",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                                Text(
                                    text = "Units: ${state.units.size}/${state.gridCols * state.gridRows}  •  KO: ${state.totalKills}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = HoloCyan
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.phase == GamePhase.REWARD_DRAFT && state.pendingRewards.isNotEmpty()) {
            RewardDraftOverlay(
                waveCleared = state.waveInfo.waveNumber,
                rewards = state.pendingRewards,
                onSelectReward = onSelectReward
            )
        }

        if (state.phase == GamePhase.PAUSED ||
            state.phase == GamePhase.VICTORY ||
            state.phase == GamePhase.DEFEAT
        ) {
            BattleEndOrPauseOverlay(
                state = state,
                lastAwardedMetaSouls = lastAwardedMetaSouls,
                onResume = onTogglePause,
                onRestart = onRestartRun,
                onExit = onExitToMenu
            )
        }

        if (inspectedRelic != null) {
            AlertDialog(
                onDismissRequest = { inspectedRelic = null },
                containerColor = StageDeepNavy,
                title = {
                    Text("${inspectedRelic!!.emblem} ${inspectedRelic!!.name}", color = StarlightGold)
                },
                text = {
                    Text(inspectedRelic!!.description, color = TextPrimary)
                },
                confirmButton = {
                    TextButton(onClick = { inspectedRelic = null }) {
                        Text("Close", color = HoloCyan)
                    }
                }
            )
        }

        if (showRetreatConfirm) {
            AlertDialog(
                onDismissRequest = { showRetreatConfirm = false },
                containerColor = StageDeepNavy,
                title = { Text("Retreat to Menu?", color = TextPrimary) },
                text = { Text("Leaving now ends the current stage run.", color = TextSecondary) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showRetreatConfirm = false
                            onExitToMenu()
                        }
                    ) {
                        Text("Retreat", color = CrimsonBreach, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showRetreatConfirm = false }) {
                        Text("Stay", color = HoloCyan)
                    }
                }
            )
        }
    }
}

@Composable
private fun WaveModifierBanner(state: GameState) {
    val modifier = state.activeWaveModifier
    val affectedName = modifier.affectedUnitId?.let { id ->
        state.units.firstOrNull { it.instanceId == id }?.name
    }
    val statusSuffix = when (modifier.type) {
        WaveModifierType.THE_PACIFIST -> if (affectedName != null) " • Target: $affectedName" else ""
        WaveModifierType.THE_DESTROYER -> if (modifier.destroyedCoords.isNotEmpty()) {
            " • ${modifier.destroyedCoords.size} Tiles Shattered"
        } else {
            " • Tiles Restored"
        }
        WaveModifierType.NONE -> ""
    }
    val accent = if (modifier.type == WaveModifierType.THE_PACIFIST) EmeraldHeal else CrimsonBreach

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D1120)),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.8f)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = modifier.type.title.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = modifier.type.description + statusSuffix,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BossHpBar(boss: EnemyInstance) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF280F1E)),
        border = BorderStroke(1.dp, CrimsonBreach),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "${boss.emblem} ${boss.name.uppercase()} [PHASE ${boss.bossPhase}]",
                style = MaterialTheme.typography.labelMedium,
                color = StarlightGold,
                fontWeight = FontWeight.ExtraBold
            )
            LinearProgressIndicator(
                progress = { (boss.hp.toFloat() / boss.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f) },
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp),
                color = CrimsonBreach,
                trackColor = StageSurface
            )
            Text(
                text = "HP ${boss.hp}/${boss.maxHp}" + if (boss.shield > 0) " (+${boss.shield} SHD)" else "",
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary
            )
        }
    }
}

@Composable
private fun CursorPowerHudBar(
    powers: List<CursorPowerStatus>,
    armedPower: CursorPowerType?,
    onTriggerPower: (CursorPowerType) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        powers.forEach { power ->
            val isArmed = armedPower == power.type
            val isActive = power.activeRemainingTicks > 0
            val onCd = power.cooldownRemainingTicks > 0
            val borderColor = when {
                isArmed -> StarlightGold
                isActive -> EmeraldHeal
                power.unlocked && !onCd -> HoloCyan.copy(alpha = 0.7f)
                else -> OutlineSubtle
            }

            Card(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clickable(enabled = power.unlocked && !onCd) {
                        onTriggerPower(power.type)
                    },
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        isArmed -> Color(0xFF332712)
                        isActive -> Color(0xFF123026)
                        power.unlocked -> StageDeepNavy
                        else -> Color(0xFF0C101C)
                    }
                ),
                border = BorderStroke(1.5.dp, borderColor),
                shape = RoundedCornerShape(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = power.type.shortLabel.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (power.unlocked) TextPrimary else TextSecondary,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                    val statusText = when {
                        !power.unlocked -> power.unlockHint
                        isArmed -> "TAP CELL"
                        isActive -> "ON ${(power.activeRemainingTicks / 20f).let { String.format("%.1fs", it) }}"
                        onCd -> "${(power.cooldownRemainingTicks / 20f).let { String.format("%.0fs", it) }}"
                        else -> "READY"
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            !power.unlocked -> TextSecondary
                            isActive -> EmeraldHeal
                            isArmed -> StarlightGold
                            onCd -> IdolMagenta
                            else -> HoloCyan
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun BattleTopHud(
    state: GameState,
    onInspectRelic: (RelicDef) -> Unit,
    onTogglePause: () -> Unit,
    onToggleSpeed: () -> Unit,
    onRequestExit: () -> Unit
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
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.width(175.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = "Stage HP",
                    tint = CrimsonBreach,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "HP ${state.stageHp}/${state.maxStageHp}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                    LinearProgressIndicator(
                        progress = { (state.stageHp.toFloat() / state.maxStageHp.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = if (state.stageHp > 35) EmeraldHeal else CrimsonBreach,
                        trackColor = StageSurface
                    )
                }
            }

            // Wave Counter
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "WAVE ${state.waveInfo.waveNumber}/${state.waveInfo.maxWaves}" +
                        if (state.waveInfo.isBossWave) " [BOSS]" else "",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (state.waveInfo.isBossWave) CrimsonBreach else HoloCyan,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Enemies: ${state.enemies.size}/${state.breachCap}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }

            // Equipped Relics Bar (up to 4)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (slot in 0 until 4) {
                    val relic = state.equippedRelicIds.getOrNull(slot)?.let { RelicCatalog.getRelic(it) }
                    Card(
                        modifier = Modifier
                            .size(30.dp)
                            .clickable(enabled = relic != null) {
                                if (relic != null) onInspectRelic(relic)
                            },
                        colors = CardDefaults.cardColors(containerColor = StageSurface),
                        border = BorderStroke(
                            1.dp,
                            if (relic != null) Color(relic.accentHex) else OutlineSubtle
                        ),
                        shape = RoundedCornerShape(7.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = relic?.emblem ?: "·",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (relic != null) TextPrimary else TextSecondary
                            )
                        }
                    }
                }
            }

            // Souls & Controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = StageSurface),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "★ ${state.souls}",
                        style = MaterialTheme.typography.labelMedium,
                        color = StarlightGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                    )
                }

                OutlinedButton(
                    onClick = onToggleSpeed,
                    border = BorderStroke(1.dp, if (state.speedMultiplier >= 2f) StarlightGold else OutlineSubtle),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FastForward,
                        contentDescription = "Speed",
                        tint = if (state.speedMultiplier >= 2f) StarlightGold else TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "${state.speedMultiplier.toInt()}x",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (state.speedMultiplier >= 2f) StarlightGold else TextPrimary
                    )
                }

                IconButton(onClick = onTogglePause, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = if (state.phase == GamePhase.PAUSED) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = "Pause",
                        tint = HoloCyan
                    )
                }

                IconButton(onClick = onRequestExit, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = "Exit",
                        tint = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun BattleEndOrPauseOverlay(
    state: GameState,
    lastAwardedMetaSouls: Int?,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onExit: () -> Unit
) {
    val title = when (state.phase) {
        GamePhase.PAUSED -> "STAGE PAUSED"
        GamePhase.VICTORY -> "ENCORE VICTORY!"
        GamePhase.DEFEAT -> "STAGE BREACHED"
        else -> ""
    }
    val accent = when (state.phase) {
        GamePhase.VICTORY -> StarlightGold
        GamePhase.DEFEAT -> CrimsonBreach
        else -> HoloCyan
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = StageDeepNavy),
            border = BorderStroke(2.dp, accent),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.width(360.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = accent,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Wave ${state.waveInfo.waveNumber}/${state.waveInfo.maxWaves} • Kills ${state.totalKills} • Relics ${state.equippedRelicIds.size}/4",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                if ((state.phase == GamePhase.VICTORY || state.phase == GamePhase.DEFEAT) && lastAwardedMetaSouls != null) {
                    Text(
                        text = "+$lastAwardedMetaSouls ★ Meta-Souls Saved!",
                        style = MaterialTheme.typography.titleMedium,
                        color = StarlightGold,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                if (state.phase == GamePhase.PAUSED) {
                    Button(
                        onClick = onResume,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HoloCyan,
                            contentColor = StageMidnight
                        )
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Resume Stage", fontWeight = FontWeight.Bold)
                    }
                }

                Button(
                    onClick = onRestart,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IdolMagenta,
                        contentColor = TextPrimary
                    )
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Run", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onExit,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, OutlineSubtle)
                ) {
                    Text("Return to Menu", color = TextPrimary)
                }
            }
        }
    }
}
