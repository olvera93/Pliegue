package com.pliegue.game.engine

import com.pliegue.game.model.Fold
import com.pliegue.game.model.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class FoldMathTest {
    private val eps = 1e-4f
    private val aspect = 1.6f
    // Agarra el borde izquierdo y lo lleva a x = 0,8: el pliegue es la vertical x = 0,4.
    private val vertical = Fold(Vec2(0f, 0.8f), Vec2(0.8f, 0.8f))

    @Test
    fun reflectAcrossVerticalCrease() {
        val r = FoldMath.reflect(Vec2(0.2f, 0.3f), vertical)
        assertEquals(0.6f, r.x, eps)
        assertEquals(0.3f, r.y, eps)
    }

    @Test
    fun flapIsTheGrabbedSide() {
        assertTrue(FoldMath.isOnFlap(Vec2(0.1f, 1.2f), vertical))
        assertFalse(FoldMath.isOnFlap(Vec2(0.7f, 1.2f), vertical))
    }

    @Test
    fun grabLandsOnFinger() {
        val f = Fold(Vec2(1f, 1.4f), Vec2(0.55f, 0.9f))
        val r = FoldMath.reflect(f.grab, f)
        assertEquals(f.to.x, r.x, eps)
        assertEquals(f.to.y, r.y, eps)
    }

    @Test
    fun foldedPositionGoesFromOriginalToReflection() {
        val p = Vec2(0.15f, 0.5f)
        val start = FoldMath.foldedPosition(p, vertical, 0f)
        val end = FoldMath.foldedPosition(p, vertical, 1f)
        val reflected = FoldMath.reflect(p, vertical)
        assertEquals(p.x, start.x, eps)
        assertEquals(reflected.x, end.x, eps)
        assertEquals(reflected.y, end.y, eps)
    }

    @Test
    fun clippedPartsAddUpToTheSheet() {
        val f = Fold(Vec2(0.3f, 0f), Vec2(0.6f, 0.9f))
        val sheet = FoldMath.sheet(aspect)
        val flap = FoldMath.clipPolygon(sheet, f, keepFlap = true)
        val fixed = FoldMath.clipPolygon(sheet, f, keepFlap = false)
        assertEquals(area(sheet), area(flap) + area(fixed), 1e-3f)
        assertTrue(area(flap) > 0f)
    }

    @Test
    fun creaseCrossesTheWholeSheet() {
        val c = FoldMath.creaseSegment(vertical, aspect)
        assertNotNull(c)
        assertEquals(0.4f, c!!.a.x, eps)
        assertEquals(0.4f, c.b.x, eps)
        assertEquals(aspect, abs(c.a.y - c.b.y), eps)
    }

    @Test
    fun clipSegmentKeepsOnlyOneSide() {
        val c = FoldMath.creaseSegment(Fold(Vec2(0.5f, 0f), Vec2(0.5f, 0.6f)), aspect)!!
        // Pliegue horizontal en y = 0,3; el vertical x = 0,4 lo corta.
        val fixedPart = FoldMath.clipSegment(FoldMath.creaseSegment(vertical, aspect)!!, Fold(Vec2(0.5f, 0f), Vec2(0.5f, 0.6f)), keepFlap = false)
        assertNotNull(fixedPart)
        assertTrue(fixedPart!!.a.y >= 0.3f - eps && fixedPart.b.y >= 0.3f - eps)
        assertEquals(0.3f, c.a.y, eps)
    }

    private fun area(poly: List<Vec2>): Float {
        var s = 0f
        for (i in poly.indices) {
            val a = poly[i]
            val b = poly[(i + 1) % poly.size]
            s += a.x * b.y - b.x * a.y
        }
        return abs(s) / 2f
    }
}
