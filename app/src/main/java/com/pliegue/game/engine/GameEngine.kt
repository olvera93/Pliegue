package com.pliegue.game.engine

import com.pliegue.game.model.Fold
import com.pliegue.game.model.FoldOutcome
import com.pliegue.game.model.GameConfig
import com.pliegue.game.model.GameState
import com.pliegue.game.model.Hole
import com.pliegue.game.model.InkDot
import com.pliegue.game.model.Phase
import com.pliegue.game.model.PuzzleProgress
import com.pliegue.game.model.Stain
import com.pliegue.game.model.Vec2
import com.pliegue.game.puzzle.Puzzle
import com.pliegue.game.puzzle.PuzzleLevel
import kotlin.math.max
import kotlin.random.Random

/**
 * Reglas del juego en Kotlin puro, sin dependencias de Android. Cada función recibe un estado y
 * devuelve uno nuevo. El único estado interno es el generador de números al azar, que se reinicia
 * con la semilla en [start] para que una partida sea reproducible.
 */
class GameEngine(val config: GameConfig = GameConfig()) {

    private var random = Random(0)
    private val generator = SheetGenerator(config)

    fun start(seed: Long, aspect: Float, daily: Boolean = false): GameState {
        random = Random(seed)
        val base = GameState(
            phase = Phase.Ready,
            aspect = aspect,
            seed = seed,
            daily = daily,
            durationMs = config.durationMs,
        )
        return withNewLayout(base)
    }

    /** Una hoja del modo Puzle: sin reloj, con las posiciones fijas del nivel. */
    fun startPuzzle(level: PuzzleLevel, index: Int): GameState {
        var id = 1
        val dots = level.dots.map { InkDot(id++, it) }
        val holes = level.holes.map { Hole(id++, it, Puzzle.HOLE_RADIUS) }
        val stains = level.stains.map { Stain(id++, it, config.stainRadius) }
        return GameState(
            phase = Phase.Playing,
            aspect = Puzzle.ASPECT,
            seed = 0,
            daily = false,
            durationMs = config.durationMs,
            dots = dots,
            holes = holes,
            stains = stains,
            layoutId = 1,
            nextId = id,
            puzzle = PuzzleProgress(levelIndex = index, par = level.par),
        )
    }

    /** Avanza el tiempo. Solo corre en [Phase.Playing]: en Ready el reloj espera al primer doblez. */
    fun tick(state: GameState, dtMs: Long): GameState {
        if (state.puzzle != null) return state
        if (state.phase != Phase.Playing || dtMs <= 0) return state
        val elapsed = state.elapsedMs + dtMs
        if (elapsed >= state.durationMs) {
            return state.copy(elapsedMs = state.durationMs, phase = Phase.Finished, drag = null)
        }
        var next = state.copy(
            elapsedMs = elapsed,
            stageIndex = config.stageIndexAt(elapsed),
            idleMs = state.idleMs + dtMs,
            holes = drift(state.holes, state.aspect, dtMs),
        )
        if (next.idleMs >= config.idleRenewMs && next.drag == null) next = withNewLayout(next)
        return next
    }

    /** Empieza un gesto si el toque está cerca del borde de la hoja; si no, devuelve null. */
    fun beginDrag(state: GameState, p: Vec2): GameState? {
        if (state.phase != Phase.Ready && state.phase != Phase.Playing) return null
        val onSheet = FoldMath.clampToSheet(p, state.aspect)
        if (p.distanceTo(onSheet) > config.edgeGrab) return null
        if (FoldMath.distanceToEdge(onSheet, state.aspect) > config.edgeGrab) return null
        return state.copy(drag = Fold(onSheet, onSheet))
    }

    fun updateDrag(state: GameState, p: Vec2): GameState {
        val drag = state.drag ?: return state
        return state.copy(drag = drag.copy(to = p))
    }

    fun cancelDrag(state: GameState): GameState = state.copy(drag = null)

    /** Termina el gesto: si el dedo se alejó lo suficiente del agarre, se confirma el doblez. */
    fun endDrag(state: GameState): GameState {
        val fold = state.drag ?: return state
        val cleared = state.copy(drag = null)
        if (FoldMath.length(fold) < config.minDrag) return cleared
        return commit(cleared, fold)
    }

    /** Lo que pasaría si se soltara ahora: para iluminar huecos durante el arrastre. */
    fun preview(state: GameState): FoldResolution? {
        val fold = state.drag ?: return null
        if (FoldMath.length(fold) < config.minDrag) return null
        return FoldResolver.resolve(state.dots, state.holes, state.stains, fold, config.perfectRatio)
    }

    fun commit(state: GameState, fold: Fold): GameState {
        if (state.phase != Phase.Ready && state.phase != Phase.Playing) return state
        state.puzzle?.let { return commitPuzzle(state, fold, it) }
        val res = FoldResolver.resolve(state.dots, state.holes, state.stains, fold, config.perfectRatio)
        val matched = res.matches.size
        val perfects = res.matches.count { it.perfect }
        val points = Scoring.foldPoints(matched, perfects, state.streak)
        val newStreak = if (matched == 0 || res.stained) 0 else state.streak + 1
        val usedDots = res.matches.map { it.dot.id }.toSet()
        val usedHoles = res.matches.map { it.hole.id }.toSet()
        val crease = FoldMath.creaseSegment(fold, state.aspect)

        var next = state.copy(
            phase = Phase.Playing,
            score = state.score + points,
            streak = newStreak,
            dots = state.dots.filter { it.id !in usedDots },
            holes = state.holes.filter { it.id !in usedHoles },
            creases = (state.creases + listOfNotNull(crease)).takeLast(config.maxCreases),
            lastOutcome = FoldOutcome(fold, res.matches, res.stained, points, Scoring.streakMultiplier(state.streak)),
            foldCount = state.foldCount + 1,
            idleMs = if (matched > 0) 0 else state.idleMs,
            bestFoldPoints = max(state.bestFoldPoints, points),
            matchedTotal = state.matchedTotal + matched,
            perfectTotal = state.perfectTotal + perfects,
        )
        if (next.dots.isEmpty()) next = withNewLayout(next)
        return next
    }

    fun pause(state: GameState): GameState =
        if (state.puzzle != null) {
            // Sin reloj no hay nada que pausar.
            state.copy(drag = null)
        } else if (state.phase == Phase.Ready || state.phase == Phase.Playing) {
            state.copy(phase = Phase.Paused, pausedFrom = state.phase, drag = null)
        } else {
            state
        }

    fun resume(state: GameState): GameState =
        if (state.phase == Phase.Paused) {
            state.copy(phase = state.pausedFrom ?: Phase.Ready, pausedFrom = null)
        } else {
            state
        }

    /**
     * Reglas del Puzle: un doblez que lleva un punto a una mancha se rechaza entero y no cuenta.
     * Un doblez que no encaja nada tampoco cuenta. La hoja se resuelve al quedarse sin puntos.
     */
    private fun commitPuzzle(state: GameState, fold: Fold, puzzle: PuzzleProgress): GameState {
        val res = FoldResolver.resolve(state.dots, state.holes, state.stains, fold, config.perfectRatio)
        if (res.stained) {
            return state.copy(
                lastOutcome = FoldOutcome(fold, emptyList(), stained = true, points = 0, multiplier = 1f),
                foldCount = state.foldCount + 1,
            )
        }
        val matched = res.matches.size
        val usedDots = res.matches.map { it.dot.id }.toSet()
        val usedHoles = res.matches.map { it.hole.id }.toSet()
        val dots = state.dots.filter { it.id !in usedDots }
        val moves = puzzle.moves + if (matched > 0) 1 else 0
        val solved = dots.isEmpty()
        return state.copy(
            phase = if (solved) Phase.Finished else Phase.Playing,
            dots = dots,
            holes = state.holes.filter { it.id !in usedHoles },
            creases = (state.creases + listOfNotNull(FoldMath.creaseSegment(fold, state.aspect))).takeLast(config.maxCreases),
            lastOutcome = FoldOutcome(fold, res.matches, stained = false, points = 0, multiplier = 1f),
            foldCount = state.foldCount + 1,
            matchedTotal = state.matchedTotal + matched,
            perfectTotal = state.perfectTotal + res.matches.count { it.perfect },
            puzzle = puzzle.copy(moves = moves, stars = if (solved) Puzzle.stars(moves, puzzle.par) else 0),
        )
    }

    private fun withNewLayout(state: GameState): GameState {
        val stage = config.stages[state.stageIndex]
        val layout = generator.generate(stage, state.aspect, random, state.nextId)
        return state.copy(
            dots = layout.dots,
            holes = layout.holes,
            stains = layout.stains,
            nextId = layout.nextId,
            layoutId = state.layoutId + 1,
            idleMs = 0,
        )
    }

    /** Mueve los huecos que derivan y los hace rebotar dentro del margen. */
    private fun drift(holes: List<Hole>, aspect: Float, dtMs: Long): List<Hole> {
        if (holes.none { it.drift != Vec2.Zero }) return holes
        val dt = dtMs / 1000f
        val m = config.margin
        return holes.map { h ->
            if (h.drift == Vec2.Zero) return@map h
            var vx = h.drift.x
            var vy = h.drift.y
            var x = h.pos.x + vx * dt
            var y = h.pos.y + vy * dt
            if (x < m || x > 1f - m) {
                vx = -vx
                x = x.coerceIn(m, 1f - m)
            }
            if (y < m || y > aspect - m) {
                vy = -vy
                y = y.coerceIn(m, aspect - m)
            }
            h.copy(pos = Vec2(x, y), drift = Vec2(vx, vy))
        }
    }
}
