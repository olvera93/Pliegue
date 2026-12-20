package com.pliegue.game.engine

import com.pliegue.game.model.Crease
import com.pliegue.game.model.Fold
import com.pliegue.game.model.Vec2
import com.pliegue.game.model.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

/**
 * Geometría del doblez. El pliegue es la mediatriz entre el punto agarrado A y el dedo B.
 * Con M el punto medio y n el vector unitario de A hacia B, un punto P está en la solapa
 * si (P − M) · n < 0, y su reflejo es P' = P − 2 ((P − M) · n) n.
 */
object FoldMath {

    fun mid(f: Fold): Vec2 = (f.grab + f.to) * 0.5f

    fun normal(f: Fold): Vec2 {
        val d = f.to - f.grab
        val len = d.length()
        return if (len < 1e-6f) Vec2(1f, 0f) else d * (1f / len)
    }

    fun length(f: Fold): Float = f.grab.distanceTo(f.to)

    /** Distancia con signo al pliegue: negativa en el lado de la solapa. */
    fun side(p: Vec2, f: Fold): Float = (p - mid(f)) dot normal(f)

    fun isOnFlap(p: Vec2, f: Fold): Boolean = side(p, f) < 0f

    fun reflect(p: Vec2, f: Fold): Vec2 = p - normal(f) * (2f * side(p, f))

    /**
     * Posición durante la animación: t = 0 en su sitio, t = 1 reflejado. Entre medias la solapa
     * se aplasta contra el pliegue y se da la vuelta, un 3D falso muy barato.
     */
    fun foldedPosition(p: Vec2, f: Fold, t: Float): Vec2 {
        val k = 1f - cos(PI.toFloat() * t)
        return p - normal(f) * (k * side(p, f))
    }

    fun sheet(aspect: Float): List<Vec2> =
        listOf(Vec2(0f, 0f), Vec2(1f, 0f), Vec2(1f, aspect), Vec2(0f, aspect))

    fun isInsideSheet(p: Vec2, aspect: Float, margin: Float = 0f): Boolean =
        p.x >= margin && p.x <= 1f - margin && p.y >= margin && p.y <= aspect - margin

    fun distanceToEdge(p: Vec2, aspect: Float): Float =
        min(min(p.x, 1f - p.x), min(p.y, aspect - p.y))

    fun clampToSheet(p: Vec2, aspect: Float): Vec2 =
        Vec2(p.x.coerceIn(0f, 1f), p.y.coerceIn(0f, aspect))

    /** Recorta un polígono convexo por el pliegue. keepFlap = true conserva el lado de la solapa. */
    fun clipPolygon(poly: List<Vec2>, f: Fold, keepFlap: Boolean): List<Vec2> {
        val out = ArrayList<Vec2>(poly.size + 2)
        val sign = if (keepFlap) -1f else 1f
        for (i in poly.indices) {
            val cur = poly[i]
            val nxt = poly[(i + 1) % poly.size]
            val sc = side(cur, f) * sign
            val sn = side(nxt, f) * sign
            val curIn = sc >= 0f
            val nxtIn = sn >= 0f
            if (curIn) out.add(cur)
            if (curIn != nxtIn) out.add(lerp(cur, nxt, sc / (sc - sn)))
        }
        return out
    }

    /** Segmento del pliegue dentro de la hoja, o null si no la cruza. */
    fun creaseSegment(f: Fold, aspect: Float): Crease? {
        val m = mid(f)
        val n = normal(f)
        val dir = Vec2(-n.y, n.x)
        val corners = sheet(aspect)
        var tMin = Float.POSITIVE_INFINITY
        var tMax = Float.NEGATIVE_INFINITY
        for (i in corners.indices) {
            val p = corners[i]
            val e = corners[(i + 1) % corners.size] - p
            val den = dir.x * e.y - dir.y * e.x
            if (abs(den) < 1e-9f) continue
            val w = p - m
            val s = (w.x * e.y - w.y * e.x) / den
            val u = (w.x * dir.y - w.y * dir.x) / den
            if (u >= -1e-5f && u <= 1f + 1e-5f) {
                tMin = min(tMin, s)
                tMax = max(tMax, s)
            }
        }
        if (tMin == Float.POSITIVE_INFINITY || tMax - tMin < 1e-4f) return null
        return Crease(m + dir * tMin, m + dir * tMax)
    }

    /** Parte de un segmento en un lado del pliegue, o null si no queda nada. */
    fun clipSegment(c: Crease, f: Fold, keepFlap: Boolean): Crease? {
        val sign = if (keepFlap) -1f else 1f
        val sa = side(c.a, f) * sign
        val sb = side(c.b, f) * sign
        if (sa < 0f && sb < 0f) return null
        if (sa >= 0f && sb >= 0f) return c
        val m = lerp(c.a, c.b, sa / (sa - sb))
        return if (sa >= 0f) Crease(c.a, m) else Crease(m, c.b)
    }
}
