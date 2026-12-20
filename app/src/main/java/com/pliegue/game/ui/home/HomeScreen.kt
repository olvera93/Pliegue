package com.pliegue.game.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pliegue.game.engine.Medal
import com.pliegue.game.puzzle.Puzzle
import com.pliegue.game.ui.common.PillButton
import com.pliegue.game.ui.common.QuietButton
import com.pliegue.game.ui.common.Txt
import com.pliegue.game.ui.common.formatScore
import com.pliegue.game.ui.game.GameViewModel
import com.pliegue.game.ui.theme.Fonts
import com.pliegue.game.ui.theme.LocalPalette

@Composable
fun HomeScreen(vm: GameViewModel, onPlay: (daily: Boolean) -> Unit, onPuzzles: () -> Unit, onSettings: () -> Unit) {
    val p = LocalPalette.current
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val best = prefs?.bestScore ?: 0
    val dailyBest = prefs?.dailyBestFor(GameViewModel.todayKey()) ?: 0

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        SheetIcon()
        Spacer(Modifier.height(28.dp))
        Txt("pliegue", 72.sp, p.ink, family = Fonts.display)
        Txt("Un doblez. Una decisión.", 17.sp, p.quiet)
        Spacer(Modifier.height(40.dp))
        if (best > 0) {
            val medal = Medal.forScore(best)
            Txt(
                "Récord " + formatScore(best) + (medal?.let { " · " + it.label } ?: ""),
                15.sp,
                p.ink,
                weight = FontWeight.Medium,
            )
            Spacer(Modifier.height(20.dp))
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PillButton("Jugar", onClick = { onPlay(false) }, modifier = Modifier.fillMaxWidth(0.7f))
            PillButton("Puzles", onClick = onPuzzles, modifier = Modifier.fillMaxWidth(0.7f), primary = false)
            PillButton("Reto diario", onClick = { onPlay(true) }, modifier = Modifier.fillMaxWidth(0.7f), primary = false)
            val rule = GameViewModel.todayRule()
            Txt("Hoy: ${rule.name} · ${rule.description.lowercase()}", 14.sp, p.quiet)
            val stars = prefs?.totalStars ?: 0
            if (stars > 0) Txt("Puzles: $stars de ${Puzzle.maxStars} estrellas", 14.sp, p.quiet)
            if (dailyBest > 0) Txt("Mejor de hoy: " + formatScore(dailyBest), 14.sp, p.quiet)
        }
        Spacer(Modifier.weight(1f))
        QuietButton("Ajustes", onSettings)
    }
}

/** Hoja con la esquina doblada y un punto de tinta: el icono del juego. */
@Composable
private fun SheetIcon() {
    val p = LocalPalette.current
    Canvas(Modifier.size(112.dp)) {
        val s = size.width
        val cut = s * 0.32f
        val body = Path().apply {
            moveTo(0f, 0f)
            lineTo(s, 0f)
            lineTo(s, s - cut)
            lineTo(s - cut, s)
            lineTo(0f, s)
            close()
        }
        val corner = Path().apply {
            moveTo(s, s - cut)
            lineTo(s - cut, s)
            lineTo(s - cut, s - cut)
            close()
        }
        translate(left = 4.dp.toPx(), top = 7.dp.toPx()) {
            drawPath(body, Color.Black.copy(alpha = 0.08f))
        }
        drawPath(body, p.paper)
        drawPath(corner, p.flap)
        drawLine(p.creaseFold, Offset(s, s - cut), Offset(s - cut, s), 1.5.dp.toPx())
        drawCircle(p.accent, s * 0.1f, Offset(s * 0.42f, s * 0.42f))
    }
}
