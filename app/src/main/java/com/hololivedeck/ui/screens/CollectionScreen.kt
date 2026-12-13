package com.hololivedeck.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hololivedeck.data.catalog.TalentCatalog
import com.hololivedeck.data.database.TalentProgressEntity
import com.hololivedeck.data.models.Branch
import com.hololivedeck.data.models.CharacterDef
import com.hololivedeck.ui.components.TalentPortraitCanvas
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

private enum class StatusFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    ALUMNAE("Alumnae / Legends")
}

@Composable
fun CollectionScreen(
    metaSouls: Int,
    talentProgressMap: Map<String, TalentProgressEntity>,
    unlockCostFor: (CharacterDef) -> Int,
    levelUpCostFor: (Int) -> Int,
    onUnlockTalent: (String) -> Unit,
    onUpgradeTalent: (String) -> Unit,
    onBack: () -> Unit
) {
    var branchFilter by remember { mutableStateOf<Branch?>(null) }
    var generationFilter by remember { mutableStateOf<String?>(null) }
    var statusFilter by remember { mutableStateOf(StatusFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    val allTalents = TalentCatalog.allCharacters
    val unlockedCount = allTalents.count { talentProgressMap[it.id]?.unlocked ?: true }
    val availableGenerations = remember(branchFilter) {
        TalentCatalog.generationsForBranch(branchFilter)
    }

    val filtered = remember(branchFilter, generationFilter, statusFilter, searchQuery) {
        val query = searchQuery.trim().lowercase()
        allTalents.filter { talent ->
            val branchOk = branchFilter == null || talent.branch == branchFilter
            val genOk = generationFilter == null || talent.generation == generationFilter
            val statusOk = when (statusFilter) {
                StatusFilter.ALL -> true
                StatusFilter.ACTIVE -> !talent.isAlumna
                StatusFilter.ALUMNAE -> talent.isAlumna
            }
            val searchOk = query.isEmpty() ||
                talent.name.lowercase().contains(query) ||
                talent.generation.lowercase().contains(query) ||
                talent.synergyTags.any { it.lowercase().contains(query) }
            branchOk && genOk && statusOk && searchOk
        }
    }

    var selectedTalent by remember(filtered) {
        mutableStateOf(filtered.firstOrNull() ?: allTalents.first())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StageMidnight)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // Top Header + Search + Status Chips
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
                        text = "COLLECTION ($unlockedCount/${allTalents.size} UNLOCKED)",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "★ $metaSouls Meta-Souls • Showing ${filtered.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = StarlightGold
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search talent...", color = TextSecondary) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = HoloCyan) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = HoloCyan,
                    unfocusedBorderColor = OutlineSubtle,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .width(210.dp)
                    .height(48.dp)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusFilter.entries.forEach { status ->
                    FilterChip(
                        selected = statusFilter == status,
                        onClick = { statusFilter = status },
                        label = { Text(status.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (status == StatusFilter.ALUMNAE) StarlightGold else IdolMagenta,
                            selectedLabelColor = StageMidnight
                        )
                    )
                }
            }
        }

        // Branch & Generation Filter Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = branchFilter == null,
                onClick = {
                    branchFilter = null
                    generationFilter = null
                },
                label = { Text("All Branches") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = HoloCyan,
                    selectedLabelColor = StageMidnight
                )
            )
            Branch.entries.forEach { branch ->
                FilterChip(
                    selected = branchFilter == branch,
                    onClick = {
                        branchFilter = branch
                        if (generationFilter !in TalentCatalog.generationsForBranch(branch)) {
                            generationFilter = null
                        }
                    },
                    label = { Text(branch.name) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(branch.accentHex),
                        selectedLabelColor = StageMidnight
                    )
                )
            }

            Text(text = "|", color = OutlineSubtle, modifier = Modifier.padding(horizontal = 4.dp))

            FilterChip(
                selected = generationFilter == null,
                onClick = { generationFilter = null },
                label = { Text("All Gens") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = StarlightGold,
                    selectedLabelColor = StageMidnight
                )
            )
            availableGenerations.forEach { gen ->
                FilterChip(
                    selected = generationFilter == gen,
                    onClick = { generationFilter = if (generationFilter == gen) null else gen },
                    label = { Text(gen) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = HoloCyan,
                        selectedLabelColor = StageMidnight
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 136.dp),
                modifier = Modifier
                    .weight(1.3f)
                    .fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { talent ->
                    val isSelected = selectedTalent.id == talent.id
                    val progress = talentProgressMap[talent.id]
                    val unlocked = progress?.unlocked ?: true
                    val permLv = progress?.permanentLevel ?: 1

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(if (unlocked) 1f else 0.58f)
                            .clickable { selectedTalent = talent },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) StageSurface else StageDeepNavy
                        ),
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) HoloCyan else OutlineSubtle
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            TalentPortraitCanvas(character = talent, size = 44.dp)
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = talent.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (!unlocked) {
                                    "LOCKED • ★${unlockCostFor(talent)}"
                                } else {
                                    "Lv.$permLv • ${talent.branch.name}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = when {
                                    !unlocked -> IdolMagenta
                                    talent.isAlumna -> StarlightGold
                                    else -> TextSecondary
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            TalentInspectorPanel(
                talent = selectedTalent,
                progress = talentProgressMap[selectedTalent.id],
                metaSouls = metaSouls,
                unlockCost = unlockCostFor(selectedTalent),
                levelUpCost = levelUpCostFor(talentProgressMap[selectedTalent.id]?.permanentLevel ?: 1),
                onUnlockTalent = { onUnlockTalent(selectedTalent.id) },
                onUpgradeTalent = { onUpgradeTalent(selectedTalent.id) },
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight()
            )
        }
    }
}

@Composable
private fun TalentInspectorPanel(
    talent: CharacterDef,
    progress: TalentProgressEntity?,
    metaSouls: Int,
    unlockCost: Int,
    levelUpCost: Int,
    onUnlockTalent: () -> Unit,
    onUpgradeTalent: () -> Unit,
    modifier: Modifier = Modifier
) {
    val unlocked = progress?.unlocked ?: true
    val permLevel = progress?.permanentLevel ?: 1
    val timesDeployed = progress?.timesDeployed ?: 0

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = StageDeepNavy),
        border = BorderStroke(1.dp, OutlineSubtle),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TalentPortraitCanvas(character = talent, size = 56.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = talent.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "${talent.title} • ${talent.branch.displayName} (${talent.generation})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = HoloCyan
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (talent.isAlumna) {
                            Text(
                                text = "ETERNAL LEGEND",
                                style = MaterialTheme.typography.labelMedium,
                                color = StarlightGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = if (unlocked) "Lv.$permLevel/5 • Runs: $timesDeployed" else "LOCKED",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (unlocked) EmeraldHeal else IdolMagenta,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Unlock / Permanent Level-Up Action
            if (!unlocked) {
                Button(
                    onClick = onUnlockTalent,
                    enabled = metaSouls >= unlockCost,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StarlightGold,
                        contentColor = StageMidnight
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Unlock Talent (★ $unlockCost Meta-Souls)", fontWeight = FontWeight.ExtraBold)
                }
            } else {
                val isMax = permLevel >= 5
                Button(
                    onClick = onUpgradeTalent,
                    enabled = !isMax && metaSouls >= levelUpCost,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isMax) EmeraldHeal else HoloCyan,
                        contentColor = StageMidnight
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = if (isMax) Icons.Default.Lock else Icons.Default.Upgrade,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isMax) "Permanent Lv.5 MAXED" else "Upgrade Permanent Lv.${permLevel + 1} (★ $levelUpCost)",
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val hpBoost = (talent.baseHp * (1f + talent.upgradeScaling.hpPerLevel * (permLevel - 1))).toInt()
                val atkBoost = (talent.baseAtk * (1f + talent.upgradeScaling.atkPerLevel * (permLevel - 1))).toInt()
                val aspdBoost = talent.attackSpeed * (1f + talent.upgradeScaling.aspdPerLevel * (permLevel - 1))
                StatChip("HP", hpBoost.toString())
                StatChip("ATK", atkBoost.toString())
                StatChip("ASPD", String.format("%.2f", aspdBoost))
                StatChip("RANGE", String.format("%.1f", talent.range))
            }

            Text(
                text = "Placement: ${talent.placementPreference.name} | Target: ${talent.targetingRule.name}",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )

            Text(
                text = "Synergies: ${talent.synergyTags.joinToString(" • ")}",
                style = MaterialTheme.typography.labelMedium,
                color = StarlightGold
            )

            val mechanics = buildList {
                if (talent.devourRule.enabled) add("DEVOUR (${(talent.devourRule.statInheritRatio * 100).toInt()}%)")
                if (talent.sacrificeRule.enabled) add("SACRIFICE (+${talent.sacrificeRule.grantSouls} Souls)")
                if (talent.summonRule.enabled) add("SUMMON (${talent.summonRule.tokenName})")
                if (talent.reviveRule.enabled) add("REVIVE (${(talent.reviveRule.restoreHpRatio * 100).toInt()}%)")
                if (talent.evolutionRule.enabled) add("EVOLVE -> ${talent.evolutionRule.evolvedTitle}")
            }
            if (mechanics.isNotEmpty()) {
                Text(
                    text = mechanics.joinToString(" | "),
                    style = MaterialTheme.typography.labelMedium,
                    color = EmeraldHeal,
                    fontWeight = FontWeight.Bold
                )
            }

            AbilityBox(
                label = "PASSIVE — ${talent.passiveAbility.name}",
                description = talent.passiveAbility.description,
                accent = HoloCyan
            )
            AbilityBox(
                label = "ACTIVE — ${talent.activeAbility.name}",
                description = talent.activeAbility.description,
                accent = IdolMagenta
            )
        }
    }
}

@Composable
private fun StatChip(label: String, value: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = StageSurface),
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun AbilityBox(label: String, description: String, accent: Color) {
    Card(
        colors = CardDefaults.cardColors(containerColor = StageSurface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = accent)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = description, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        }
    }
}
