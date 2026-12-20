package com.pliegue.game.puzzle

import com.pliegue.game.model.Vec2

/** Una hoja del modo Puzle, en unidades de hoja con proporción [Puzzle.ASPECT]. */
data class PuzzleLevel(
    val number: Int,
    val title: String,
    val hint: String,
    /** Mínimo de dobleces para resolverla: tres estrellas. */
    val par: Int,
    val dots: List<Vec2>,
    val holes: List<Vec2>,
    val stains: List<Vec2>,
)

object Puzzle {
    /** Todas las hojas del modo Puzle tienen la misma proporción (alto / ancho). */
    const val ASPECT = 1.5f
    const val HOLE_RADIUS = 0.085f
    const val CHAPTER_NAME = "Capítulo 1 · Papel"

    val levels: List<PuzzleLevel> get() = Chapter1.levels
    val maxStars: Int get() = levels.size * 3

    /** Tres estrellas con el mínimo de dobleces, dos con uno más, una en cualquier otro caso. */
    fun stars(moves: Int, par: Int): Int = when {
        moves <= par -> 3
        moves == par + 1 -> 2
        else -> 1
    }
}
