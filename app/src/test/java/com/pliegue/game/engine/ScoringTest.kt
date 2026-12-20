package com.pliegue.game.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScoringTest {
    @Test
    fun pointsGrowWithTheSquareOfDotsInOneFold() {
        assertEquals(100, Scoring.foldPoints(matched = 1, perfects = 0, streak = 0))
        assertEquals(400, Scoring.foldPoints(matched = 2, perfects = 0, streak = 0))
        assertEquals(900, Scoring.foldPoints(matched = 3, perfects = 0, streak = 0))
    }

    @Test
    fun streakMultipliesAndPerfectsAddOnTop() {
        assertEquals(480, Scoring.foldPoints(matched = 2, perfects = 0, streak = 1))
        // Ejemplo del documento de diseño: triple con racha ×1,5 y dos Perfectos.
        assertEquals(1450, Scoring.foldPoints(matched = 3, perfects = 2, streak = 2))
        assertEquals(2f, Scoring.streakMultiplier(7))
    }

    @Test
    fun blankFoldScoresNothing() {
        assertEquals(0, Scoring.foldPoints(matched = 0, perfects = 0, streak = 3))
    }

    @Test
    fun medals() {
        assertNull(Medal.forScore(1_499))
        assertEquals(Medal.Bronze, Medal.forScore(1_500))
        assertEquals(Medal.Silver, Medal.forScore(3_100))
        assertEquals(Medal.Gold, Medal.forScore(9_000))
    }
}
