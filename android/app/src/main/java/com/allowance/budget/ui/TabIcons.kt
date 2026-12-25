package com.allowance.budget.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

private val Ease = CubicBezierEasing(0.45f, 0f, 0.2f, 1f)
private val RecurringPath = PathParser().parsePathString("M4 12a8 8 0 0 1 14-5.3L20 9M20 4v5h-5M20 12a8 8 0 0 1-14 5.3L4 15M4 20v-5h5").toPath()
private val C = Offset(12f, 12f)

/** 0 at both ends, 1 across the middle stretch: the "go there and come back" curve. */
private fun hold(p: Float, rise: Float, fall: Float): Float = when {
    p < rise -> Ease.transform(p / rise)
    p < fall -> 1f
    else -> Ease.transform((1f - p) / (1f - fall))
}

/**
 * The tab bar icons, drawn on a 24-unit grid like the line icons, with a little animation that plays
 * whenever [play] goes up:
 * - today: the clock's minute hand goes round twice and the hour hand once, ending where they started
 * - recurring: the arrows go round once
 * - history: the calendar turns solid (outline gone, its line cut out) and back
 * - setup: the top knob slides left and the bottom one right, and back
 */
@Composable
fun TabIcon(tab: String, play: Int, tint: Color, modifier: Modifier = Modifier.size(23.dp)) =
    TabIcon(tab, rememberTabPlay(tab, play), tint, modifier)

/** How far a tab icon's animation is: it runs from 0 to 1 whenever [play] goes up. */
@Composable
fun rememberTabPlay(tab: String, play: Int): State<Float> {
    val p = remember { Animatable(1f) }
    LaunchedEffect(play) {
        if (play > 0) {
            p.snapTo(0f)
            p.animateTo(1f, tween(if (tab == "today") 900 else 800, easing = if (tab == "history") CubicBezierEasing(0.4f, 0f, 0.6f, 1f) else Ease))
        }
    }
    return p.asState()
}

/** The same icon with its animation at [p], so that two copies of it can move together. */
@Composable
fun TabIcon(tab: String, p: State<Float>, tint: Color, modifier: Modifier = Modifier.size(23.dp)) {
    Canvas(modifier) {
        val k = size.minDimension / 24f
        scale(k, k, pivot = Offset.Zero) {
            val line = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (tab) {
                "today" -> {
                    drawCircle(tint, 8f, C, style = line)
                    rotate(720f * p.value, C) { drawLine(tint, C, Offset(12f, 8f), 2f, StrokeCap.Round) }
                    rotate(360f * p.value, C) { drawLine(tint, C, Offset(15f, 14f), 2f, StrokeCap.Round) }
                }
                "recurring" -> rotate(360f * p.value, C) { drawPath(RecurringPath, tint, style = line) }
                "history" -> history(tint, hold(p.value, 0.3f, 0.65f), line)
                "setup" -> setup(tint, hold(p.value, 0.4f, 0.6f), line)
            }
        }
    }
}

private fun DrawScope.history(tint: Color, q: Float, line: Stroke) {
    if (q < 1f) {
        val c = tint.copy(alpha = tint.alpha * (1f - q))
        drawRoundRect(c, Offset(4f, 5f), Size(16f, 15f), CornerRadius(2f), style = line)
        drawLine(c, Offset(4f, 10f), Offset(20f, 10f), 2f)
        drawLine(c, Offset(9f, 3f), Offset(9f, 7f), 2f, StrokeCap.Round)
        drawLine(c, Offset(15f, 3f), Offset(15f, 7f), 2f, StrokeCap.Round)
    }
    if (q > 0f) {
        // Solid calendar in its own layer, so its line can be cut out (cleared) without touching the outline.
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(0f, 0f, 24f, 24f), Paint().apply { alpha = q })
            drawRoundRect(tint, Offset(3f, 4f), Size(18f, 17f), CornerRadius(3f))
            drawLine(Color.Black, Offset(3f, 10f), Offset(21f, 10f), 2f, blendMode = BlendMode.Clear)
            drawLine(tint, Offset(9f, 2f), Offset(9f, 5f), 2f, StrokeCap.Round)
            drawLine(tint, Offset(15f, 2f), Offset(15f, 5f), 2f, StrokeCap.Round)
            canvas.restore()
        }
    }
}

private fun DrawScope.setup(tint: Color, q: Float, line: Stroke) {
    val top = 16f - 6f * q
    val bottom = 10f + 6f * q
    fun slider(y: Float, knob: Float) {
        drawLine(tint, Offset(4f, y), Offset(knob - 2f, y), 2f, StrokeCap.Round)
        drawLine(tint, Offset(knob + 2f, y), Offset(20f, y), 2f, StrokeCap.Round)
        drawCircle(tint, 2f, Offset(knob, y), style = line)
    }
    slider(7f, top)
    slider(17f, bottom)
}
