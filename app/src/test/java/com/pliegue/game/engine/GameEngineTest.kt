package com.pliegue.game.engine

import com.pliegue.game.model.Fold
import com.pliegue.game.model.GameState
import com.pliegue.game.model.Hole
import com.pliegue.game.model.InkDot
import com.pliegue.game.model.Phase
import com.pliegue.game.model.Stain
import com.pliegue.game.model.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {
    private val engine = GameEngine()
    private val aspect = 1.6f
    private val vertical = Fold(Vec2(0f, 0.8f), Vec2(0.8f, 0.8f)) // pliegue en x = 0,4

    private fun customState(
        dots: List<InkDot>,
        holes: List<Hole>,
        stains: List<Stain> = emptyList(),
        streak: Int = 0,
    ) = engine.start(seed = 1, aspect = aspect).copy(
        dots = dots + InkDot(99, Vec2(0.8f, 1.4f)), // punto extra que no se mueve, para que no se regenere la hoja
        holes = holes + Hole(98, Vec2(0.8f, 0.2f), 0.09f),
        stains = stains,
        streak = streak,
    )

    @Test
    fun readyDoesNotRunTheClock() {
        val s = engine.start(seed = 3, aspect = aspect)
        assertEquals(Phase.Ready, s.phase)
        assertEquals(0L, engine.tick(s, 5_000).elapsedMs)
    }

    @Test
    fun firstFoldStartsTheClockAndScores() {
        val s = customState(
            dots = listOf(InkDot(1, Vec2(0.2f, 0.5f)), InkDot(2, Vec2(0.1f, 1.0f))),
            holes = listOf(Hole(3, Vec2(0.6f, 0.5f), 0.09f), Hole(4, Vec2(0.7f, 1.0f), 0.09f)),
        )
        val after = engine.commit(s, vertical)
        assertEquals(Phase.Playing, after.phase)
        assertEquals(400 + 2 * Scoring.PERFECT_BONUS, after.score)
        assertEquals(1, after.streak)
        assertEquals(listOf(99), after.dots.map { it.id })
        assertNotNull(after.creases.lastOrNull())
        assertEquals(2, after.lastOutcome!!.matches.size)
    }

    @Test
    fun blankFoldBreaksTheStreak() {
        val s = customState(
            dots = listOf(InkDot(1, Vec2(0.2f, 0.5f))),
            holes = listOf(Hole(3, Vec2(0.3f, 1.3f), 0.09f)),
            streak = 3,
        )
        val after = engine.commit(s, vertical)
        assertEquals(0, after.score)
        assertEquals(0, after.streak)
    }

    @Test
    fun stainBreaksTheStreakButMatchesStillCount() {
        val s = customState(
            dots = listOf(InkDot(1, Vec2(0.2f, 0.5f)), InkDot(2, Vec2(0.1f, 1.2f))),
            holes = listOf(Hole(3, Vec2(0.6f, 0.5f), 0.09f), Hole(4, Vec2(0.9f, 0.2f), 0.09f)),
            stains = listOf(Stain(5, Vec2(0.7f, 1.2f), 0.075f)),
            streak = 1,
        )
        val after = engine.commit(s, vertical)
        assertEquals(Scoring.foldPoints(1, 1, 1), after.score)
        assertEquals(0, after.streak)
        assertTrue(after.lastOutcome!!.stained)
    }

    @Test
    fun matchEndsAfterFortyFiveSeconds() {
        var s = engine.start(seed = 5, aspect = aspect).copy(phase = Phase.Playing)
        repeat(44) { s = engine.tick(s, 1_000) }
        assertEquals(Phase.Playing, s.phase)
        s = engine.tick(s, 1_000)
        assertEquals(Phase.Finished, s.phase)
        assertEquals(0L, s.remainingMs)
    }

    @Test
    fun grabOnlyNearTheEdge() {
        val s = engine.start(seed = 7, aspect = aspect)
        assertNull(engine.beginDrag(s, Vec2(0.5f, 0.8f)))
        assertNotNull(engine.beginDrag(s, Vec2(0.03f, 0.8f)))
        assertNotNull(engine.beginDrag(s, Vec2(-0.03f, 0.8f)))
    }

    @Test
    fun shortDragIsCancelled() {
        val s = engine.start(seed = 7, aspect = aspect)
        val dragging = engine.updateDrag(engine.beginDrag(s, Vec2(0f, 0.8f))!!, Vec2(0.02f, 0.8f))
        val after = engine.endDrag(dragging)
        assertNull(after.drag)
        assertEquals(0, after.foldCount)
        assertEquals(Phase.Ready, after.phase)
    }

    @Test
    fun pauseAndResumeKeepThePhase() {
        val playing = engine.start(seed = 9, aspect = aspect).copy(phase = Phase.Playing)
        val paused = engine.pause(playing)
        assertEquals(Phase.Paused, paused.phase)
        assertEquals(paused, engine.tick(paused, 1_000))
        assertEquals(Phase.Playing, engine.resume(paused).phase)
    }
}
