package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.MunaAppState
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.MagentaGlow
import com.example.ui.theme.NeonViolet
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun AudioWaveform(
    appState: MunaAppState,
    bands: FloatArray,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "waveformIdle")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    val activeMultiplier by animateFloatAsState(
        targetValue = when (appState) {
            MunaAppState.SPEAKING, MunaAppState.LISTENING -> 1f
            MunaAppState.THINKING, MunaAppState.CONNECTING -> 0.55f
            MunaAppState.IDLE -> 0.25f
            MunaAppState.DISCONNECTED -> 0.1f
        },
        animationSpec = spring(dampingRatio = 0.8f),
        label = "waveMultiplier"
    )

    val barColors = when (appState) {
        MunaAppState.LISTENING -> listOf(ElectricBlue, Color(0xFF60A5FA))
        MunaAppState.SPEAKING -> listOf(NeonViolet, ElectricBlue, MagentaGlow)
        MunaAppState.THINKING -> listOf(NeonViolet, MagentaGlow)
        MunaAppState.CONNECTING -> listOf(ElectricBlue, NeonViolet)
        else -> listOf(NeonViolet.copy(alpha = 0.55f), ElectricBlue.copy(alpha = 0.45f))
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp)
            .testTag("audio_waveform")
    ) {
        val barCount = 24
        val totalWidth = size.width
        val spacing = totalWidth / (barCount * 2f)
        val barWidth = (totalWidth - spacing * (barCount - 1)) / barCount
        val centerY = size.height / 2f
        val maxHalfHeight = size.height * 0.46f

        val brush = Brush.horizontalGradient(colors = barColors)

        for (i in 0 until barCount) {
            val bandIdx = (i * bands.size) / barCount
            val rawEnergy = if (bands.isNotEmpty()) bands[bandIdx.coerceIn(0, bands.lastIndex)] else 0f

            val syntheticWave = if (animationsEnabled) {
                val normPos = i.toFloat() / barCount
                val env = sin(normPos * PI).toFloat()
                ((sin(wavePhase + i * 0.48f) + 1f) * 0.5f) * env
            } else {
                0.2f
            }

            val energy = when (appState) {
                MunaAppState.LISTENING, MunaAppState.SPEAKING ->
                    (rawEnergy * 0.85f + syntheticWave * 0.22f).coerceIn(0.08f, 1f)
                MunaAppState.THINKING, MunaAppState.CONNECTING ->
                    (0.18f + syntheticWave * 0.55f)
                MunaAppState.IDLE ->
                    (0.08f + syntheticWave * 0.22f)
                MunaAppState.DISCONNECTED -> 0.08f
            }

            val barHalfHeight = (maxHalfHeight * energy * activeMultiplier).coerceAtLeast(3.dp.toPx())
            val x = i * (barWidth + spacing)

            drawRoundRect(
                brush = brush,
                topLeft = Offset(x, centerY - barHalfHeight),
                size = Size(barWidth.coerceAtLeast(3.dp.toPx()), barHalfHeight * 2f),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
