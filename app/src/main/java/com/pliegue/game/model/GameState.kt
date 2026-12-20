package com.pliegue.game.model

data class InkDot(val id: Int, val pos: Vec2)

data class Hole(
    val id: Int,
    val pos: Vec2,
    val radius: Float,
    /** Velocidad en unidades de hoja por segundo; cero si el hueco no deriva. */
    val drift: Vec2 = Vec2.Zero,
)

data class Stain(val id: Int, val pos: Vec2, val radius: Float)

/** Un doblez: el punto agarrado en el borde ([grab]) se lleva hasta [to]. El pliegue es la mediatriz de ambos. */
data class Fold(val grab: Vec2, val to: Vec2)

/** Marca visible que deja cada doblez sobre la hoja. */
data class Crease(val a: Vec2, val b: Vec2)

data class Match(val dot: InkDot, val hole: Hole, val landing: Vec2, val perfect: Boolean)

data class FoldOutcome(
    val fold: Fold,
    val matches: List<Match>,
    val stained: Boolean,
    val points: Int,
    /** Multiplicador de racha que se aplicó a este doblez. */
    val multiplier: Float,
) {
    val perfects: Int get() = matches.count { it.perfect }
}

enum class Phase {
    /** Hoja lista; el reloj arranca con el primer doblez. */
    Ready,
    Playing,
    Paused,
    Finished,
}

data class GameState(
    val phase: Phase,
    val aspect: Float,
    val seed: Long,
    val daily: Boolean,
    val elapsedMs: Long = 0,
    val durationMs: Long,
    val score: Int = 0,
    /** Dobleces seguidos que encajaron al menos un punto sin tocar una mancha. */
    val streak: Int = 0,
    val dots: List<InkDot> = emptyList(),
    val holes: List<Hole> = emptyList(),
    val stains: List<Stain> = emptyList(),
    val creases: List<Crease> = emptyList(),
    /** Gesto en curso, o null si no hay ninguno. */
    val drag: Fold? = null,
    val lastOutcome: FoldOutcome? = null,
    /** Cuenta los dobleces confirmados; la interfaz la usa para lanzar animaciones. */
    val foldCount: Int = 0,
    /** Cambia cada vez que aparece una disposición nueva de puntos y huecos. */
    val layoutId: Int = 0,
    val stageIndex: Int = 0,
    val idleMs: Long = 0,
    val bestFoldPoints: Int = 0,
    val matchedTotal: Int = 0,
    val perfectTotal: Int = 0,
    val pausedFrom: Phase? = null,
    val nextId: Int = 1,
    /** Solo en el modo Puzle: sin reloj, cuenta dobleces y estrellas. */
    val puzzle: PuzzleProgress? = null,
) {
    val remainingMs: Long get() = (durationMs - elapsedMs).coerceAtLeast(0)
    val timeFraction: Float get() = remainingMs.toFloat() / durationMs
}

data class PuzzleProgress(
    val levelIndex: Int,
    val par: Int,
    /** Dobleces que encajaron al menos un punto. Los que no encajan nada no cuentan. */
    val moves: Int = 0,
    /** 0 mientras la hoja no está resuelta. */
    val stars: Int = 0,
)

sealed interface GameEvent {
    data object Folded : GameEvent
    data class Matched(val count: Int, val perfects: Int) : GameEvent
    data object Stained : GameEvent
    data object PreviewHit : GameEvent
    data object Finished : GameEvent
}
