package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.MunaUiState
import com.example.ui.components.AudioWaveform
import com.example.ui.components.MunaAvatar
import com.example.ui.components.StatusIndicator
import com.example.ui.components.VoiceButton
import com.example.ui.theme.CoralError
import com.example.ui.theme.DeepCosmicPurple
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlassSurfaceElevated
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    uiState: MunaUiState,
    onPowerToggle: () -> Unit,
    onMicClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onGrantPermission: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            ObsidianVoid,
                            DeepCosmicPurple.copy(alpha = 0.88f),
                            ObsidianVoid
                        )
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            NeonViolet.copy(alpha = 0.20f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.25f, size.height * 0.22f),
                        radius = size.width * 0.78f
                    ),
                    center = Offset(size.width * 0.25f, size.height * 0.22f),
                    radius = size.width * 0.78f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ElectricBlue.copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.78f, size.height * 0.62f),
                        radius = size.width * 0.72f
                    ),
                    center = Offset(size.width * 0.78f, size.height * 0.62f),
                    radius = size.width * 0.72f
                )
            }
    ) {
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            val isCompactHeight = maxHeight < 680.dp
            val avatarSize = if (isCompactHeight) 186.dp else 232.dp

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text(
                            text = "MUNA AI",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Your Personal AI Voice Assistant",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(GlassSurface)
                            .border(1.dp, GlassBorder, RoundedCornerShape(50))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = if (uiState.networkStatus.isConnected) {
                                Icons.Rounded.Wifi
                            } else {
                                Icons.Rounded.WifiOff
                            },
                            contentDescription = "Network status",
                            tint = if (uiState.networkStatus.isConnected) MintSuccess else CoralError,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = uiState.networkStatus.transportLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 10.dp else 16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MunaAvatar(
                        appState = uiState.appState,
                        mood = uiState.avatarMood,
                        inputLevel = uiState.inputLevel,
                        outputLevel = uiState.outputLevel,
                        animationsEnabled = uiState.settings.animationsEnabled,
                        customAvatarUri = uiState.settings.customAvatarUri,
                        avatarSize = avatarSize
                    )

                    StatusIndicator(
                        appState = uiState.appState,
                        mood = uiState.avatarMood,
                        toolActivityLabel = uiState.toolActivityLabel
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(GlassSurface)
                            .border(1.dp, GlassBorder, RoundedCornerShape(24.dp))
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        AudioWaveform(
                            appState = uiState.appState,
                            bands = uiState.waveformBands,
                            animationsEnabled = uiState.settings.animationsEnabled
                        )
                    }

                    AnimatedVisibility(
                        visible = !uiState.errorMessage.isNullOrBlank(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(CoralError.copy(alpha = 0.14f))
                                .border(1.dp, CoralError.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = uiState.errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (!uiState.micPermissionGranted) {
                                TextButton(onClick = onGrantPermission) {
                                    Text("Allow", color = ElectricBlue)
                                }
                            } else {
                                TextButton(onClick = onDismissError) {
                                    Text("Dismiss", color = TextSecondary)
                                }
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(34.dp))
                        .background(GlassSurfaceElevated)
                        .border(1.dp, GlassBorder, RoundedCornerShape(34.dp))
                        .padding(horizontal = 18.dp, vertical = 12.dp)
                ) {
                    DockActionButton(
                        label = if (uiState.isPoweredOn) "ON" else "POWER",
                        isActive = uiState.isPoweredOn,
                        activeColor = MintSuccess,
                        testTag = "power_button",
                        onClick = onPowerToggle
                    ) { tint ->
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = if (uiState.isPoweredOn) "Power off Muna" else "Power on Muna",
                            tint = tint,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    VoiceButton(
                        appState = uiState.appState,
                        isPoweredOn = uiState.isPoweredOn,
                        isMicMuted = uiState.isMicMuted,
                        inputLevel = uiState.inputLevel,
                        animationsEnabled = uiState.settings.animationsEnabled,
                        onClick = onMicClick
                    )

                    DockActionButton(
                        label = "SETTINGS",
                        isActive = false,
                        activeColor = ElectricBlue,
                        testTag = "settings_button",
                        onClick = onOpenSettings
                    ) { tint ->
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Open Muna AI Settings",
                            tint = tint,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DockActionButton(
    label: String,
    isActive: Boolean,
    activeColor: Color,
    testTag: String,
    onClick: () -> Unit,
    iconContent: @Composable (Color) -> Unit
) {
    val tint = if (isActive) activeColor else TextSecondary
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(54.dp)
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .background(
                    if (isActive) activeColor.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.05f)
                )
                .border(
                    width = 1.dp,
                    color = if (isActive) activeColor.copy(alpha = 0.6f) else GlassBorder,
                    shape = CircleShape
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(bounded = true, color = Color.White),
                    onClick = onClick
                )
                .testTag(testTag)
        ) {
            iconContent(tint)
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (isActive) activeColor else TextMuted,
            textAlign = TextAlign.Center
        )
    }
}
