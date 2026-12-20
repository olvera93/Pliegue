package com.pliegue.game.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pliegue.game.data.Prefs
import com.pliegue.game.data.RecordResult
import com.pliegue.game.engine.Medal
import com.pliegue.game.engine.Scoring
import com.pliegue.game.feedback.Haptics
import com.pliegue.game.feedback.SoundPlayer
import com.pliegue.game.model.GameEvent
import com.pliegue.game.model.GameState
import com.pliegue.game.model.Phase
import com.pliegue.game.model.Vec2
import com.pliegue.game.model.lerp
import com.pliegue.game.ui.common.PillButton
import com.pliegue.game.ui.common.QuietButton
import com.pliegue.game.ui.common.StarRow
import com.pliegue.game.ui.common.Txt
import com.pliegue.game.ui.common.formatMultiplier
import com.pliegue.game.ui.common.formatScore
import com.pliegue.game.ui.theme.Fonts
import com.pliegue.game.ui.theme.LocalPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun GameScreen(vm: GameViewModel, onExit: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val result by vm.result.collectAsStateWithLifecycle()
    val puzzleRecord by vm.puzzleRecord.collectAsStateWithLifecycle()
    val undoCount by vm.undoCount.collectAsStateWithLifecycle()
    val p = LocalPalette.current
    val phase = state?.phase
    val tutorialDone = prefs?.tutorialDone ?: true
    val level = state?.let(vm::levelFor)
    val isPuzzle = state?.puzzle != null

    // Si la app pasa a segundo plano, la partida se pausa sola.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { vm.pause() }
    BackHandler {
        when {
            isPuzzle -> onExit()
            phase == Phase.Ready || phase == Phase.Playing -> vm.pause()
            else -> onExit()
        }
    }
    // El Puzle no tiene reloj: no hace falta avanzar el motor en cada fotograma.
    FrameLoop(running = phase == Phase.Playing && !isPuzzle, onFrame = vm::onFrame)
    FeedbackEffects(vm, prefs)

    Box(Modifier.fillMaxSize().background(p.background)) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp)
        ) {
            if (level != null && state?.puzzle != null) {
                PuzzleHud(level.number, level.title, state!!.puzzle!!.moves, level.par)
            } else {
                Hud(state, onPause = vm::pause)
                Spacer(Modifier.height(10.dp))
                TimeLine(state?.timeFraction ?: 1f)
            }
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 16.dp)
            ) {
                val areaAspect = if (constraints.maxWidth > 0) {
                    constraints.maxHeight.toFloat() / constraints.maxWidth
                } else {
                    1.6f
                }
                val needsStart = state == null
                LaunchedEffect(needsStart) {
                    if (needsStart) vm.ensureStarted(areaAspect.coerceIn(1.0f, 2.2f))
                }
                state?.let { SheetView(it, vm, tutorialDone, Modifier.fillMaxSize()) }
            }
            if (level != null && state != null) {
                PuzzleControls(
                    hint = if (state?.lastOutcome?.stained == true) "Una mancha bloquea ese doblez" else level.hint,
                    canUndo = undoCount > 0 && phase == Phase.Playing,
                    onUndo = vm::undo,
                    onRestart = vm::restart,
                )
            } else {
                HintLine(state, tutorialDone)
            }
        }

        if (phase == Phase.Paused) {
            PauseOverlay(onResume = vm::resume, onRestart = vm::restart, onExit = onExit)
        }
        AnimatedVisibility(
            visible = phase == Phase.Finished,
            enter = fadeIn(tween(400, delayMillis = 250)),
            exit = fadeOut(tween(150)),
        ) {
            val finished = state
            val puzzle = finished?.puzzle
            if (finished != null && puzzle != null && level != null) {
                PuzzleResultOverlay(
                    number = level.number,
                    title = level.title,
                    moves = puzzle.moves,
                    par = level.par,
                    stars = puzzle.stars,
                    improved = puzzleRecord?.improved == true,
                    hasNext = puzzle.levelIndex < com.pliegue.game.puzzle.Puzzle.levels.lastIndex,
                    onNext = { if (!vm.nextPuzzle()) onExit() },
                    onRetry = vm::restart,
                    onLevels = onExit,
                )
            } else if (finished != null) {
                ResultOverlay(finished, result, onAgain = vm::restart, onHome = onExit)
            }
        }
    }
}

/** Llama a [onFrame] una vez por fotograma con los milisegundos transcurridos, sin perder fracciones. */
@Composable
private fun FrameLoop(running: Boolean, onFrame: (Long) -> Unit) {
    val current by rememberUpdatedState(onFrame)
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var last = withFrameNanos { it }
        var carry = 0L
        while (isActive) {
            withFrameNanos { now ->
                carry += now - last
                last = now
                val ms = carry / 1_000_000L
                carry -= ms * 1_000_000L
                // Tras un tirón largo, como mucho 50 ms de golpe.
                if (ms > 0) current(ms.coerceAtMost(50L))
            }
        }
    }
}

@Composable
private fun FeedbackEffects(vm: GameViewModel, prefs: Prefs?) {
    val context = LocalContext.current
    val view = LocalView.current
    val sound = remember { SoundPlayer(context.applicationContext) }
    DisposableEffect(Unit) { onDispose { sound.release() } }
    val currentPrefs by rememberUpdatedState(prefs ?: Prefs())

    LaunchedEffect(Unit) {
        vm.events.collect { event ->
            val pr = currentPrefs
            if (pr.soundOn) {
                when (event) {
                    GameEvent.Folded -> sound.fold()
                    is GameEvent.Matched -> launch {
                        // Una nota por punto: do, mi, sol. Un Perfecto añade el do agudo.
                        listOf(1f, 1.26f, 1.5f).take(event.count).forEachIndexed { i, rate ->
                            if (i > 0) delay(70)
                            sound.note(rate)
                        }
                        if (event.perfects > 0) {
                            delay(90)
                            sound.note(2f, 0.4f)
                        }
                    }
                    GameEvent.Stained -> sound.stain()
                    GameEvent.Finished -> sound.finish()
                    GameEvent.PreviewHit -> Unit
                }
            }
            if (pr.hapticsOn) Haptics.perform(view, event)
        }
    }
}

@Composable
private fun SheetView(state: GameState, vm: GameViewModel, tutorialDone: Boolean, modifier: Modifier) {
    val p = LocalPalette.current
    val tm = rememberTextMeasurer()
    val paths = remember { SheetPaths() }
    val styles = remember(p) {
        SheetTextStyles(
            gain = TextStyle(color = p.accent, fontSize = 28.sp, fontFamily = Fonts.text, fontWeight = FontWeight.SemiBold),
            label = TextStyle(color = p.accent, fontSize = 13.sp, fontFamily = Fonts.text, fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp),
            small = TextStyle(color = p.quiet, fontSize = 14.sp, fontFamily = Fonts.text, fontWeight = FontWeight.Medium),
        )
    }

    // Despliegue de la solapa tras confirmar un doblez.
    val foldAnim = remember { Animatable(0f) }
    var foldAnimFor by remember { mutableIntStateOf(0) }
    LaunchedEffect(state.foldCount) {
        if (state.foldCount == 0) return@LaunchedEffect
        foldAnim.snapTo(1f)
        foldAnimFor = state.foldCount
        delay(110)
        foldAnim.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
    }

    // Efecto de encaje.
    val burst = remember { Animatable(1f) }
    var burstFor by remember { mutableIntStateOf(0) }
    LaunchedEffect(state.foldCount) {
        if (state.foldCount == 0) return@LaunchedEffect
        burst.snapTo(0f)
        burstFor = state.foldCount
        burst.animateTo(1f, tween(800, easing = LinearEasing))
    }

    // Aparición de cada disposición nueva, después de que la hoja se despliegue.
    val appear = remember { Animatable(0f) }
    var appearFor by remember { mutableIntStateOf(-1) }
    LaunchedEffect(state.layoutId) {
        appear.snapTo(0f)
        appearFor = state.layoutId
        if (state.foldCount > 0) delay(260)
        appear.animateTo(1f, tween(320))
    }

    // Dedo fantasma: solo antes del primer doblez de la primera partida.
    val firstPuzzle = state.puzzle.let { it != null && it.levelIndex == 0 && it.moves == 0 }
    val showGhost = (state.phase == Phase.Ready && !tutorialDone) || (firstPuzzle && state.phase == Phase.Playing)
    var ghost: Vec2? = null
    var ghostAlpha = 0f
    if (showGhost) {
        val t by rememberInfiniteTransition(label = "ghost").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
            label = "ghostT",
        )
        val y = if (firstPuzzle) state.dots.firstOrNull()?.pos?.y ?: (state.aspect * 0.5f) else state.aspect * 0.55f
        val endX = if (firstPuzzle) 0.9f else 0.62f
        val u = ((t - 0.15f) / 0.6f).coerceIn(0f, 1f)
        val eased = u * u * (3f - 2f * u)
        ghost = lerp(Vec2(0.02f, y), Vec2(endX, y), eased)
        ghostAlpha = (t / 0.12f).coerceIn(0f, 1f) * (1f - ((t - 0.8f) / 0.15f).coerceIn(0f, 1f))
    }

    val visuals = SheetVisuals(
        foldK = if (state.lastOutcome != null && foldAnimFor != state.foldCount) 1f else foldAnim.value,
        burst = if (burstFor != state.foldCount) 0f else burst.value,
        appear = if (appearFor != state.layoutId) 0f else appear.value,
        ghost = ghost,
        ghostAlpha = ghostAlpha,
    )
    val preview = remember(state.drag, state.dots, state.holes) { vm.preview(state) }
    val aspect = state.aspect

    Canvas(
        modifier = modifier.pointerInput(aspect) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val rect = SheetRect.fit(size.width.toFloat(), size.height.toFloat(), aspect)
                if (!vm.onDragStart(rect.units(down.position))) return@awaitEachGesture
                down.consume()
                val completed = drag(down.id) { change ->
                    vm.onDrag(rect.units(change.position))
                    change.consume()
                }
                if (completed) vm.onDragEnd() else vm.onDragCancel()
            }
        }
    ) {
        val rect = SheetRect.fit(size.width, size.height, aspect)
        drawSheet(state, preview, visuals, p, rect, paths, tm, styles, vm.config)
    }
}

@Composable
private fun Hud(state: GameState?, onPause: () -> Unit) {
    val p = LocalPalette.current
    val score by animateIntAsState(state?.score ?: 0, tween(500), label = "score")
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Txt(formatScore(score), 44.sp, p.ink, family = Fonts.display, align = TextAlign.Start)
            if (state?.daily == true) {
                Txt("Reto diario · " + GameViewModel.todayRule().name, 13.sp, p.quiet, align = TextAlign.Start)
            }
        }
        Txt(
            "racha " + formatMultiplier(Scoring.streakMultiplier(state?.streak ?: 0)),
            14.sp,
            p.quiet,
            weight = FontWeight.Medium,
        )
        Spacer(Modifier.width(8.dp))
        PauseButton(onPause)
    }
}

@Composable
private fun PauseButton(onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = "Pausa", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(16.dp)) {
            val w = 2.5.dp.toPx()
            drawLine(p.ink, Offset(size.width * 0.3f, 0f), Offset(size.width * 0.3f, size.height), w, StrokeCap.Round)
            drawLine(p.ink, Offset(size.width * 0.7f, 0f), Offset(size.width * 0.7f, size.height), w, StrokeCap.Round)
        }
    }
}

@Composable
private fun TimeLine(fraction: Float) {
    val p = LocalPalette.current
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(4.dp)
    ) {
        val y = size.height / 2f
        val w = size.height
        drawLine(p.ink.copy(alpha = 0.15f), Offset(0f, y), Offset(size.width, y), w, StrokeCap.Round)
        if (fraction > 0f) {
            drawLine(p.ink.copy(alpha = 0.85f), Offset(0f, y), Offset(size.width * fraction, y), w, StrokeCap.Round)
        }
    }
}

@Composable
private fun HintLine(state: GameState?, tutorialDone: Boolean) {
    val p = LocalPalette.current
    val hint = when {
        state == null -> ""
        state.phase == Phase.Ready && state.daily -> "Regla de hoy: " + GameViewModel.todayRule().description.lowercase()
        state.phase == Phase.Ready -> "Agarra un borde y dobla la hoja"
        !tutorialDone && state.stageIndex == 1 && state.elapsedMs < 16_000 -> "Un doblez puede llevar varios puntos"
        !tutorialDone && state.stageIndex == 2 && state.elapsedMs < 26_000 -> "Evita las manchas"
        else -> ""
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(56.dp),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(targetState = hint, label = "hint") { text ->
            Txt(text, 17.sp, p.ink, weight = FontWeight.Medium, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Capa que tapa el juego y absorbe los toques. */
@Composable
private fun Overlay(alpha: Float, content: @Composable () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier
            .fillMaxSize()
            .background(p.paper.copy(alpha = alpha))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun PauseOverlay(onResume: () -> Unit, onRestart: () -> Unit, onExit: () -> Unit) {
    val p = LocalPalette.current
    Overlay(alpha = 0.94f) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Txt("Pausa", 48.sp, p.ink, family = Fonts.display)
            Spacer(Modifier.height(16.dp))
            PillButton("Continuar", onResume)
            PillButton("Reiniciar", onRestart, primary = false)
            QuietButton("Salir", onExit)
        }
    }
}

@Composable
private fun ResultOverlay(state: GameState, result: RecordResult?, onAgain: () -> Unit, onHome: () -> Unit) {
    val p = LocalPalette.current
    // Translúcida: detrás queda la hoja con todas las marcas de pliegue de la partida.
    Overlay(alpha = 0.86f) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (result?.newBest == true) {
                Txt(
                    if (state.daily) "MEJOR DEL DÍA" else "NUEVO RÉCORD",
                    14.sp,
                    p.accent,
                    weight = FontWeight.SemiBold,
                    letterSpacing = 3.sp,
                )
            } else {
                Spacer(Modifier.height(18.dp))
            }
            Txt(formatScore(state.score), 88.sp, p.ink, family = Fonts.display)
            Txt("puntos · ${state.foldCount} pliegues", 16.sp, p.quiet)
            Spacer(Modifier.height(28.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                Stat("Mejor doblez", "+" + formatScore(state.bestFoldPoints))
                Stat("Encajados", state.matchedTotal.toString())
                Stat("Perfectos", state.perfectTotal.toString())
            }
            Spacer(Modifier.height(24.dp))
            val medal = Medal.forScore(state.score)
            val next = Medal.entries.firstOrNull { state.score < it.threshold }
            if (medal != null) {
                Txt("Medalla de " + medal.label.lowercase(), 18.sp, p.accent, weight = FontWeight.Medium)
            }
            if (next != null) {
                Txt(
                    "Faltan ${formatScore(next.threshold - state.score)} para " + next.label.lowercase(),
                    15.sp,
                    p.quiet,
                )
            }
            if (result != null) {
                Spacer(Modifier.height(6.dp))
                Txt((if (state.daily) "Mejor de hoy: " else "Récord: ") + formatScore(result.best), 15.sp, p.quiet)
            }
            Spacer(Modifier.height(36.dp))
            PillButton("Otra vez", onAgain)
            Spacer(Modifier.height(8.dp))
            QuietButton("Inicio", onHome)
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    val p = LocalPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Txt(value, 22.sp, p.ink, weight = FontWeight.Medium)
        Txt(label, 13.sp, p.quiet)
    }
}

@Composable
private fun PuzzleHud(number: Int, title: String, moves: Int, par: Int) {
    val p = LocalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Txt("Puzle $number", 36.sp, p.ink, family = Fonts.display, align = TextAlign.Start)
            Txt(title, 14.sp, p.quiet, align = TextAlign.Start)
        }
        Column(horizontalAlignment = Alignment.End) {
            Txt(moves.toString(), 36.sp, p.ink, family = Fonts.display, align = TextAlign.End)
            Txt("dobleces · objetivo $par", 12.sp, p.quiet, align = TextAlign.End)
        }
    }
}

@Composable
private fun PuzzleControls(hint: String, canUndo: Boolean, onUndo: () -> Unit, onRestart: () -> Unit) {
    val p = LocalPalette.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Crossfade(targetState = hint, label = "puzzleHint") { text ->
            Txt(text, 16.sp, p.ink, weight = FontWeight.Medium, modifier = Modifier.fillMaxWidth())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuietButton("Deshacer", onUndo, enabled = canUndo)
            QuietButton("Reiniciar", onRestart)
        }
    }
}

@Composable
private fun PuzzleResultOverlay(
    number: Int,
    title: String,
    moves: Int,
    par: Int,
    stars: Int,
    improved: Boolean,
    hasNext: Boolean,
    onNext: () -> Unit,
    onRetry: () -> Unit,
    onLevels: () -> Unit,
) {
    val p = LocalPalette.current
    Overlay(alpha = 0.88f) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Txt("Puzle $number resuelto", 15.sp, p.quiet, weight = FontWeight.Medium)
            Txt(title, 44.sp, p.ink, family = Fonts.display)
            Spacer(Modifier.height(24.dp))
            StarRow(stars, starSize = 44.dp, spacing = 14.dp)
            Spacer(Modifier.height(16.dp))
            Txt("$moves ${if (moves == 1) "doblez" else "dobleces"} · objetivo $par", 16.sp, p.quiet)
            if (stars < 3) {
                Txt("Se puede en $par ${if (par == 1) "doblez" else "dobleces"}", 15.sp, p.accent, weight = FontWeight.Medium)
            } else if (improved) {
                Txt("¡Perfecto!", 15.sp, p.accent, weight = FontWeight.Medium)
            }
            Spacer(Modifier.height(36.dp))
            if (hasNext) {
                PillButton("Siguiente", onNext)
            } else {
                Txt("Capítulo completo", 18.sp, p.accent, weight = FontWeight.Medium)
            }
            Spacer(Modifier.height(10.dp))
            PillButton("Repetir", onRetry, primary = false)
            Spacer(Modifier.height(4.dp))
            QuietButton("Niveles", onLevels)
        }
    }
}
