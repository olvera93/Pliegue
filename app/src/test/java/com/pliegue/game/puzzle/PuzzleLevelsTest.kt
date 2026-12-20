package com.pliegue.game.puzzle

import com.pliegue.game.engine.FoldMath
import com.pliegue.game.engine.GameEngine
import com.pliegue.game.model.Fold
import com.pliegue.game.model.GameState
import com.pliegue.game.model.Phase
import com.pliegue.game.model.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PuzzleLevelsTest {
    private val engine = GameEngine()

    /**
     * Mínimo de dobleces para resolver una hoja. Un doblez útil siempre lleva un punto exactamente a
     * un hueco, así que basta probar el pliegue de cada pareja (punto, hueco) que queda.
     */
    private fun minimumFolds(start: GameState, limit: Int = 6): Int? {
        var frontier = listOf(start)
        val seen = HashSet<Pair<Set<Int>, Set<Int>>>()
        for (depth in 1..limit) {
            val next = ArrayList<GameState>()
            for (s in frontier) {
                for (d in s.dots) for (h in s.holes) {
                    val after = engine.commit(s, Fold(d.pos, h.pos))
                    val outcome = after.lastOutcome ?: continue
                    if (outcome.stained || outcome.matches.isEmpty()) continue
                    if (after.phase == Phase.Finished) return depth
                    val key = after.dots.map { it.id }.toSet() to after.holes.map { it.id }.toSet()
                    if (seen.add(key)) next += after
                }
            }
            frontier = next
        }
        return null
    }

    @Test
    fun everyLevelIsSolvableInExactlyItsPar() {
        for ((i, level) in Puzzle.levels.withIndex()) {
            val start = engine.startPuzzle(level, i)
            assertEquals("hoja ${level.number}", level.par, minimumFolds(start))
        }
    }

    @Test
    fun levelsAreWellFormed() {
        assertEquals(12, Puzzle.levels.size)
        for (level in Puzzle.levels) {
            assertEquals(level.dots.size, level.holes.size)
            val points = level.dots + level.holes
            for (p in points + level.stains) {
                assertTrue("hoja ${level.number}: $p fuera", FoldMath.isInsideSheet(p, Puzzle.ASPECT, 0.085f))
            }
            for (a in points.indices) for (b in a + 1 until points.size) {
                assertTrue("hoja ${level.number}: puntos juntos", points[a].distanceTo(points[b]) >= 0.19f)
            }
            assertTrue("hoja ${level.number}: par > puntos", level.par <= level.dots.size)
        }
    }

    @Test
    fun stainRejectsTheFoldAndItDoesNotCount() {
        val index = Puzzle.levels.indexOfFirst { it.stains.isNotEmpty() }
        val level = Puzzle.levels[index]
        val start = engine.startPuzzle(level, index)
        // Algún doblez de pareja tiene que tocar la mancha mientras están todos los puntos.
        val rejected = start.dots.flatMap { d -> start.holes.map { h -> engine.commit(start, Fold(d.pos, h.pos)) } }
            .first { it.lastOutcome?.stained == true }
        assertEquals(start.dots, rejected.dots)
        assertEquals(0, rejected.puzzle!!.moves)
        assertEquals(start.creases, rejected.creases)
    }

    @Test
    fun blankFoldDoesNotCountAndSolvingGivesStars() {
        val level = Puzzle.levels.first()
        val start = engine.startPuzzle(level, 0)
        val blank = engine.commit(start, Fold(Vec2(0f, 0.2f), Vec2(0.3f, 0.2f)))
        assertEquals(0, blank.puzzle!!.moves)
        assertEquals(Phase.Playing, blank.phase)
        val solved = engine.commit(blank, Fold(start.dots[0].pos, start.holes[0].pos))
        assertEquals(Phase.Finished, solved.phase)
        assertEquals(1, solved.puzzle!!.moves)
        assertEquals(3, solved.puzzle!!.stars)
    }

    @Test
    fun puzzleHasNoClock() {
        val start = engine.startPuzzle(Puzzle.levels[3], 3)
        assertEquals(start, engine.tick(start, 60_000))
        assertEquals(Phase.Playing, engine.pause(start).phase)
    }

    @Test
    fun starThresholds() {
        assertEquals(3, Puzzle.stars(2, 2))
        assertEquals(2, Puzzle.stars(3, 2))
        assertEquals(1, Puzzle.stars(5, 2))
    }
}
