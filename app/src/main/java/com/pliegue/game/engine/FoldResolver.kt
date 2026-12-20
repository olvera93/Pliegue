package com.pliegue.game.engine

import com.pliegue.game.model.Fold
import com.pliegue.game.model.Hole
import com.pliegue.game.model.InkDot
import com.pliegue.game.model.Match
import com.pliegue.game.model.Stain

/** Resultado de aplicar un doblez a la hoja, sin cambiar el estado. Lo usan la vista previa y la confirmación. */
data class FoldResolution(
    val matches: List<Match>,
    /** Puntos de la solapa que no encajaron, con su posición reflejada. */
    val unmatched: List<Pair<InkDot, com.pliegue.game.model.Vec2>>,
    val stained: Boolean,
)

object FoldResolver {

    fun resolve(
        dots: List<InkDot>,
        holes: List<Hole>,
        stains: List<Stain>,
        fold: Fold,
        perfectRatio: Float,
    ): FoldResolution {
        val flapDots = dots.filter { FoldMath.isOnFlap(it.pos, fold) }
        val landings = flapDots.associateWith { FoldMath.reflect(it.pos, fold) }
        // Solo reciben puntos los huecos de la parte fija de la hoja.
        val freeHoles = holes.filter { !FoldMath.isOnFlap(it.pos, fold) }

        data class Candidate(val dot: InkDot, val hole: Hole, val distance: Float)

        val candidates = buildList {
            for ((dot, landing) in landings) {
                for (hole in freeHoles) {
                    val d = landing.distanceTo(hole.pos)
                    if (d <= hole.radius) add(Candidate(dot, hole, d))
                }
            }
        }.sortedBy { it.distance }

        // Asignación voraz: cada punto y cada hueco se usan una sola vez, primero los más cercanos.
        val usedDots = HashSet<Int>()
        val usedHoles = HashSet<Int>()
        val matches = ArrayList<Match>()
        for (c in candidates) {
            if (c.dot.id in usedDots || c.hole.id in usedHoles) continue
            usedDots += c.dot.id
            usedHoles += c.hole.id
            matches += Match(
                dot = c.dot,
                hole = c.hole,
                landing = landings.getValue(c.dot),
                perfect = c.distance <= c.hole.radius * perfectRatio,
            )
        }

        val unmatched = flapDots.filter { it.id !in usedDots }.map { it to landings.getValue(it) }
        val stained = unmatched.any { (_, landing) ->
            stains.any { landing.distanceTo(it.pos) <= it.radius }
        }
        return FoldResolution(matches, unmatched, stained)
    }
}
