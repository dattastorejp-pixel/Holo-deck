package com.hololivedeck.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hololivedeck.data.catalog.StarterCatalog
import com.hololivedeck.ui.components.TalentPortraitCanvas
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
fun MainMenuScreen(
    deckCount: Int,
    activeDeckName: String,
    metaSouls: Int,
    totalWins: Int,
    onStartBattle: () -> Unit,
    onOpenDeckBuilder: () -> Unit,
    onOpenCollection: () -> Unit,
    onOpenUpgrades: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(StageMidnight, StageDeepNavy, Color(0xFF1A1230))
                )
            )
    ) {
        // Concert spotlight backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(HoloCyan.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width * 0.22f, size.height * 0.25f),
                    radius = size.height * 0.75f
                ),
                radius = size.height * 0.75f,
                center = Offset(size.width * 0.22f, size.height * 0.25f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(IdolMagenta.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(size.width * 0.82f, size.height * 0.75f),
                    radius = size.height * 0.65f
                ),
                radius = size.height * 0.65f,
                center = Offset(size.width * 0.82f, size.height * 0.75f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Hero Branding & Featured Roster Strip
            Column(
                modifier = Modifier
                    .weight(1.15f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = StarlightGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "ROGUELIKE GRID AUTO-BATTLER",
                        style = MaterialTheme.typography.labelMedium,
                        color = HoloCyan
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = StageSurface),
                        border = BorderStroke(1.dp, StarlightGold.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "★ $metaSouls META-SOULS • $totalWins WINS",
                            style = MaterialTheme.typography.labelMedium,
                            color = StarlightGold,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "HOLOLIVE DECK",
                    style = MaterialTheme.typography.displaySmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.Black
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Deploy idols across an expanding concert stage, weave Active & Eternal Legend synergies, and hold the breach line against corrupted waves.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                Spacer(modifier = Modifier.height(14.dp))

                Card(
                    colors = CardDefaults.cardColors(containerColor = StageSurface.copy(alpha = 0.85f)),
                    border = BorderStroke(1.dp, OutlineSubtle),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "FEATURED ENCORE ROSTER (${StarterCatalog.starterCharacters.size} CARDS • ACTIVE & ALUMNAE)",
                            style = MaterialTheme.typography.labelMedium,
                            color = StarlightGold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StarterCatalog.featuredShowcase.forEach { talent ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    TalentPortraitCanvas(character = talent, size = 42.dp)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = talent.name.substringAfter(" "),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (talent.isAlumna) StarlightGold else TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Right Action Console
            Column(
                modifier = Modifier
                    .weight(0.85f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = StageDeepNavy.copy(alpha = 0.92f)),
                    border = BorderStroke(1.dp, HoloCyan.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Button(
                            onClick = onStartBattle,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HoloCyan,
                                contentColor = StageMidnight
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "START: $activeDeckName ($deckCount)",
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenDeckBuilder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp),
                            border = BorderStroke(1.dp, IdolMagenta.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Style, contentDescription = null, tint = IdolMagenta)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("DECK BUILDER", color = TextPrimary, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onOpenCollection,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp),
                            border = BorderStroke(1.dp, StarlightGold.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.CollectionsBookmark, contentDescription = null, tint = StarlightGold)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("TALENT COLLECTION", color = TextPrimary, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onOpenUpgrades,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp),
                            border = BorderStroke(1.dp, HoloCyan.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Upgrade, contentDescription = null, tint = HoloCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("UPGRADES & HISTORY", color = TextPrimary, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp),
                            border = BorderStroke(1.dp, OutlineSubtle),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = null, tint = TextSecondary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("SETTINGS", color = TextPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
