package com.pliegue.game.model

import kotlin.math.sqrt

/** Punto o vector en unidades de hoja: el ancho de la hoja vale 1 y el alto, su relación de aspecto. */
data class Vec2(val x: Float, val y: Float) {
    operator fun plus(o: Vec2) = Vec2(x + o.x, y + o.y)
    operator fun minus(o: Vec2) = Vec2(x - o.x, y - o.y)
    operator fun times(s: Float) = Vec2(x * s, y * s)
    infix fun dot(o: Vec2) = x * o.x + y * o.y
    fun length() = sqrt(x * x + y * y)
    fun distanceTo(o: Vec2) = (this - o).length()

    companion object {
        val Zero = Vec2(0f, 0f)
    }
}

fun lerp(a: Vec2, b: Vec2, t: Float) = Vec2(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
