package com.pliegue.game.engine

import com.pliegue.game.model.GameConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SheetGeneratorTest {
    private val config = GameConfig()
    private val generator = SheetGenerator(config)

    @Test
    fun everyLayoutIsSolvedByItsSeedFold() {
        for (seed in 0L until 1_000L) {
            val random = Random(seed)
            for (stage in config.stages) {
                val aspect = 1.3f + random.nextFloat() * 0.6f
                val layout = generator.generate(stage, aspect, random, firstId = 1)
                assertTrue(layout.dots.isNotEmpty())
                assertEquals(layout.dots.size, layout.holes.size)
                for (p in layout.dots.map { it.pos } + layout.holes.map { it.pos }) {
                    assertTrue("fuera de la hoja: $p (semilla $seed)", FoldMath.isInsideSheet(p, aspect, config.margin - 1e-4f))
                }
                val res = FoldResolver.resolve(layout.dots, layout.holes, layout.stains, layout.seedFold, config.perfectRatio)
                assertEquals("semilla $seed", layout.dots.size, res.matches.size)
                assertTrue(res.matches.all { it.perfect })
                assertFalse(res.stained)
            }
        }
    }

    @Test
    fun idsAreUnique() {
        val layout = generator.generate(config.stages.last(), 1.6f, Random(42), firstId = 10)
        val ids = layout.dots.map { it.id } + layout.holes.map { it.id } + layout.stains.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.all { it >= 10 && it < layout.nextId })
    }
}
