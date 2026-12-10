package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.MunaAppState
import com.example.ai.MunaAvatarMood
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MagentaGlow
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun StatusIndicator(
    appState: MunaAppState,
    mood: MunaAvatarMood,
    toolActivityLabel: String?,
    modifier: Modifier = Modifier
) {
    val dotColor by animateColorAsState(
        targetValue = when {
            mood == MunaAvatarMood.HAPPY && appState == MunaAppState.SPEAKING -> MintSuccess
            appState == MunaAppState.LISTENING -> ElectricBlue
            appState == MunaAppState.SPEAKING -> NeonViolet
            appState == MunaAppState.THINKING -> MagentaGlow
            appState == MunaAppState.CONNECTING -> ElectricBlue
            appState == MunaAppState.IDLE -> NeonViolet.copy(alpha = 0.7f)
            else -> TextMuted
        },
        label = "statusDotColor"
    )

    val subtitle = when (appState) {
        MunaAppState.DISCONNECTED -> "Tap Power or Mic to wake Muna"
        MunaAppState.CONNECTING -> "Establishing Gemini Live audio link…"
        MunaAppState.IDLE -> "Mic paused • Tap mic to resume"
        MunaAppState.LISTENING -> "Listening in English, Hindi, or Nepali"
        MunaAppState.THINKING -> "Processing securely…"
        MunaAppState.SPEAKING -> "Speak anytime to interrupt"
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.testTag("status_indicator")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(GlassSurface)
                .border(1.dp, GlassBorder, RoundedCornerShape(50))
                .padding(horizontal = 18.dp, vertical = 9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = appState.displayLabel.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )
        }

        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )

        AnimatedVisibility(
            visible = !toolActivityLabel.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(NeonViolet.copy(alpha = 0.18f))
                    .border(1.dp, NeonViolet.copy(alpha = 0.5f), RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 5.dp)
            ) {
                Text(
                    text = toolActivityLabel.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricBlue
                )
            }
        }
    }
}
