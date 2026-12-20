package com.pliegue.game.engine

import com.pliegue.game.model.GameConfig
import com.pliegue.game.model.Phase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DailyTest {

    @Test
    fun consecutiveDaysHaveDifferentRules() {
        for (day in 20_000L until 20_100L) {
            assertTrue(Daily.ruleFor(day).name != Daily.ruleFor(day + 1).name)
        }
    }

    @Test
    fun sameDayIsTheSameSheetOnAnyPhone() {
        val day = 20_442L
        val config = Daily.ruleFor(day).apply(GameConfig())
        val a = GameEngine(config).start(seed = 20261220, aspect = Daily.ASPECT, daily = true)
        val b = GameEngine(config).start(seed = 20261220, aspect = Daily.ASPECT, daily = true)
        assertEquals(a.dots, b.dots)
        assertEquals(a.holes, b.holes)
    }

    @Test
    fun everyRuleProducesSolvableSheets() {
        for (rule in Daily.rules) {
            val config = rule.apply(GameConfig())
            val generator = SheetGenerator(config)
            for (seed in 0L until 200L) {
                for (stage in config.stages) {
                    val layout = generator.generate(stage, Daily.ASPECT, Random(seed), firstId = 1)
                    val res = FoldResolver.resolve(layout.dots, layout.holes, layout.stains, layout.seedFold, config.perfectRatio)
                    assertEquals("${rule.name}, semilla $seed", layout.dots.size, res.matches.size)
                }
            }
        }
    }

    @Test
    fun timeRulesStretchTheStages() {
        val sprint = Daily.rules.first { it.name == "Sprint" }.apply(GameConfig())
        assertEquals(30_000L, sprint.durationMs)
        assertTrue(sprint.stages.last().startMs < 30_000L)
        var s = GameEngine(sprint).start(seed = 1, aspect = Daily.ASPECT, daily = true).copy(phase = Phase.Playing)
        repeat(30) { s = GameEngine(sprint).tick(s, 1_000) }
        assertEquals(Phase.Finished, s.phase)
    }
}
