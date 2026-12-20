package com.pliegue.game.ui.puzzle

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pliegue.game.data.Prefs
import com.pliegue.game.puzzle.Puzzle
import com.pliegue.game.puzzle.PuzzleLevel
import com.pliegue.game.ui.common.QuietButton
import com.pliegue.game.ui.common.StarRow
import com.pliegue.game.ui.common.Txt
import com.pliegue.game.ui.game.GameViewModel
import com.pliegue.game.ui.theme.Fonts
import com.pliegue.game.ui.theme.LocalPalette

@Composable
fun PuzzleSelectScreen(vm: GameViewModel, onPlay: (levelIndex: Int) -> Unit, onBack: () -> Unit) {
    val p = LocalPalette.current
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val current = prefs ?: Prefs()
    BackHandler(onBack = onBack)

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        Txt("Puzles", 44.sp, p.ink, family = Fonts.display, align = TextAlign.Start)
        Txt(Puzzle.CHAPTER_NAME, 16.sp, p.quiet, align = TextAlign.Start)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            StarRow(1, total = 1, starSize = 16.dp)
            Spacer(Modifier.width(8.dp))
            Txt("${current.totalStars} de ${Puzzle.maxStars}", 15.sp, p.ink)
        }
        Spacer(Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Puzzle.levels.withIndex().chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { (index, level) ->
                        LevelCell(
                            level = level,
                            stars = current.starsFor(index),
                            unlocked = current.isUnlocked(index),
                            onClick = { onPlay(index) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
        Txt("Capítulo 2 · próximamente", 14.sp, p.quiet, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            QuietButton("Volver", onBack)
        }
    }
}

@Composable
private fun LevelCell(level: PuzzleLevel, stars: Int, unlocked: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .aspectRatio(0.9f)
            .clip(shape)
            .background(if (unlocked) p.paper else Color.Transparent)
            .then(if (unlocked) Modifier else Modifier.border(1.5.dp, p.quiet.copy(alpha = 0.3f), shape))
            .clickable(enabled = unlocked, role = Role.Button, onClickLabel = "Jugar ${level.title}", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Txt(level.number.toString(), 32.sp, if (unlocked) p.ink else p.quiet.copy(alpha = 0.6f), family = Fonts.display)
            Spacer(Modifier.height(6.dp))
            if (unlocked) {
                StarRow(stars, starSize = 12.dp, spacing = 3.dp)
            } else {
                Txt("bloqueado", 11.sp, p.quiet)
            }
        }
    }
}
