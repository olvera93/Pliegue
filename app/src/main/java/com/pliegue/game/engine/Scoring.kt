package com.pliegue.game.engine

import kotlin.math.roundToInt

object Scoring {
    const val BASE = 100
    const val PERFECT_BONUS = 50

    /** Multiplicador según los dobleces buenos seguidos que había antes de este: ×1, ×1,2, ×1,5 y ×2. */
    fun streakMultiplier(streak: Int): Float = when {
        streak <= 0 -> 1f
        streak == 1 -> 1.2f
        streak == 2 -> 1.5f
        else -> 2f
    }

    /** Cada punto vale 100 × los puntos del doblez (100, 400, 900…), por la racha, más 50 por Perfecto. */
    fun foldPoints(matched: Int, perfects: Int, streak: Int): Int {
        if (matched <= 0) return 0
        val base = BASE * matched * matched
        return (base * streakMultiplier(streak)).roundToInt() + PERFECT_BONUS * perfects
    }
}

enum class Medal(val threshold: Int, val label: String) {
    Bronze(1_500, "Bronce"),
    Silver(3_000, "Plata"),
    Gold(5_000, "Oro");

    companion object {
        fun forScore(score: Int): Medal? = entries.lastOrNull { score >= it.threshold }
    }
}
