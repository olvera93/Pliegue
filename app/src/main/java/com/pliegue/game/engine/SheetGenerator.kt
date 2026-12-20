package com.pliegue.game.engine

import com.pliegue.game.model.Fold
import com.pliegue.game.model.GameConfig
import com.pliegue.game.model.Hole
import com.pliegue.game.model.InkDot
import com.pliegue.game.model.Stage
import com.pliegue.game.model.Stain
import com.pliegue.game.model.Vec2
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class Layout(
    val dots: List<InkDot>,
    val holes: List<Hole>,
    val stains: List<Stain>,
    /** Doblez con el que se generó: mete todos los puntos a la vez. Sirve para las pruebas. */
    val seedFold: Fold,
    val nextId: Int,
)

/**
 * Crea disposiciones con un «doblez semilla»: elige un doblez válido al azar, coloca puntos en su solapa
 * y pone cada hueco donde cae el reflejo de un punto. Así siempre existe un doblez que los mete todos.
 */
class SheetGenerator(private val config: GameConfig) {

    fun generate(stage: Stage, aspect: Float, random: Random, firstId: Int): Layout {
        val count = random.nextInt(stage.minDots, stage.maxDots + 1)
        // Si una disposición no sale, se intenta con menos puntos antes de rendirse.
        for (n in count downTo 1) {
            repeat(ATTEMPTS) {
                tryGenerate(n, stage, aspect, random, firstId)?.let { return it }
            }
        }
        return fallback(stage, aspect, firstId)
    }

    private fun tryGenerate(count: Int, stage: Stage, aspect: Float, random: Random, firstId: Int): Layout? {
        val fold = randomFold(aspect, random) ?: return null
        val m = config.margin
        val spacing = stage.holeRadius * 2.4f

        val dotPositions = ArrayList<Vec2>()
        val holePositions = ArrayList<Vec2>()
        var tries = 0
        while (dotPositions.size < count && tries < 60) {
            tries++
            val p = Vec2(random.between(m, 1f - m), random.between(m, aspect - m))
            if (!FoldMath.isOnFlap(p, fold)) continue
            val h = FoldMath.reflect(p, fold)
            if (!FoldMath.isInsideSheet(h, aspect, m)) continue
            // Lejos del pliegue, para que el reflejo no caiga encima de su propio punto.
            if (p.distanceTo(h) < spacing) continue
            val all = dotPositions + holePositions
            if (all.any { it.distanceTo(p) < spacing || it.distanceTo(h) < spacing }) continue
            dotPositions += p
            holePositions += h
        }
        if (dotPositions.size < count) return null

        var id = firstId
        val dots = dotPositions.map { InkDot(id++, it) }
        val holes = holePositions.map { pos ->
            val drift = if (stage.drift > 0f) {
                val a = random.nextFloat() * 2f * PI.toFloat()
                Vec2(cos(a), sin(a)) * stage.drift
            } else {
                Vec2.Zero
            }
            Hole(id++, pos, stage.holeRadius, drift)
        }

        val stains = ArrayList<Stain>()
        var stainTries = 0
        while (stains.size < stage.stains && stainTries < 80) {
            stainTries++
            val r = config.stainRadius
            val p = Vec2(random.between(m, 1f - m), random.between(m, aspect - m))
            val clearOfHoles = holes.all { it.pos.distanceTo(p) > it.radius + r + 0.04f }
            val clearOfDots = dots.all { it.pos.distanceTo(p) > r + 0.08f }
            val clearOfStains = stains.all { it.pos.distanceTo(p) > 2f * r + 0.04f }
            if (clearOfHoles && clearOfDots && clearOfStains) stains += Stain(id++, p, r)
        }
        return Layout(dots, holes, stains, fold, id)
    }

    /** Un doblez desde un punto de un borde hasta un punto interior, con longitud suficiente. */
    private fun randomFold(aspect: Float, random: Random): Fold? {
        val grab = when (random.nextInt(4)) {
            0 -> Vec2(0f, random.between(0.1f, aspect - 0.1f))
            1 -> Vec2(1f, random.between(0.1f, aspect - 0.1f))
            2 -> Vec2(random.between(0.1f, 0.9f), 0f)
            else -> Vec2(random.between(0.1f, 0.9f), aspect)
        }
        val to = Vec2(random.between(0.15f, 0.85f), random.between(0.15f, aspect - 0.15f))
        val len = grab.distanceTo(to)
        if (len < 0.35f || len > 1.1f) return null
        return Fold(grab, to)
    }

    /** Disposición fija de emergencia: un punto y su reflejo respecto al centro. Casi nunca se usa. */
    private fun fallback(stage: Stage, aspect: Float, firstId: Int): Layout {
        val fold = Fold(Vec2(0f, aspect / 2f), Vec2(0.9f, aspect / 2f))
        val dot = InkDot(firstId, Vec2(0.25f, aspect / 2f))
        val hole = Hole(firstId + 1, FoldMath.reflect(dot.pos, fold), stage.holeRadius)
        return Layout(listOf(dot), listOf(hole), emptyList(), fold, firstId + 2)
    }

    private companion object {
        const val ATTEMPTS = 80
    }
}

/** Número al azar en [from, until). La biblioteca estándar no trae esta variante para Float. */
internal fun Random.between(from: Float, until: Float): Float = from + nextFloat() * (until - from)
