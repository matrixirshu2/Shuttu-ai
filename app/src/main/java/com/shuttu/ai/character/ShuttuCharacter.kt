package com.shuttu.ai.character

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Jarvis HUD palette: deep space navy, electric cyan, mood-coloured glow. */
object Jarvis {
    val Background = Color(0xFF020617)
    val Panel = Color(0xFF0B1226)
    val PanelEdge = Color(0xFF164E63)
    val Cyan = Color(0xFF22D3EE)
    val CyanBright = Color(0xFFA5F3FC)
    val Text = Color(0xFFE2E8F0)
    val Muted = Color(0xFF94A3B8)
}

/** The glow colour of Shuttu's core for each mood. */
fun Mood.glow(): Color = when (this) {
    Mood.HAPPY, Mood.TASK_DONE -> Color(0xFF34D399)
    Mood.LAUGHING -> Color(0xFFFACC15)
    Mood.EXCITED -> Color(0xFFF472B6)
    Mood.SAD -> Color(0xFF60A5FA)
    Mood.ANGRY -> Color(0xFFEF4444)
    Mood.STUBBORN -> Color(0xFFFB923C)
    Mood.CALM -> Color(0xFF2DD4BF)
    Mood.SURPRISED -> Color(0xFFFDE68A)
    Mood.SLEEPING -> Color(0xFF6366F1)
    Mood.LISTENING -> Color(0xFF4ADE80)
    Mood.THINKING -> Color(0xFFA78BFA)
    Mood.TALKING -> Jarvis.CyanBright
    else -> Jarvis.Cyan // IDLE, WALKING, RUNNING, JUMPING
}

/**
 * Shuttu v0.9: a Jarvis-style glowing core with rotating HUD rings.
 * The cute face stays inside the core so Shuttu keeps its identity;
 * colour, ring speed, pulse and expression carry the emotion.
 * [talking] pulses the core and animates the mouth while TTS speaks,
 * without losing the emotional mood colour.
 */
@Composable
fun ShuttuCharacter(mood: Mood, modifier: Modifier = Modifier, talking: Boolean = false) {
    val phase by rememberInfiniteTransition(label = "shuttu").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "phase"
    )
    Canvas(modifier.fillMaxSize()) { drawShuttu(mood, phase, talking) }
}

internal fun DrawScope.drawShuttu(mood: Mood, t: Float, talking: Boolean = false) {
    val u = size.minDimension / 200f
    val glow = mood.glow()
    val wave = sin(t * 2 * PI).toFloat()
    val fast = sin(t * 8 * PI).toFloat()
    val center = Offset(size.width / 2f, size.height / 2f)
    val speakPulse = if (talking || mood == Mood.TALKING) abs(fast) * 0.06f else 0f
    val breathe = when (mood) {
        Mood.SLEEPING -> wave * 0.015f
        Mood.SAD -> wave * 0.01f
        Mood.EXCITED, Mood.LAUGHING -> abs(wave) * 0.05f
        Mood.ANGRY -> fast * 0.02f
        else -> wave * 0.03f
    }
    val dx = when (mood) {
        Mood.WALKING -> wave * 14f
        Mood.RUNNING -> wave * 24f
        Mood.ANGRY -> fast * 2.5f
        Mood.STUBBORN -> wave * 3f
        else -> 0f
    }
    val dy = when (mood) {
        Mood.JUMPING, Mood.TASK_DONE -> -abs(sin(t * 4 * PI).toFloat()) * 20f
        Mood.LAUGHING, Mood.EXCITED -> -abs(fast) * 6f
        Mood.SAD -> 7f
        Mood.SLEEPING -> wave * 2f
        else -> wave * 2.5f
    }
    val dim = when (mood) {
        Mood.SLEEPING -> 0.45f
        Mood.SAD -> 0.7f
        else -> 1f
    }
    val ringSpeed = when (mood) {
        Mood.THINKING -> 720f
        Mood.RUNNING, Mood.EXCITED -> 540f
        Mood.LISTENING -> 300f
        Mood.SLEEPING, Mood.SAD -> 60f
        Mood.ANGRY -> -420f
        Mood.STUBBORN -> -140f
        else -> 180f
    }

    translate(dx * u, dy * u) {
        // Outer halo
        drawCircle(
            Brush.radialGradient(
                listOf(glow.copy(alpha = 0.35f * dim), glow.copy(alpha = 0.10f * dim), Color.Transparent),
                center = center, radius = 96 * u
            ),
            radius = 96 * u, center = center
        )
        // Rotating HUD rings with gaps
        rotate(degrees = t * ringSpeed, pivot = center) {
            drawArc(glow.copy(alpha = 0.9f * dim), -90f, 250f, false,
                Offset(center.x - 82 * u, center.y - 82 * u), Size(164 * u, 164 * u),
                style = Stroke(3.5f * u, cap = StrokeCap.Round))
            drawArc(glow.copy(alpha = 0.45f * dim), 40f, 120f, false,
                Offset(center.x - 82 * u, center.y - 82 * u), Size(164 * u, 164 * u),
                style = Stroke(3.5f * u, cap = StrokeCap.Round))
        }
        rotate(degrees = -t * ringSpeed * 0.7f, pivot = center) {
            drawArc(glow.copy(alpha = 0.65f * dim), 0f, 160f, false,
                Offset(center.x - 70 * u, center.y - 70 * u), Size(140 * u, 140 * u),
                style = Stroke(2.5f * u, cap = StrokeCap.Round))
            drawArc(glow.copy(alpha = 0.3f * dim), 200f, 90f, false,
                Offset(center.x - 70 * u, center.y - 70 * u), Size(140 * u, 140 * u),
                style = Stroke(2.5f * u, cap = StrokeCap.Round))
            // Tick marks around the inner ring
            for (i in 0 until 24) {
                val a = i * 15f * PI.toFloat() / 180f
                val long = i % 6 == 0
                val r1 = 74f * u
                val r2 = (if (long) 80f else 77f) * u
                drawLine(
                    glow.copy(alpha = (if (long) 0.85f else 0.4f) * dim),
                    Offset(center.x + cos(a) * r1, center.y + sin(a) * r1),
                    Offset(center.x + cos(a) * r2, center.y + sin(a) * r2),
                    strokeWidth = 2f * u, cap = StrokeCap.Round
                )
            }
        }
        // Listening ripples
        if (mood == Mood.LISTENING) {
            for (i in 0 until 3) {
                val p = (t + i / 3f) % 1f
                drawCircle(glow.copy(alpha = (1f - p) * 0.35f), radius = (58f + p * 38f) * u,
                    center = center, style = Stroke(2.5f * u))
            }
        }
        // Glowing core
        val coreR = 56f * u * (1f + breathe + speakPulse)
        drawCircle(
            Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.95f * dim), glow.copy(alpha = 0.85f * dim),
                    glow.copy(alpha = 0.25f * dim)),
                center = Offset(center.x - coreR * 0.3f, center.y - coreR * 0.35f),
                radius = coreR * 1.5f
            ),
            radius = coreR, center = center
        )
        drawCircle(glow.copy(alpha = 0.9f * dim), radius = coreR, center = center,
            style = Stroke(2f * u))

        // Face inside the core (keeps Shuttu's identity)
        val ink = Color(0xFF0B1226)
        fun p(x: Float, y: Float) = Offset(center.x + (x - 100f) * u, center.y + (y - 100f) * u)
        fun arc(x: Float, y: Float, w: Float, h: Float, start: Float, sweep: Float) =
            drawArc(ink, start, sweep, false, p(x, y), Size(w * u, h * u),
                style = Stroke(4.5f * u, cap = StrokeCap.Round))
        fun line(a: Offset, b: Offset) = drawLine(ink, a, b, 4.5f * u, StrokeCap.Round)

        // Brows carry anger / stubbornness / sadness
        when (mood) {
            Mood.ANGRY -> { line(p(66f, 70f), p(86f, 80f)); line(p(134f, 70f), p(114f, 80f)) }
            Mood.STUBBORN -> { line(p(66f, 76f), p(86f, 76f)); line(p(114f, 72f), p(134f, 72f)) }
            Mood.SAD -> { line(p(66f, 80f), p(86f, 72f)); line(p(134f, 80f), p(114f, 72f)) }
            Mood.SURPRISED, Mood.EXCITED -> { arc(66f, 66f, 20f, 12f, 180f, 180f); arc(114f, 66f, 20f, 12f, 180f, 180f) }
            else -> {}
        }
        val blink = (mood == Mood.IDLE || mood == Mood.CALM) && t > 0.94f
        listOf(76f, 124f).forEach { x ->
            when {
                mood == Mood.SLEEPING || blink -> arc(x - 12, 86f, 24f, 14f, 0f, 180f)
                mood == Mood.HAPPY || mood == Mood.LAUGHING || mood == Mood.TASK_DONE ||
                    mood == Mood.EXCITED -> arc(x - 12, 90f, 24f, 20f, 180f, 180f)
                mood == Mood.ANGRY || mood == Mood.STUBBORN -> {
                    // Half-lidded, unimpressed eyes
                    drawCircle(Color.White, 13 * u, p(x, 94f))
                    drawCircle(ink, 7 * u, p(x, 97f))
                    line(p(x - 13, 88f), p(x + 13, 88f))
                }
                else -> {
                    val big = if (mood == Mood.SURPRISED) 17f else 14f
                    val look = when (mood) {
                        Mood.THINKING -> -5f
                        Mood.SAD -> 4f
                        else -> 0f
                    }
                    drawCircle(Color.White, big * u, p(x, 94f))
                    drawCircle(ink, 8 * u, p(x, 94f + look))
                    drawCircle(Color.White, 3 * u, p(x - 3, 90f + look))
                }
            }
        }
        if (mood == Mood.HAPPY || mood == Mood.LAUGHING || mood == Mood.STUBBORN)
            listOf(58f, 142f).forEach {
                drawCircle(Color(0x55FF6FAE), 8 * u, p(it, 116f))
            }
        when {
            talking || mood == Mood.TALKING ->
                drawOval(ink, p(89f, 120f), Size(22 * u, (7 + abs(fast) * 16) * u))
            mood == Mood.LAUGHING ->
                drawArc(ink, 0f, 180f, true, p(82f, 106f), Size(36 * u, 34 * u))
            mood == Mood.SURPRISED || mood == Mood.EXCITED ->
                drawCircle(ink, 9 * u, p(100f, 128f))
            mood == Mood.SAD -> arc(86f, 126f, 28f, 20f, 180f, 180f)
            mood == Mood.ANGRY -> arc(86f, 122f, 28f, 18f, 200f, 140f)
            mood == Mood.STUBBORN -> {
                // Pout: small circle pushed to one side
                drawCircle(ink, 6 * u, p(112f, 124f))
            }
            mood == Mood.THINKING || mood == Mood.SLEEPING -> line(p(90f, 126f), p(110f, 126f))
            mood == Mood.CALM -> arc(86f, 112f, 28f, 22f, 25f, 130f)
            else -> arc(84f, 110f, 32f, 26f, 20f, 140f)
        }
        if (mood == Mood.SLEEPING) {
            // Drifting Zzz
            val zx = 138f + wave * 3f
            val zy = 52f - (t * 18f)
            line(p(zx, zy), p(zx + 12, zy)); line(p(zx + 12, zy), p(zx, zy + 12)); line(p(zx, zy + 12), p(zx + 12, zy + 12))
        }
    }
}
