package com.hololivedeck.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.hololivedeck.ui.screens.BattleScreen
import com.hololivedeck.ui.screens.CollectionScreen
import com.hololivedeck.ui.screens.DeckBuilderScreen
import com.hololivedeck.ui.screens.MainMenuScreen
import com.hololivedeck.ui.screens.SettingsScreen
import com.hololivedeck.ui.screens.UpgradesScreen
import com.hololivedeck.ui.viewmodel.HololiveViewModel

object Routes {
    const val MENU = "menu"
    const val BATTLE = "battle"
    const val COLLECTION = "collection"
    const val DECK_BUILDER = "deck_builder"
    const val UPGRADES = "upgrades"
    const val SETTINGS = "settings"
}

@Composable
fun HololiveDeckNavHost(viewModel: HololiveViewModel) {
    val navController = rememberNavController()
    val gameState by viewModel.gameState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val talentProgressMap by viewModel.talentProgressMap.collectAsStateWithLifecycle()
    val savedDecks by viewModel.savedDecks.collectAsStateWithLifecycle()
    val activeDeck by viewModel.activeDeck.collectAsStateWithLifecycle()
    val activeDeckIds by viewModel.activeDeckIds.collectAsStateWithLifecycle()
    val activeDeckName by viewModel.activeDeckName.collectAsStateWithLifecycle()
    val runHistory by viewModel.runHistory.collectAsStateWithLifecycle()
    val exportedSaveJson by viewModel.exportedSaveJson.collectAsStateWithLifecycle()
    val lastAwardedMetaSouls by viewModel.lastAwardedMetaSouls.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = Routes.MENU
    ) {
        composable(Routes.MENU) {
            MainMenuScreen(
                deckCount = activeDeckIds.size,
                activeDeckName = activeDeckName,
                metaSouls = profile.metaSouls,
                totalWins = profile.totalWins,
                onStartBattle = {
                    viewModel.startNewBattle()
                    navController.navigate(Routes.BATTLE)
                },
                onOpenDeckBuilder = {
                    viewModel.playUiTap()
                    navController.navigate(Routes.DECK_BUILDER)
                },
                onOpenCollection = {
                    viewModel.playUiTap()
                    navController.navigate(Routes.COLLECTION)
                },
                onOpenUpgrades = {
                    viewModel.playUiTap()
                    navController.navigate(Routes.UPGRADES)
                },
                onOpenSettings = {
                    viewModel.playUiTap()
                    navController.navigate(Routes.SETTINGS)
                }
            )
        }

        composable(Routes.BATTLE) {
            BattleScreen(
                state = gameState,
                graphicsQuality = settings.graphicsQuality,
                lastAwardedMetaSouls = lastAwardedMetaSouls,
                onCellTap = viewModel::onCellTapped,
                onCellLongPress = viewModel::onCellLongPressed,
                onTriggerCursorPower = viewModel::triggerCursorPower,
                onSelectReward = viewModel::selectRewardOption,
                onToggleLockSelectedCell = viewModel::toggleLockSelectedCell,
                onDeployNext = viewModel::deployNextCard,
                onSkipDeploy = viewModel::skipDeployCountdown,
                onTogglePause = viewModel::togglePause,
                onToggleSpeed = viewModel::toggleSpeed,
                onRestartRun = viewModel::startNewBattle,
                onExitToMenu = {
                    viewModel.playUiTap()
                    navController.popBackStack(Routes.MENU, inclusive = false)
                }
            )
        }

        composable(Routes.COLLECTION) {
            CollectionScreen(
                metaSouls = profile.metaSouls,
                talentProgressMap = talentProgressMap,
                unlockCostFor = viewModel.repository::unlockCostFor,
                levelUpCostFor = viewModel.repository::permanentLevelUpCost,
                onUnlockTalent = viewModel::unlockTalent,
                onUpgradeTalent = viewModel::upgradeTalentPermanent,
                onBack = {
                    viewModel.playUiTap()
                    navController.popBackStack()
                }
            )
        }

        composable(Routes.DECK_BUILDER) {
            DeckBuilderScreen(
                activeDeckIds = activeDeckIds,
                activeDeck = activeDeck,
                savedDecks = savedDecks,
                talentProgressMap = talentProgressMap,
                onSelectDeck = viewModel::selectActiveDeck,
                onCreateDeck = viewModel::createNewDeck,
                onRenameDeck = viewModel::renameActiveDeck,
                onDeleteDeck = viewModel::deleteDeck,
                onAddCard = viewModel::addCardToDeck,
                onRemoveCard = viewModel::removeCardFromDeck,
                onResetDeck = viewModel::resetStarterDeck,
                onStartBattle = {
                    viewModel.startNewBattle()
                    navController.navigate(Routes.BATTLE) {
                        popUpTo(Routes.MENU)
                    }
                },
                onBack = {
                    viewModel.playUiTap()
                    navController.popBackStack()
                }
            )
        }

        composable(Routes.UPGRADES) {
            UpgradesScreen(
                profile = profile,
                runHistory = runHistory,
                metaUpgradeCost = viewModel.repository::metaUpgradeCost,
                cursorPowerCost = viewModel.repository::cursorPowerUnlockCost,
                onPurchaseStatUpgrade = viewModel::purchaseMetaStatUpgrade,
                onUnlockCursorPower = viewModel::unlockCursorPowerPermanently,
                onBack = {
                    viewModel.playUiTap()
                    navController.popBackStack()
                }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                settings = settings,
                exportedSaveJson = exportedSaveJson,
                onToggle8WayAdjacency = viewModel::updateUse8WayAdjacency,
                onSelectDefaultSpeed = viewModel::updateDefaultSpeed,
                onToggleSound = viewModel::updateSoundEnabled,
                onMusicVolumeChange = viewModel::updateMusicVolume,
                onSfxVolumeChange = viewModel::updateSfxVolume,
                onToggleHaptics = viewModel::updateHapticsEnabled,
                onSelectGraphicsQuality = viewModel::updateGraphicsQuality,
                onExportSave = viewModel::exportSave,
                onClearExportedSave = viewModel::clearExportedSave,
                onResetAllProgress = viewModel::resetAllProgress,
                onBack = {
                    viewModel.playUiTap()
                    navController.popBackStack()
                }
            )
        }
    }
}
