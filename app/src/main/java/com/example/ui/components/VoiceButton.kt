package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.MunaAppState
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassBorderCyan
import com.example.ui.theme.MagentaGlow
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextPrimary

@Composable
fun VoiceButton(
    appState: MunaAppState,
    isPoweredOn: Boolean,
    isMicMuted: Boolean,
    inputLevel: Float,
    animationsEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "micPulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    val reactiveScale by animateFloatAsState(
        targetValue = if (animationsEnabled && appState == MunaAppState.LISTENING) {
            1f + (inputLevel * 0.12f)
        } else {
            1f
        },
        animationSpec = spring(dampingRatio = 0.6f),
        label = "reactiveScale"
    )

    val primaryGlow by animateColorAsState(
        targetValue = when {
            !isPoweredOn || appState == MunaAppState.DISCONNECTED -> NeonViolet.copy(alpha = 0.85f)
            isMicMuted -> Color(0xFF4C3F72)
            appState == MunaAppState.LISTENING -> ElectricBlue
            appState == MunaAppState.SPEAKING -> MagentaGlow
            else -> NeonViolet
        },
        label = "micGlowColor"
    )

    val secondaryGlow by animateColorAsState(
        targetValue = when {
            !isPoweredOn || appState == MunaAppState.DISCONNECTED -> ElectricBlue.copy(alpha = 0.7f)
            isMicMuted -> Color(0xFF2D2249)
            appState == MunaAppState.LISTENING -> NeonViolet
            appState == MunaAppState.SPEAKING -> ElectricBlue
            else -> ElectricBlue
        },
        label = "micSecondaryGlow"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(98.dp)
            .testTag("voice_mic_button")
    ) {
        if (animationsEnabled && appState == MunaAppState.LISTENING && !isMicMuted) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .scale(pulse)
                    .clip(CircleShape)
                    .background(ElectricBlue.copy(alpha = 0.22f))
            )
        }

        val interactionSource = remember { MutableInteractionSource() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(82.dp)
                .scale(reactiveScale)
                .minimumInteractiveComponentSize()
                .shadow(
                    elevation = 18.dp,
                    shape = CircleShape,
                    ambientColor = primaryGlow,
                    spotColor = primaryGlow
                )
                .clip(CircleShape)
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(primaryGlow, secondaryGlow)
                    )
                )
                .border(1.5.dp, GlassBorderCyan, CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true, color = Color.White),
                    onClick = onClick
                )
        ) {
            when {
                appState == MunaAppState.CONNECTING -> {
                    CircularProgressIndicator(
                        color = TextPrimary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(30.dp)
                    )
                }
                isPoweredOn && isMicMuted -> {
                    Icon(
                        imageVector = Icons.Rounded.MicOff,
                        contentDescription = "Microphone muted, tap to unmute",
                        tint = TextPrimary,
                        modifier = Modifier.size(34.dp)
                    )
                }
                appState == MunaAppState.SPEAKING -> {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Muna is speaking, tap to interrupt",
                        tint = TextPrimary,
                        modifier = Modifier.size(36.dp)
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = if (isPoweredOn) "Mute microphone" else "Activate Muna voice assistant",
                        tint = TextPrimary,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
        }
    }
}
