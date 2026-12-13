package com.hololivedeck.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hololivedeck.data.database.PlayerProfileEntity
import com.hololivedeck.data.database.RunHistoryEntity
import com.hololivedeck.data.models.CursorPowerType
import com.hololivedeck.data.repository.GameRepository
import com.hololivedeck.data.repository.MetaUpgradeStat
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun UpgradesScreen(
    profile: PlayerProfileEntity,
    runHistory: List<RunHistoryEntity>,
    metaUpgradeCost: (MetaUpgradeStat, Int) -> Int,
    cursorPowerCost: (CursorPowerType) -> Int,
    onPurchaseStatUpgrade: (MetaUpgradeStat) -> Unit,
    onUnlockCursorPower: (CursorPowerType) -> Unit,
    onBack: () -> Unit
) {
    val unlockedPowers = GameRepository.parseUnlockedPowers(profile.unlockedCursorPowers)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StageMidnight)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary
                    )
                }
                Column {
                    Text(
                        text = "STAGE UPGRADES & RUN HISTORY",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "Runs: ${profile.totalRunsPlayed}  •  Wins: ${profile.totalWins}  •  Best Wave: ${profile.bestWaveReached}/8",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = StageSurface),
                border = BorderStroke(1.5.dp, StarlightGold),
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = StarlightGold)
                    Text(
                        text = "${profile.metaSouls} META-SOULS",
                        style = MaterialTheme.typography.titleMedium,
                        color = StarlightGold,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Left Pane: Meta Stat Upgrades + Cursor Power Permanent Unlocks
            Column(
                modifier = Modifier
                    .weight(1.25f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "PERMANENT IDOL BOOSTS",
                    style = MaterialTheme.typography.titleMedium,
                    color = HoloCyan,
                    fontWeight = FontWeight.Bold
                )

                MetaUpgradeStat.entries.forEach { stat ->
                    val tier = when (stat) {
                        MetaUpgradeStat.ATK -> profile.atkUpgradeTier
                        MetaUpgradeStat.HP -> profile.hpUpgradeTier
                        MetaUpgradeStat.ASPD -> profile.aspdUpgradeTier
                        MetaUpgradeStat.STARTING_SOULS -> profile.startingSoulsTier
                    }
                    val isMaxed = tier >= stat.maxTier
                    val cost = metaUpgradeCost(stat, tier)
                    val canAfford = !isMaxed && profile.metaSouls >= cost

                    Card(
                        colors = CardDefaults.cardColors(containerColor = StageDeepNavy),
                        border = BorderStroke(1.dp, if (tier > 0) HoloCyan.copy(alpha = 0.45f) else OutlineSubtle),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "${stat.title} (Tier $tier/${stat.maxTier})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = stat.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { (tier.toFloat() / stat.maxTier).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp),
                                    color = HoloCyan,
                                    trackColor = StageSurface
                                )
                            }

                            Button(
                                onClick = { onPurchaseStatUpgrade(stat) },
                                enabled = canAfford,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isMaxed) EmeraldHeal else StarlightGold,
                                    contentColor = StageMidnight
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Upgrade, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isMaxed) "MAXED" else "★ $cost",
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "TOUCHSCREEN CURSOR POWERS (WAVE 1 UNLOCK)",
                    style = MaterialTheme.typography.titleMedium,
                    color = IdolMagenta,
                    fontWeight = FontWeight.Bold
                )

                CursorPowerType.entries.forEach { power ->
                    val unlocked = power in unlockedPowers
                    val cost = cursorPowerCost(power)
                    val canAfford = !unlocked && profile.metaSouls >= cost

                    Card(
                        colors = CardDefaults.cardColors(containerColor = StageDeepNavy),
                        border = BorderStroke(
                            1.dp,
                            if (unlocked) EmeraldHeal.copy(alpha = 0.55f) else OutlineSubtle
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "${power.displayName} (${power.cooldownTicks / 20}s CD)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (unlocked) StarlightGold else TextPrimary
                                )
                                Text(
                                    text = power.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }

                            if (unlocked) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldHeal)
                                    Text(
                                        text = "ACTIVE",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldHeal,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Button(
                                    onClick = { onUnlockCursorPower(power) },
                                    enabled = canAfford,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = IdolMagenta,
                                        contentColor = TextPrimary
                                    ),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "Unlock ★ $cost",
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Right Pane: Run History
            Card(
                modifier = Modifier
                    .weight(0.85f)
                    .fillMaxHeight(),
                colors = CardDefaults.cardColors(containerColor = StageDeepNavy),
                border = BorderStroke(1.dp, OutlineSubtle),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.History, contentDescription = null, tint = StarlightGold)
                        Text(
                            text = "RECENT RUN HISTORY (${runHistory.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = StarlightGold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (runHistory.isEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No stage runs recorded yet.",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Complete or fall in a run to earn Meta-Souls and log your Encore history!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(runHistory, key = { it.id }) { run ->
                                val statusColor = if (run.victory) EmeraldHeal else CrimsonBreach
                                val formattedDate = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
                                    .format(Date(run.timestampMillis))

                                Card(
                                    colors = CardDefaults.cardColors(containerColor = StageSurface),
                                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (run.victory) "ENCORE VICTORY" else "STAGE BREACHED",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = statusColor,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            Text(
                                                text = "+${run.metaSoulsAwarded} ★",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = StarlightGold,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = "${run.deckName} • Wave ${run.waveReached}/8 • ${run.totalKills} KO",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${run.relicsSummary} • $formattedDate",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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
}
