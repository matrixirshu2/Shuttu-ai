package com.shuttu.ai.character

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private val Ink = Color(0xFF26215C)
private val Body = Color(0xFF8F85F0)
private val Light = Color(0xFFC9C3FF)

/** 2.5D placeholder character. One design is shared by every mood. */
@Composable
fun ShuttuCharacter(mood: Mood, modifier: Modifier = Modifier) {
    val phase by rememberInfiniteTransition(label = "shuttu").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing)),
        label = "phase"
    )
    Crossfade(mood, modifier, label = "mood") { m -> Canvas(Modifier.fillMaxSize()) { drawShuttu(m, phase) } }
}

internal fun DrawScope.drawShuttu(mood: Mood, t: Float) {
    val u = size.minDimension / 200f
    val wave = sin(t * 2 * PI).toFloat()
    val fast = sin(t * 8 * PI).toFloat()
    val dx = when (mood) {
        Mood.WALKING -> wave * 18
        Mood.RUNNING -> wave * 30
        else -> 0f
    }
    val dy = when (mood) {
        Mood.JUMPING, Mood.TASK_DONE -> -abs(sin(t * 4 * PI).toFloat()) * 28
        Mood.WALKING -> -abs(fast) * 4
        Mood.RUNNING -> -abs(fast) * 9
        Mood.LAUGHING -> fast * 4
        Mood.SAD -> 8f
        else -> wave * 3
    }
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    fun line(a: Offset, b: Offset) = drawLine(Ink, a, b, 5 * u, StrokeCap.Round)
    fun arc(x: Float, y: Float, w: Float, h: Float, start: Float, sweep: Float) =
        drawArc(Ink, start, sweep, false, p(x, y), Size(w * u, h * u), style = Stroke(5 * u, cap = StrokeCap.Round))

    translate(dx * u, dy * u) {
        val step = if (mood == Mood.WALKING || mood == Mood.RUNNING) fast * 8 else 0f
        drawOval(Ink, p(62f, 168f - step.coerceAtLeast(0f)), Size(30 * u, 18 * u))
        drawOval(Ink, p(108f, 168f + step.coerceAtMost(0f)), Size(30 * u, 18 * u))
        drawOval(
            Brush.radialGradient(listOf(Light, Body), center = p(75f, 60f), radius = 140 * u),
            p(30f, 30f), Size(140 * u, 148 * u)
        )
        line(p(100f, 32f), p(100f + wave * 6, 12f))
        drawCircle(if (mood == Mood.LISTENING) Color(0xFF3DDC97) else Color(0xFFFFC857), 8 * u, p(100f + wave * 6, 12f))

        val blink = mood == Mood.IDLE && t > 0.94f
        listOf(72f, 128f).forEach { x ->
            when {
                mood == Mood.SLEEPING || blink -> arc(x - 14, 82f, 28f, 16f, 0f, 180f)
                mood == Mood.HAPPY || mood == Mood.LAUGHING || mood == Mood.TASK_DONE ->
                    arc(x - 14, 86f, 28f, 22f, 180f, 180f)
                else -> {
                    val big = if (mood == Mood.SURPRISED) 22f else 18f
                    val look = if (mood == Mood.THINKING) -6f else 0f
                    drawCircle(Color.White, big * u, p(x, 92f))
                    drawCircle(Ink, 11 * u, p(x, 92f + look))
                    drawCircle(Color.White, 4 * u, p(x - 4, 87f + look))
                }
            }
        }
        drawCircle(Color(0x66FF6FAE), 10 * u, p(52f, 120f))
        drawCircle(Color(0x66FF6FAE), 10 * u, p(148f, 120f))

        when (mood) {
            Mood.TALKING -> drawOval(Ink, p(88f, 122f), Size(24 * u, (8 + abs(fast) * 18) * u))
            Mood.LAUGHING -> drawArc(Ink, 0f, 180f, true, p(78f, 108f), Size(44 * u, 40 * u))
            Mood.SURPRISED -> drawCircle(Ink, 11 * u, p(100f, 134f))
            Mood.SAD -> arc(84f, 130f, 32f, 22f, 180f, 180f)
            Mood.THINKING, Mood.SLEEPING -> line(p(90f, 132f), p(110f, 132f))
            else -> arc(82f, 112f, 36f, 28f, 20f, 140f)
        }
    }
}
