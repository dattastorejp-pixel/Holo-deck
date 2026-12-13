package com.hololivedeck.game

import kotlin.random.Random

class DeckManager(
    initialDeckIds: List<String>,
    private val random: Random
) {
    private val drawPile: MutableList<String> = initialDeckIds.toMutableList().apply {
        shuffle(random)
    }
    private val discardPile: MutableList<String> = mutableListOf()

    fun peekNextCardId(): String? {
        if (drawPile.isEmpty() && discardPile.isNotEmpty()) {
            reshuffleDiscard()
        }
        return drawPile.firstOrNull()
    }

    fun drawNextCardId(): String? {
        if (drawPile.isEmpty()) {
            if (discardPile.isEmpty()) return null
            reshuffleDiscard()
        }
        return drawPile.removeAt(0)
    }

    fun discard(cardId: String) {
        discardPile.add(cardId)
    }

    fun addCardToDeck(cardId: String) {
        drawPile.add(cardId)
        drawPile.shuffle(random)
    }

    private fun reshuffleDiscard() {
        drawPile.addAll(discardPile)
        discardPile.clear()
        drawPile.shuffle(random)
    }

    fun snapshotDrawPile(): List<String> = drawPile.toList()

    fun snapshotDiscardPile(): List<String> = discardPile.toList()
}
