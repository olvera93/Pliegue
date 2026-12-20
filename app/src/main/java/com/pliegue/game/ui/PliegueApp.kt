package com.pliegue.game.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pliegue.game.ui.game.GameScreen
import com.pliegue.game.ui.game.GameViewModel
import com.pliegue.game.ui.home.HomeScreen
import com.pliegue.game.ui.puzzle.PuzzleSelectScreen
import com.pliegue.game.ui.settings.SettingsScreen
import com.pliegue.game.ui.theme.LocalPalette
import com.pliegue.game.ui.theme.PliegueTheme

enum class Screen { Home, Game, PuzzleSelect, Settings }

@Composable
fun PliegueApp(vm: GameViewModel = viewModel()) {
    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
    var autoStarted by rememberSaveable { mutableStateOf(false) }
    // Al salir de una partida se vuelve a la lista de puzles o al inicio, según de dónde se vino.
    var playingPuzzle by rememberSaveable { mutableStateOf(false) }
    val prefs by vm.prefs.collectAsStateWithLifecycle()

    // La primera vez se juega directamente: la primera partida hace de tutorial.
    LaunchedEffect(prefs) {
        val loaded = prefs ?: return@LaunchedEffect
        if (!autoStarted) {
            autoStarted = true
            if (!loaded.tutorialDone && screen == Screen.Home) {
                vm.newGame(daily = false)
                playingPuzzle = false
                screen = Screen.Game
            }
        }
    }

    PliegueTheme {
        val p = LocalPalette.current
        Box(Modifier.fillMaxSize().background(p.background)) {
            Crossfade(targetState = screen, animationSpec = tween(250), label = "screen") { current ->
                when (current) {
                    Screen.Home -> HomeScreen(
                        vm,
                        onPlay = { daily ->
                            vm.newGame(daily)
                            playingPuzzle = false
                            screen = Screen.Game
                        },
                        onPuzzles = { screen = Screen.PuzzleSelect },
                        onSettings = { screen = Screen.Settings },
                    )
                    Screen.PuzzleSelect -> PuzzleSelectScreen(
                        vm,
                        onPlay = { index ->
                            vm.newPuzzle(index)
                            playingPuzzle = true
                            screen = Screen.Game
                        },
                        onBack = { screen = Screen.Home },
                    )
                    Screen.Game -> GameScreen(
                        vm,
                        onExit = {
                            vm.leaveGame()
                            screen = if (playingPuzzle) Screen.PuzzleSelect else Screen.Home
                        },
                    )
                    Screen.Settings -> SettingsScreen(vm, onBack = { screen = Screen.Home })
                }
            }
        }
    }
}
