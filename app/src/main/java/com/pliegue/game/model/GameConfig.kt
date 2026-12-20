package com.pliegue.game.model

/**
 * Todos los números ajustables del juego, en unidades de hoja (ancho = 1).
 * En un teléfono típico, 0,1 unidades son unos 36 dp.
 */
data class GameConfig(
    val durationMs: Long = 45_000,
    val dotRadius: Float = 0.04f,
    val stainRadius: Float = 0.075f,
    /** Distancia máxima al borde para poder agarrar la hoja (unos 32 dp). */
    val edgeGrab: Float = 0.09f,
    /** Por debajo de esta distancia entre agarre y dedo, el gesto se cancela. */
    val minDrag: Float = 0.06f,
    /** Margen interior donde pueden aparecer puntos y huecos. */
    val margin: Float = 0.09f,
    /** Un punto que cae a menos de esta fracción del radio es Perfecto. */
    val perfectRatio: Float = 0.35f,
    val idleRenewMs: Long = 8_000,
    val maxCreases: Int = 40,
    val stages: List<Stage> = listOf(
        Stage(startMs = 0, minDots = 1, maxDots = 1, holeRadius = 0.095f, stains = 0, drift = 0f),
        Stage(startMs = 10_000, minDots = 2, maxDots = 2, holeRadius = 0.088f, stains = 0, drift = 0f),
        Stage(startMs = 20_000, minDots = 2, maxDots = 3, holeRadius = 0.08f, stains = 1, drift = 0f),
        Stage(startMs = 32_000, minDots = 3, maxDots = 3, holeRadius = 0.075f, stains = 2, drift = 0.018f),
    ),
) {
    fun stageIndexAt(elapsedMs: Long): Int = stages.indexOfLast { elapsedMs >= it.startMs }.coerceAtLeast(0)
}

data class Stage(
    val startMs: Long,
    val minDots: Int,
    val maxDots: Int,
    val holeRadius: Float,
    val stains: Int,
    /** Velocidad de deriva de los huecos, en unidades de hoja por segundo. */
    val drift: Float,
)
