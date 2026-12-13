package com.hololivedeck.ui.components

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hololivedeck.data.catalog.RelicCatalog
import com.hololivedeck.data.catalog.TalentCatalog
import com.hololivedeck.game.RewardOption
import com.hololivedeck.ui.theme.HoloCyan
import com.hololivedeck.ui.theme.StageDeepNavy
import com.hololivedeck.ui.theme.StageMidnight
import com.hololivedeck.ui.theme.StageSurface
import com.hololivedeck.ui.theme.StarlightGold
import com.hololivedeck.ui.theme.TextPrimary
import com.hololivedeck.ui.theme.TextSecondary

@Composable
fun RewardDraftOverlay(
    waveCleared: Int,
    rewards: List<RewardOption>,
    onSelectReward: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "WAVE $waveCleared CLEARED — CHOOSE 1 ENCORE REWARD",
                style = MaterialTheme.typography.headlineSmall,
                color = StarlightGold,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(235.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                rewards.forEach { option ->
                    val accent = Color(option.accentHex)
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onSelectReward(option.id) },
                        colors = CardDefaults.cardColors(containerColor = StageDeepNavy),
                        border = BorderStroke(2.dp, accent.copy(alpha = 0.85f)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = option.badge,
                                style = MaterialTheme.typography.labelMedium,
                                color = accent,
                                fontWeight = FontWeight.ExtraBold
                            )

                            when (option) {
                                is RewardOption.DraftTalent -> {
                                    val talent = TalentCatalog.getCharacter(option.characterId)
                                    if (talent != null) {
                                        TalentPortraitCanvas(character = talent, size = 54.dp)
                                    }
                                }
                                is RewardOption.EquipRelic -> {
                                    val relic = RelicCatalog.getRelic(option.relicId)
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = StageSurface),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(
                                            text = relic?.emblem ?: "✦",
                                            style = MaterialTheme.typography.displaySmall,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                                else -> {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = StageSurface),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(
                                            text = when (option) {
                                                is RewardOption.ExpandBattlefield -> "5×4"
                                                is RewardOption.LevelUpTalent -> "LV+"
                                                is RewardOption.UpgradeTiles -> "TILE+"
                                                else -> "★+"
                                            },
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                        )
                                    }
                                }
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = option.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = option.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    maxLines = 3
                                )
                            }

                            Button(
                                onClick = { onSelectReward(option.id) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accent,
                                    contentColor = StageMidnight
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("SELECT", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        }
    }
}
