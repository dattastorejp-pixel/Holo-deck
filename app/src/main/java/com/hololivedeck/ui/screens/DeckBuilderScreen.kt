package com.hololivedeck.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.hololivedeck.data.database.SavedDeckEntity
import com.hololivedeck.data.database.TalentProgressEntity
import com.hololivedeck.data.models.Branch
import com.hololivedeck.ui.components.TalentPortraitCanvas
import com.hololivedeck.ui.theme.CrimsonBreach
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
fun DeckBuilderScreen(
    activeDeckIds: List<String>,
    activeDeck: SavedDeckEntity?,
    savedDecks: List<SavedDeckEntity>,
    talentProgressMap: Map<String, TalentProgressEntity>,
    onSelectDeck: (Long) -> Unit,
    onCreateDeck: (String) -> Unit,
    onRenameDeck: (String) -> Unit,
    onDeleteDeck: (Long) -> Unit,
    onAddCard: (String) -> Unit,
    onRemoveCard: (String) -> Unit,
    onResetDeck: () -> Unit,
    onStartBattle: () -> Unit,
    onBack: () -> Unit
) {
    var branchFilter by remember { mutableStateOf<Branch?>(null) }
    var generationFilter by remember { mutableStateOf<String?>(null) }
    var onlyAlumnae by remember { mutableStateOf(false) }

    var showNewDeckDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var deckNameDraft by remember { mutableStateOf("") }

    val cardCounts = activeDeckIds.groupingBy { it }.eachCount()
    val availableGenerations = remember(branchFilter) {
        TalentCatalog.generationsForBranch(branchFilter)
    }

    val filteredRoster = remember(branchFilter, generationFilter, onlyAlumnae, talentProgressMap) {
        TalentCatalog.allCharacters
            .filter { talent ->
                val branchOk = branchFilter == null || talent.branch == branchFilter
                val genOk = generationFilter == null || talent.generation == generationFilter
                val alumnaOk = !onlyAlumnae || talent.isAlumna
                branchOk && genOk && alumnaOk
            }
            .sortedByDescending { talentProgressMap[it.id]?.unlocked ?: true }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StageMidnight)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        // Header Row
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
                Text(
                    text = "DECK BUILDER (${activeDeckIds.size}/16 CARDS, MIN 6)",
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        deckNameDraft = "Encore Squad ${savedDecks.size + 1}"
                        showNewDeckDialog = true
                    },
                    border = BorderStroke(1.dp, StarlightGold.copy(alpha = 0.7f))
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = StarlightGold)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Deck", color = StarlightGold)
                }
                OutlinedButton(
                    onClick = onResetDeck,
                    border = BorderStroke(1.dp, OutlineSubtle)
                ) {
                    Icon(Icons.Default.RestartAlt, contentDescription = null, tint = TextSecondary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset Starter", color = TextPrimary)
                }
                Button(
                    onClick = onStartBattle,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HoloCyan,
                        contentColor = StageMidnight
                    )
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Deploy Deck", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Saved Decks Switcher Bar
        if (savedDecks.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Saved Decks:", style = MaterialTheme.typography.labelMedium, color = StarlightGold)
                savedDecks.forEach { deck ->
                    val isSelected = deck.id == activeDeck?.id
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectDeck(deck.id) },
                        label = { Text(deck.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StarlightGold,
                            selectedLabelColor = StageMidnight
                        )
                    )
                }
                if (activeDeck != null) {
                    IconButton(
                        onClick = {
                            deckNameDraft = activeDeck.name
                            showRenameDialog = true
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Rename Deck", tint = HoloCyan, modifier = Modifier.size(18.dp))
                    }
                    if (savedDecks.size > 1) {
                        IconButton(
                            onClick = { onDeleteDeck(activeDeck.id) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Deck", tint = CrimsonBreach, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Branch / Generation / Alumnae Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 2.dp),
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
            FilterChip(
                selected = onlyAlumnae,
                onClick = { onlyAlumnae = !onlyAlumnae },
                label = { Text("Eternal Legends") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = StarlightGold,
                    selectedLabelColor = StageMidnight
                )
            )
            Text(text = "|", color = OutlineSubtle, modifier = Modifier.padding(horizontal = 4.dp))
            availableGenerations.forEach { gen ->
                FilterChip(
                    selected = generationFilter == gen,
                    onClick = { generationFilter = if (generationFilter == gen) null else gen },
                    label = { Text(gen) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = IdolMagenta,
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
            LazyColumn(
                modifier = Modifier
                    .weight(1.3f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredRoster, key = { it.id }) { talent ->
                    val count = cardCounts[talent.id] ?: 0
                    val progress = talentProgressMap[talent.id]
                    val unlocked = progress?.unlocked ?: true
                    val permLv = progress?.permanentLevel ?: 1

                    Card(
                        modifier = Modifier.alpha(if (unlocked) 1f else 0.55f),
                        colors = CardDefaults.cardColors(containerColor = StageDeepNavy),
                        border = BorderStroke(
                            1.dp,
                            if (count > 0) HoloCyan.copy(alpha = 0.5f) else OutlineSubtle
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                TalentPortraitCanvas(character = talent, size = 42.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = talent.name + if (unlocked && permLv > 1) " (Lv.$permLv)" else "",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (!unlocked) {
                                            "Unlock in Collection • ${talent.branch.name}"
                                        } else {
                                            "${talent.branch.name} • ${talent.generation} • ${talent.placementPreference.name}" +
                                                if (talent.isAlumna) " • Eternal Legend" else ""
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

                            if (!unlocked) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(end = 8.dp)
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = IdolMagenta, modifier = Modifier.size(16.dp))
                                    Text("LOCKED", style = MaterialTheme.typography.labelMedium, color = IdolMagenta)
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onRemoveCard(talent.id) },
                                        enabled = count > 0 && activeDeckIds.size > 6
                                    ) {
                                        Icon(
                                            Icons.Default.Remove,
                                            contentDescription = "Remove copy",
                                            tint = IdolMagenta
                                        )
                                    }
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = HoloCyan,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    IconButton(
                                        onClick = { onAddCard(talent.id) },
                                        enabled = activeDeckIds.size < 16
                                    ) {
                                        Icon(
                                            Icons.Default.Add,
                                            contentDescription = "Add copy",
                                            tint = HoloCyan
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Current Deck Summary
            Card(
                modifier = Modifier
                    .weight(0.7f)
                    .fillMaxHeight(),
                colors = CardDefaults.cardColors(containerColor = StageSurface),
                border = BorderStroke(1.dp, OutlineSubtle),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = activeDeck?.name?.uppercase() ?: "ACTIVE DECK LIST",
                        style = MaterialTheme.typography.titleMedium,
                        color = StarlightGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(cardCounts.entries.toList(), key = { it.key }) { (id, qty) ->
                            val talent = TalentCatalog.getCharacter(id)
                            if (talent != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = talent.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (talent.isAlumna) StarlightGold else TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "x$qty",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = HoloCyan
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewDeckDialog) {
        DeckNameDialog(
            title = "Create Saved Deck",
            initialName = deckNameDraft,
            onDismiss = { showNewDeckDialog = false },
            onConfirm = { name ->
                showNewDeckDialog = false
                onCreateDeck(name)
            }
        )
    }

    if (showRenameDialog) {
        DeckNameDialog(
            title = "Rename Active Deck",
            initialName = deckNameDraft,
            onDismiss = { showRenameDialog = false },
            onConfirm = { name ->
                showRenameDialog = false
                onRenameDeck(name)
            }
        )
    }
}

@Composable
private fun DeckNameDialog(
    title: String,
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StageDeepNavy,
        title = { Text(title, color = TextPrimary) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Deck Name") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = HoloCyan,
                    unfocusedBorderColor = OutlineSubtle,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }) {
                Text("Save", color = HoloCyan, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
