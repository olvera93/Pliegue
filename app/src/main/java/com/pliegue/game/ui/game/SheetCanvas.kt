package com.pliegue.game.ui.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import com.pliegue.game.engine.FoldMath
import com.pliegue.game.engine.FoldResolution
import com.pliegue.game.model.Fold
import com.pliegue.game.model.GameConfig
import com.pliegue.game.model.GameState
import com.pliegue.game.model.Stain
import com.pliegue.game.model.Vec2
import com.pliegue.game.ui.common.formatMultiplier
import com.pliegue.game.ui.common.formatScore
import com.pliegue.game.ui.theme.Palette
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/** Dónde está la hoja en pantalla: esquina superior izquierda y píxeles por unidad de hoja. */
class SheetRect(val left: Float, val top: Float, val scale: Float) {
    fun px(v: Vec2) = Offset(left + v.x * scale, top + v.y * scale)
    fun units(o: Offset) = Vec2((o.x - left) / scale, (o.y - top) / scale)

    companion object {
        /** La hoja más grande con esa proporción que cabe centrada en el área. */
        fun fit(width: Float, height: Float, aspect: Float): SheetRect {
            val w = min(width, height / aspect)
            return SheetRect((width - w) / 2f, (height - w * aspect) / 2f, w)
        }
    }
}

/** Paths reutilizados entre fotogramas para no crear objetos en cada dibujo. */
class SheetPaths {
    val fixed = Path()
    val flap = Path()
    val clip = Path()
}

/** Valores de animación que calcula la interfaz y que el dibujo solo lee. */
class SheetVisuals(
    /** Cuánto sigue doblada la solapa del último doblez confirmado (1 → 0 al desplegarse). */
    val foldK: Float,
    /** Progreso del efecto de encaje (0 → 1). */
    val burst: Float,
    /** Aparición de la disposición actual (0 → 1). */
    val appear: Float,
    /** Dedo fantasma del tutorial, en unidades de hoja, y su opacidad. */
    val ghost: Vec2?,
    val ghostAlpha: Float,
)

class SheetTextStyles(
    val gain: TextStyle,
    val label: TextStyle,
    val small: TextStyle,
)

private fun Path.setPolygon(points: List<Vec2>, r: SheetRect) {
    reset()
    if (points.size < 3) return
    points.forEachIndexed { i, v ->
        val o = r.px(v)
        if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y)
    }
    close()
}

private fun clamp01(x: Float) = x.coerceIn(0f, 1f)
private fun easeOut(t: Float): Float {
    val u = 1f - clamp01(t)
    return 1f - u * u * u
}

fun DrawScope.drawSheet(
    s: GameState,
    preview: FoldResolution?,
    v: SheetVisuals,
    p: Palette,
    r: SheetRect,
    paths: SheetPaths,
    tm: TextMeasurer,
    styles: SheetTextStyles,
    config: GameConfig,
) {
    val sheet = FoldMath.sheet(s.aspect)
    val dragFold = s.drag?.takeIf { FoldMath.length(it) >= config.minDrag }
    val outcome = s.lastOutcome
    val fold: Fold?
    val k: Float
    when {
        dragFold != null -> {
            fold = dragFold
            k = 1f
        }
        outcome != null && v.foldK > 0.001f -> {
            fold = outcome.fold
            k = v.foldK
        }
        else -> {
            fold = null
            k = 0f
        }
    }
    val creaseWidth = 1.5.dp.toPx()

    // 1. Parte fija de la hoja y sus marcas de pliegue.
    if (fold == null) {
        paths.fixed.setPolygon(sheet, r)
        drawPath(paths.fixed, p.paper)
        s.creases.forEach { drawLine(p.crease, r.px(it.a), r.px(it.b), creaseWidth) }
    } else {
        paths.fixed.setPolygon(FoldMath.clipPolygon(sheet, fold, keepFlap = false), r)
        drawPath(paths.fixed, p.paper)
        s.creases.forEach { c ->
            FoldMath.clipSegment(c, fold, keepFlap = false)?.let { drawLine(p.crease, r.px(it.a), r.px(it.b), creaseWidth) }
        }
    }

    // 2. Puntos que no se mueven.
    val dotRadius = config.dotRadius * r.scale * (0.5f + 0.5f * v.appear)
    for (d in s.dots) {
        if (fold != null && FoldMath.isOnFlap(d.pos, fold)) continue
        drawCircle(p.ink.copy(alpha = v.appear), dotRadius, r.px(d.pos))
    }

    // 3. La solapa doblada, con sombra y las marcas que lleva encima.
    if (fold != null && k > 0.001f) {
        val flapPoly = FoldMath.clipPolygon(sheet, fold, keepFlap = true)
        if (flapPoly.size >= 3) {
            paths.flap.setPolygon(flapPoly.map { FoldMath.foldedPosition(it, fold, k) }, r)
            val lift = sin(PI * k).toFloat()
            val shadow = Color.Black.copy(alpha = 0.09f * min(1f, k * 2f))
            translate(left = (3f + 6f * lift).dp.toPx(), top = (5f + 10f * lift).dp.toPx()) { drawPath(paths.flap, shadow) }
            translate(left = (1.5f + 3f * lift).dp.toPx(), top = (2.5f + 5f * lift).dp.toPx()) { drawPath(paths.flap, shadow) }
            drawPath(paths.flap, if (k > 0.5f) p.flap else p.paper)
            s.creases.forEach { c ->
                FoldMath.clipSegment(c, fold, keepFlap = true)?.let {
                    drawLine(
                        p.crease,
                        r.px(FoldMath.foldedPosition(it.a, fold, k)),
                        r.px(FoldMath.foldedPosition(it.b, fold, k)),
                        creaseWidth,
                    )
                }
            }
            FoldMath.creaseSegment(fold, s.aspect)?.let {
                drawLine(p.creaseFold, r.px(it.a), r.px(it.b), 2.dp.toPx(), cap = StrokeCap.Round)
            }
        }
    }

    // 4. Huecos: se iluminan si la vista previa mete un punto en ellos.
    val glowing = preview?.matches?.map { it.hole.id }?.toSet().orEmpty()
    for (h in s.holes) {
        val c = r.px(h.pos)
        val radius = h.radius * r.scale * (0.6f + 0.4f * v.appear)
        val glow = h.id in glowing
        val dimmed = if (fold != null && k > 0.5f && FoldMath.isOnFlap(h.pos, fold)) 0.3f else 1f
        val color = if (glow) p.accent else p.ink
        drawCircle(color.copy(alpha = 0.08f * v.appear * dimmed), radius, c)
        drawCircle(
            color.copy(alpha = (if (glow) 0.95f else 0.5f) * v.appear * dimmed),
            radius,
            c,
            style = Stroke(if (glow) 2.5.dp.toPx() else 1.8.dp.toPx()),
        )
    }

    // 5. Manchas, siempre visibles.
    val stainWarning = preview?.stained == true
    for (st in s.stains) drawStain(st, p, r, paths, v.appear, stainWarning)

    // 6. Puntos que viajan en la solapa.
    if (fold != null && k > 0.001f) {
        for (d in s.dots) {
            if (!FoldMath.isOnFlap(d.pos, fold)) continue
            drawCircle(p.ink.copy(alpha = v.appear), dotRadius, r.px(FoldMath.foldedPosition(d.pos, fold, k)))
        }
    }

    // 7. Encajes: el hueco se llena de color, lanza un anillo y desaparece.
    if (outcome != null && v.burst < 1f) {
        drawMatchBurst(s, v, p, r, tm, styles)
    }

    // 8. Dedo fantasma del tutorial.
    val ghost = v.ghost
    if (ghost != null && v.ghostAlpha > 0f) {
        val c = r.px(ghost)
        drawCircle(p.ink.copy(alpha = 0.12f * v.ghostAlpha), 22.dp.toPx(), c)
        drawCircle(p.ink.copy(alpha = 0.45f * v.ghostAlpha), 22.dp.toPx(), c, style = Stroke(1.5.dp.toPx()))
    }
}

private fun DrawScope.drawStain(st: Stain, p: Palette, r: SheetRect, paths: SheetPaths, appear: Float, warn: Boolean) {
    val c = r.px(st.pos)
    val radius = st.radius * r.scale
    // Aviso durante el arrastre: este doblez llevaría un punto a una mancha.
    if (warn) drawCircle(p.accent.copy(alpha = 0.18f * appear), radius + 6.dp.toPx(), c)
    drawCircle(p.stain.copy(alpha = 0.22f * appear), radius, c)
    paths.clip.reset()
    paths.clip.addOval(Rect(c, radius))
    clipPath(paths.clip) {
        val step = 7.dp.toPx()
        val w = 1.5.dp.toPx()
        var x = -2f * radius
        while (x < 2f * radius) {
            drawLine(
                p.stain.copy(alpha = 0.85f * appear),
                Offset(c.x + x - radius, c.y - radius),
                Offset(c.x + x + radius, c.y + radius),
                w,
            )
            x += step
        }
    }
    drawCircle(
        (if (warn) p.accent else p.stain).copy(alpha = 0.9f * appear),
        radius,
        c,
        style = Stroke(if (warn) 2.5.dp.toPx() else 1.5.dp.toPx()),
    )
}

private fun DrawScope.drawMatchBurst(
    s: GameState,
    v: SheetVisuals,
    p: Palette,
    r: SheetRect,
    tm: TextMeasurer,
    styles: SheetTextStyles,
) {
    val outcome = s.lastOutcome ?: return
    val b = v.burst
    for (m in outcome.matches) {
        val c = r.px(m.hole.pos)
        val radius = m.hole.radius * r.scale
        val fill = easeOut(b / 0.25f)
        val shrink = clamp01((b - 0.45f) / 0.55f)
        drawCircle(p.accent.copy(alpha = 1f - shrink), radius * (0.45f + 0.55f * fill) * (1f - 0.9f * shrink), c)
        drawCircle(
            p.accent.copy(alpha = 0.8f * (1f - b)),
            radius + 0.18f * r.scale * easeOut(b),
            c,
            style = Stroke(2.dp.toPx()),
        )
        if (m.perfect) {
            val pb = clamp01((b - 0.1f) / 0.9f)
            drawCircle(
                p.accent.copy(alpha = 0.5f * (1f - pb)),
                radius + 0.3f * r.scale * easeOut(pb),
                c,
                style = Stroke(1.5.dp.toPx()),
            )
        }
    }

    // Texto flotante con los puntos ganados.
    val textAlpha = clamp01(b * 6f) * (1f - clamp01((b - 0.7f) / 0.3f))
    if (textAlpha <= 0f) return
    val anchor: Vec2 = if (outcome.matches.isNotEmpty()) {
        Vec2(
            outcome.matches.map { it.hole.pos.x }.average().toFloat(),
            outcome.matches.minOf { it.hole.pos.y } - 0.14f,
        )
    } else {
        outcome.fold.to
    }
    val rise = 0.08f * easeOut(b)
    val center = r.px(Vec2(anchor.x.coerceIn(0.2f, 0.8f), (anchor.y - rise).coerceAtLeast(0.12f)))

    fun drawCentered(text: String, style: TextStyle, dy: Float) {
        val layout = tm.measure(text, style)
        drawText(
            layout,
            topLeft = Offset(center.x - layout.size.width / 2f, center.y + dy - layout.size.height / 2f),
            alpha = textAlpha,
        )
    }

    if (s.puzzle != null) {
        // En el Puzle no hay puntos: solo se avisa del doblez bloqueado.
        if (outcome.stained) drawCentered("una mancha lo impide", styles.small, 0f)
        return
    }
    if (outcome.matches.isNotEmpty()) {
        if (outcome.perfects > 0) drawCentered("PERFECTO", styles.label, -28.dp.toPx())
        drawCentered("+" + formatScore(outcome.points), styles.gain, 0f)
        if (outcome.multiplier > 1f) drawCentered("racha " + formatMultiplier(outcome.multiplier), styles.small, 26.dp.toPx())
    }
    if (outcome.stained) {
        drawCentered("racha rota", styles.small, if (outcome.matches.isEmpty()) 0f else 48.dp.toPx())
    }
}
