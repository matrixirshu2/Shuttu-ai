package com.shuttu.ai.character

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.geometry.CornerRadius
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private val Outline = Color(0xFF23364B)
private val Pearl = Color(0xFFF2F8FA)
private val Aqua = Color(0xFF71E6E4)
private val Deep = Color(0xFF102337)

/** Loudness of the audio now playing, or -1 when it isn't known. */
object Mouth { var level by mutableFloatStateOf(-1f) }

/** Glossy, animated 2.5D mascot renderer. The same character is used in the app and floating overlay. */
@Composable
fun ShuttuCharacter(mood: Mood, modifier: Modifier = Modifier) {
    val phase by rememberInfiniteTransition(label = "shuttu").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "phase"
    )
    Crossfade(mood, modifier, label = "mood") { current ->
        Canvas(Modifier.fillMaxSize()) { drawShuttu(current, phase) }
    }
}

internal fun DrawScope.drawShuttu(mood: Mood, t: Float) {
    val u = size.minDimension / 200f
    val wave = sin(t * 2 * PI).toFloat()
    val fast = sin(t * 8 * PI).toFloat()
    val moving = mood == Mood.WALKING || mood == Mood.RUNNING
    val dx = if (moving) wave * if (mood == Mood.RUNNING) 12f else 6f else 0f
    val dy = when (mood) {
        Mood.JUMPING, Mood.TASK_DONE -> -abs(wave) * 12f
        Mood.SAD -> 5f
        Mood.LAUGHING -> fast * 2f
        else -> wave * 2f
    }
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    translate(dx * u, dy * u) {
        val armSwing = if (moving) fast * 8f else if (mood == Mood.TALKING) wave * 5f else 0f

        // Soft floor shadow and compact body.
        drawOval(Color(0x553D6B80), p(48f, 171f), Size(104 * u, 15 * u))
        drawLine(Outline, p(74f, 143f), p(67f + armSwing, 166f), 9 * u, StrokeCap.Round)
        drawLine(Outline, p(126f, 143f), p(133f - armSwing, 166f), 9 * u, StrokeCap.Round)
        drawLine(Brush.linearGradient(listOf(Pearl, Color(0xFFB8D1DC))), p(74f, 143f), p(67f + armSwing, 166f), 6 * u, StrokeCap.Round)
        drawLine(Brush.linearGradient(listOf(Pearl, Color(0xFFB8D1DC))), p(126f, 143f), p(133f - armSwing, 166f), 6 * u, StrokeCap.Round)

        // Feet and torso.
        drawRoundRect(Outline, p(65f, 157f), Size(28 * u, 20 * u), CornerRadius(10 * u))
        drawRoundRect(Outline, p(107f, 157f), Size(28 * u, 20 * u), CornerRadius(10 * u))
        drawRoundRect(Brush.linearGradient(listOf(Color(0xFFDBE9ED), Color(0xFF8EAFBF))), p(68f, 158f), Size(22 * u, 15 * u), CornerRadius(8 * u))
        drawRoundRect(Brush.linearGradient(listOf(Color(0xFFDBE9ED), Color(0xFF8EAFBF))), p(110f, 158f), Size(22 * u, 15 * u), CornerRadius(8 * u))
        drawRoundRect(Outline, p(62f, 123f), Size(76 * u, 47 * u), CornerRadius(19 * u))
        drawRoundRect(Brush.linearGradient(listOf(Color(0xFFF7FCFD), Color(0xFFB6D2DC))), p(65f, 126f), Size(70 * u, 40 * u), CornerRadius(17 * u))
        drawRoundRect(Color(0xFF6ACFD0), p(89f, 139f), Size(22 * u, 5 * u), CornerRadius(3 * u))

        // Ear pods.
        drawCircle(Outline, 17 * u, p(35f, 82f))
        drawCircle(Outline, 17 * u, p(165f, 82f))
        drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFF9BB9C8))), 13 * u, p(35f, 82f))
        drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFF9BB9C8))), 13 * u, p(165f, 82f))
        drawCircle(Aqua, 4 * u, p(35f, 82f))
        drawCircle(Aqua, 4 * u, p(165f, 82f))

        // Pearl shell with a subtle specular highlight.
        drawOval(Outline, p(35f, 25f), Size(130 * u, 115 * u))
        drawOval(Brush.linearGradient(listOf(Color.White, Color(0xFFD6E7EC), Color(0xFF8DAFBE))), p(38f, 28f), Size(124 * u, 109 * u))
        drawOval(Color(0x66FFFFFF), p(51f, 36f), Size(34 * u, 15 * u))

        // Dark glass face plate.
        drawRoundRect(Deep, p(51f, 58f), Size(98 * u, 58 * u), CornerRadius(25 * u))
        drawRoundRect(Color(0xFF173A50), p(54f, 61f), Size(92 * u, 52 * u), CornerRadius(23 * u))

        val blink = mood == Mood.SLEEPING || (mood == Mood.IDLE && t > 0.965f)
        val eyeY = if (mood == Mood.SAD) 86f else 84f
        listOf(78f, 122f).forEach { x ->
            if (blink) {
                drawLine(Aqua, p(x - 9f, eyeY), p(x + 9f, eyeY), 3.5f * u, StrokeCap.Round)
            } else {
                val eyeHeight = if (mood == Mood.SURPRISED) 19f else 13f
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFE6FFFF), Aqua, Color(0xFF3DBBCB))), p(x - 7f, eyeY - eyeHeight / 2), Size(14 * u, eyeHeight * u), CornerRadius(8 * u))
                drawCircle(Color.White, 2.2f * u, p(x - 2f, eyeY - 3f))
            }
        }

        when (mood) {
            Mood.TALKING -> drawRoundRect(Aqua, p(91f, 99f), Size(18 * u, (3f + (if (Mouth.level >= 0f) Mouth.level * 12f else abs(fast) * 9f)) * u), CornerRadius(7 * u))
            Mood.LAUGHING -> drawArc(Aqua, 0f, 180f, true, p(88f, 93f), Size(24 * u, 15 * u))
            Mood.SURPRISED -> drawCircle(Aqua, 5 * u, p(100f, 103f))
            Mood.SAD -> drawArc(Aqua, 200f, 140f, false, p(88f, 98f), Size(24 * u, 15 * u), style = Stroke(2.5f * u, cap = StrokeCap.Round))
            Mood.THINKING -> drawRoundRect(Aqua, p(91f, 101f), Size(18 * u, 3 * u), CornerRadius(2 * u))
            else -> drawArc(Aqua, 20f, 140f, false, p(88f, 95f), Size(24 * u, 15 * u), style = Stroke(2.5f * u, cap = StrokeCap.Round))
        }

        // Antenna light changes when listening.
        drawLine(Outline, p(100f, 29f), p(100f, 16f), 4 * u, StrokeCap.Round)
        drawCircle(if (mood == Mood.LISTENING) Color(0xFF58F0B5) else Aqua, 7 * u, p(100f, 14f))
        drawCircle(Color.White, 2.2f * u, p(98f, 12f))
    }
}
