package com.pliegue.game.ui.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pliegue.game.data.Prefs
import com.pliegue.game.data.PrefsRepository
import com.pliegue.game.data.PuzzleRecord
import com.pliegue.game.data.RecordResult
import com.pliegue.game.engine.Daily
import com.pliegue.game.engine.DailyRule
import com.pliegue.game.engine.FoldResolution
import com.pliegue.game.engine.GameEngine
import com.pliegue.game.model.GameConfig
import com.pliegue.game.model.GameEvent
import com.pliegue.game.model.GameState
import com.pliegue.game.model.Phase
import com.pliegue.game.model.Vec2
import com.pliegue.game.puzzle.Puzzle
import com.pliegue.game.puzzle.PuzzleLevel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Une el motor con la interfaz: guarda el estado en un StateFlow, traduce gestos y fotogramas en
 * llamadas al motor y emite eventos de sonido y vibración. También guarda récords y ajustes.
 */
class GameViewModel(app: Application) : AndroidViewModel(app) {

    private val baseEngine = GameEngine()
    /** El Reto diario usa su propia configuración, según la regla del día. */
    private var engine = baseEngine
    private val repo = PrefsRepository(app)

    val config: GameConfig get() = engine.config

    /** null hasta que DataStore entrega los datos guardados. */
    val prefs: StateFlow<Prefs?> = repo.prefs.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** null hasta que la pantalla de juego mide la hoja y arranca la partida. */
    private val _state = MutableStateFlow<GameState?>(null)
    val state: StateFlow<GameState?> = _state.asStateFlow()

    private val _events = MutableSharedFlow<GameEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<GameEvent> = _events.asSharedFlow()

    private val _result = MutableStateFlow<RecordResult?>(null)
    val result: StateFlow<RecordResult?> = _result.asStateFlow()

    private val _puzzleRecord = MutableStateFlow<PuzzleRecord?>(null)
    val puzzleRecord: StateFlow<PuzzleRecord?> = _puzzleRecord.asStateFlow()

    /** Estados anteriores de la hoja de puzle, para Deshacer. */
    private val history = ArrayDeque<GameState>()
    private val _undoCount = MutableStateFlow(0)
    val undoCount: StateFlow<Int> = _undoCount.asStateFlow()

    private var nextIsDaily = false
    private var nextPuzzle: Int? = null
    private var previewMatches = 0

    fun newGame(daily: Boolean) {
        nextIsDaily = daily
        nextPuzzle = null
        clearSession()
    }

    fun newPuzzle(levelIndex: Int) {
        nextIsDaily = false
        nextPuzzle = levelIndex.coerceIn(0, Puzzle.levels.lastIndex)
        clearSession()
    }

    fun restart() {
        val puzzle = _state.value?.puzzle
        if (puzzle != null) newPuzzle(puzzle.levelIndex) else newGame(_state.value?.daily ?: nextIsDaily)
    }

    /** Pasa a la siguiente hoja del capítulo; devuelve false si no hay más. */
    fun nextPuzzle(): Boolean {
        val index = _state.value?.puzzle?.levelIndex ?: return false
        if (index >= Puzzle.levels.lastIndex) return false
        newPuzzle(index + 1)
        return true
    }

    fun leaveGame() = clearSession()

    private fun clearSession() {
        _state.value = null
        _result.value = null
        _puzzleRecord.value = null
        history.clear()
        _undoCount.value = 0
    }

    fun levelFor(state: GameState): PuzzleLevel? = state.puzzle?.let { Puzzle.levels.getOrNull(it.levelIndex) }

    /** Arranca la partida con la proporción de la hoja medida en pantalla (alto / ancho). */
    fun ensureStarted(aspect: Float) {
        if (_state.value != null) return
        val puzzle = nextPuzzle
        _state.value = when {
            puzzle != null -> {
                engine = baseEngine
                engine.startPuzzle(Puzzle.levels[puzzle], puzzle)
            }
            nextIsDaily -> {
                // Misma semilla, misma proporción y misma regla para todos los teléfonos ese día.
                engine = GameEngine(todayRule().apply(GameConfig()))
                engine.start(todayKey().toLong(), Daily.ASPECT, daily = true)
            }
            else -> {
                engine = baseEngine
                engine.start(System.nanoTime(), aspect, daily = false)
            }
        }
    }

    /** Vuelve la hoja de puzle al estado de antes del último doblez que encajó algo. */
    fun undo() {
        val current = _state.value ?: return
        if (current.puzzle == null || current.phase == Phase.Finished) return
        val previous = history.removeLastOrNull() ?: return
        _undoCount.value = history.size
        _state.value = previous.copy(
            drag = null,
            lastOutcome = null,
            // Los contadores siguen subiendo para que la interfaz no repita animaciones viejas.
            foldCount = current.foldCount,
            layoutId = current.layoutId + 1,
        )
    }

    fun onFrame(dtMs: Long) {
        val s = _state.value ?: return
        val next = engine.tick(s, dtMs)
        _state.value = next
        if (s.phase == Phase.Playing && next.phase == Phase.Finished) onFinished(next)
    }

    /** Devuelve true si el toque agarró la hoja. */
    fun onDragStart(p: Vec2): Boolean {
        val s = _state.value ?: return false
        val next = engine.beginDrag(s, p) ?: return false
        previewMatches = 0
        _state.value = next
        return true
    }

    fun onDrag(p: Vec2) {
        val s = _state.value ?: return
        val next = engine.updateDrag(s, p)
        _state.value = next
        val hits = engine.preview(next)?.matches?.size ?: 0
        if (hits > previewMatches) _events.tryEmit(GameEvent.PreviewHit)
        previewMatches = hits
    }

    fun onDragEnd() {
        val s = _state.value ?: return
        val next = engine.endDrag(s)
        _state.value = next
        if (next.foldCount > s.foldCount) {
            val outcome = next.lastOutcome ?: return
            if (s.puzzle != null && outcome.matches.isNotEmpty()) {
                history.addLast(s.copy(drag = null))
                _undoCount.value = history.size
            }
            _events.tryEmit(GameEvent.Folded)
            if (outcome.matches.isNotEmpty()) {
                _events.tryEmit(GameEvent.Matched(outcome.matches.size, outcome.perfects))
            }
            if (outcome.stained) _events.tryEmit(GameEvent.Stained)
            if (s.phase != Phase.Finished && next.phase == Phase.Finished) onFinished(next)
        }
    }

    fun onDragCancel() {
        _state.value = _state.value?.let(engine::cancelDrag)
    }

    fun preview(state: GameState): FoldResolution? = engine.preview(state)

    fun pause() {
        _state.value = _state.value?.let(engine::pause)
    }

    fun resume() {
        _state.value = _state.value?.let(engine::resume)
    }

    fun setSound(on: Boolean) = viewModelScope.launch { repo.setSound(on) }

    fun setHaptics(on: Boolean) = viewModelScope.launch { repo.setHaptics(on) }

    fun resetProgress() = viewModelScope.launch { repo.resetProgress() }

    private fun onFinished(final: GameState) {
        _events.tryEmit(GameEvent.Finished)
        val puzzle = final.puzzle
        viewModelScope.launch {
            if (puzzle != null) {
                _puzzleRecord.value = repo.recordPuzzle(puzzle.levelIndex, puzzle.stars)
            } else {
                _result.value = repo.recordGame(final.score, final.daily, todayKey())
            }
        }
    }

    companion object {
        fun todayKey(): String = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
        fun todayRule(): DailyRule = Daily.ruleFor(LocalDate.now().toEpochDay())
    }
}
