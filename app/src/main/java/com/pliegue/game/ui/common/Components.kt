package com.pliegue.game.ui.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pliegue.game.ui.theme.Fonts
import com.pliegue.game.ui.theme.LocalPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun Txt(
    text: String,
    size: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    family: FontFamily = Fonts.text,
    weight: FontWeight = FontWeight.Normal,
    letterSpacing: TextUnit = 0.sp,
    align: TextAlign = TextAlign.Center,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontSize = size,
            fontFamily = family,
            fontWeight = weight,
            letterSpacing = letterSpacing,
            textAlign = align,
        ),
    )
}

/** Botón en forma de píldora: relleno de tinta si es el principal, solo contorno si no. */
@Composable
fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = true) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .clip(shape)
            .then(if (primary) Modifier.background(p.ink) else Modifier.border(1.5.dp, p.ink.copy(alpha = 0.3f), shape))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 36.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Txt(text, 18.sp, if (primary) p.paper else p.ink, weight = FontWeight.Medium)
    }
}

@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val p = LocalPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Txt(text, 16.sp, p.quiet.copy(alpha = if (enabled) 1f else 0.35f), weight = FontWeight.Medium)
    }
}

/** Fila de estrellas: rellenas en color de acento, vacías solo con contorno. */
@Composable
fun StarRow(filled: Int, modifier: Modifier = Modifier, total: Int = 3, starSize: Dp = 16.dp, spacing: Dp = 4.dp) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(spacing)) {
        repeat(total) { i -> Star(i < filled, starSize) }
    }
}

@Composable
fun Star(filled: Boolean, starSize: Dp) {
    val p = LocalPalette.current
    Canvas(Modifier.size(starSize)) {
        val s = size.minDimension
        val outer = s / 2f
        val inner = outer * 0.45f
        val cx = size.width / 2f
        val cy = size.height / 2f + s * 0.04f
        val path = Path()
        for (k in 0 until 10) {
            val r = if (k % 2 == 0) outer else inner
            val a = -PI / 2 + k * PI / 5
            val x = cx + (r * cos(a)).toFloat()
            val y = cy + (r * sin(a)).toFloat()
            if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        if (filled) {
            drawPath(path, p.accent)
        } else {
            drawPath(path, p.quiet.copy(alpha = 0.6f), style = Stroke(1.5.dp.toPx()))
        }
    }
}

@Composable
fun ToggleRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val track by animateColorAsState(if (checked) p.accent else p.quiet.copy(alpha = 0.35f), label = "track")
    val knob by animateDpAsState(if (checked) 22.dp else 2.dp, label = "knob")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
            ) { onToggle(!checked) }
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, 18.sp, p.ink, align = TextAlign.Start)
        Box(
            Modifier
                .size(width = 48.dp, height = 28.dp)
                .clip(RoundedCornerShape(50))
                .background(track)
        ) {
            Box(
                Modifier
                    .offset(x = knob, y = 2.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(p.paper)
            )
        }
    }
}

/** 2030 → "2.030". */
fun formatScore(value: Int): String =
    value.toString().reversed().chunked(3).joinToString(".").reversed()

/** 1,2f → "×1,2"; 2f → "×2". */
fun formatMultiplier(m: Float): String {
    val whole = m.toInt()
    return if (m == whole.toFloat()) "×$whole" else "×" + m.toString().replace('.', ',')
}
