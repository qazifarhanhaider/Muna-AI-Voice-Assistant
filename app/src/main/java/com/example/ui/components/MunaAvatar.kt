package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.ai.MunaAppState
import com.example.ai.MunaAvatarMood
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.MagentaGlow
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianVoid
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MunaAvatar(
    appState: MunaAppState,
    mood: MunaAvatarMood,
    inputLevel: Float,
    outputLevel: Float,
    animationsEnabled: Boolean,
    customAvatarUri: String?,
    modifier: Modifier = Modifier,
    avatarSize: Dp = 236.dp
) {
    val activeAudioLevel = when (appState) {
        MunaAppState.LISTENING -> inputLevel
        MunaAppState.SPEAKING -> outputLevel
        else -> 0f
    }

    val smoothLevel by animateFloatAsState(
        targetValue = if (animationsEnabled) activeAudioLevel else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f),
        label = "avatarAudioLevel"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "munaAvatarLoop")

    val breathScale by infiniteTransition.animateFloat(
        initialValue = 0.985f,
        targetValue = 1.022f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathScale"
    )

    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitAngle"
    )

    val pulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulsePhase"
    )

    val effectiveScale = when {
        !animationsEnabled -> 1f
        appState == MunaAppState.SPEAKING -> 1f + (smoothLevel * 0.065f)
        appState == MunaAppState.LISTENING -> 1f + (smoothLevel * 0.035f)
        appState == MunaAppState.IDLE -> breathScale
        else -> 1f
    }

    val ringPrimaryColor = when {
        mood == MunaAvatarMood.HAPPY -> MintSuccess
        appState == MunaAppState.LISTENING -> ElectricBlue
        appState == MunaAppState.SPEAKING -> NeonViolet
        appState == MunaAppState.THINKING -> MagentaGlow
        appState == MunaAppState.CONNECTING -> ElectricBlue
        appState == MunaAppState.IDLE -> NeonViolet.copy(alpha = 0.65f)
        else -> Color(0xFF4C3F72)
    }

    val ringSecondaryColor = when (appState) {
        MunaAppState.LISTENING -> Color(0xFF38BDF8)
        MunaAppState.SPEAKING -> ElectricBlue
        MunaAppState.THINKING -> NeonViolet
        else -> NeonViolet
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(avatarSize + 84.dp)
            .testTag("muna_avatar")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = avatarSize.toPx() / 2f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringPrimaryColor.copy(alpha = if (appState == MunaAppState.DISCONNECTED) 0.12f else 0.34f),
                        ringSecondaryColor.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * 1.48f
                ),
                center = center,
                radius = baseRadius * 1.48f
            )

            if (animationsEnabled) {
                when {
                    appState == MunaAppState.LISTENING -> {
                        val ringCount = 3
                        for (i in 0 until ringCount) {
                            val localPhase = (pulsePhase + i.toFloat() / ringCount) % 1f
                            val radius = baseRadius + (localPhase * 42.dp.toPx()) + (smoothLevel * 18.dp.toPx())
                            val alpha = (1f - localPhase) * (0.45f + smoothLevel * 0.45f)
                            drawCircle(
                                color = ElectricBlue.copy(alpha = alpha.coerceIn(0f, 0.9f)),
                                radius = radius,
                                center = center,
                                style = Stroke(width = (2.5f + (smoothLevel * 2f)).dp.toPx())
                            )
                        }
                    }

                    appState == MunaAppState.THINKING -> {
                        val particleCount = 10
                        val orbitRadius = baseRadius + 24.dp.toPx()
                        for (i in 0 until particleCount) {
                            val angleRad = ((orbitAngle + i * (360f / particleCount)) * PI / 180.0)
                            val px = center.x + (cos(angleRad) * orbitRadius).toFloat()
                            val py = center.y + (sin(angleRad) * orbitRadius).toFloat()
                            val dotRadius = if (i % 2 == 0) 5.dp.toPx() else 3.dp.toPx()
                            val dotColor = if (i % 2 == 0) NeonViolet else MagentaGlow
                            drawCircle(
                                color = dotColor.copy(alpha = 0.85f),
                                radius = dotRadius,
                                center = Offset(px, py)
                            )
                        }
                        rotate(orbitAngle, pivot = center) {
                            drawArc(
                                brush = Brush.sweepGradient(
                                    listOf(Color.Transparent, NeonViolet, MagentaGlow, Color.Transparent)
                                ),
                                startAngle = 0f,
                                sweepAngle = 220f,
                                useCenter = false,
                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                                topLeft = Offset(center.x - baseRadius - 12.dp.toPx(), center.y - baseRadius - 12.dp.toPx()),
                                size = androidx.compose.ui.geometry.Size(
                                    (baseRadius + 12.dp.toPx()) * 2f,
                                    (baseRadius + 12.dp.toPx()) * 2f
                                )
                            )
                        }
                    }

                    appState == MunaAppState.SPEAKING -> {
                        val speakRadius1 = baseRadius + 10.dp.toPx() + (smoothLevel * 26.dp.toPx())
                        val speakRadius2 = baseRadius + 22.dp.toPx() + (smoothLevel * 38.dp.toPx())
                        drawCircle(
                            brush = Brush.sweepGradient(
                                listOf(NeonViolet, ElectricBlue, MagentaGlow, NeonViolet)
                            ),
                            radius = speakRadius1,
                            center = center,
                            style = Stroke(width = 3.dp.toPx())
                        )
                        drawCircle(
                            color = ElectricBlue.copy(alpha = (0.25f + smoothLevel * 0.55f).coerceIn(0f, 0.85f)),
                            radius = speakRadius2,
                            center = center,
                            style = Stroke(width = 1.8.dp.toPx())
                        )
                    }

                    appState == MunaAppState.CONNECTING -> {
                        rotate(orbitAngle * 1.4f, pivot = center) {
                            drawArc(
                                brush = Brush.sweepGradient(
                                    listOf(Color.Transparent, ElectricBlue, NeonViolet, Color.Transparent)
                                ),
                                startAngle = 0f,
                                sweepAngle = 270f,
                                useCenter = false,
                                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                                topLeft = Offset(center.x - baseRadius - 12.dp.toPx(), center.y - baseRadius - 12.dp.toPx()),
                                size = androidx.compose.ui.geometry.Size(
                                    (baseRadius + 12.dp.toPx()) * 2f,
                                    (baseRadius + 12.dp.toPx()) * 2f
                                )
                            )
                        }
                    }

                    mood == MunaAvatarMood.HAPPY -> {
                        val sparkleCount = 8
                        val sparkleOrbit = baseRadius + 22.dp.toPx()
                        for (i in 0 until sparkleCount) {
                            val angle = ((orbitAngle * 0.5f + i * 45f) * PI / 180.0)
                            val sx = center.x + (cos(angle) * sparkleOrbit).toFloat()
                            val sy = center.y + (sin(angle) * sparkleOrbit).toFloat()
                            drawCircle(
                                color = MintSuccess.copy(alpha = 0.8f),
                                radius = 3.5.dp.toPx(),
                                center = Offset(sx, sy)
                            )
                        }
                    }
                }
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(avatarSize)
                .scale(effectiveScale)
                .clip(CircleShape)
                .background(ObsidianVoid)
                .border(
                    width = 2.5.dp,
                    brush = Brush.linearGradient(
                        listOf(ringPrimaryColor, ringSecondaryColor)
                    ),
                    shape = CircleShape
                )
                .padding(4.dp)
                .clip(CircleShape)
        ) {
            val parsedCustom = AvatarAssetProvider.parseCustomUri(customAvatarUri)
            if (parsedCustom != null) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(parsedCustom)
                        .crossfade(true)
                        .build(),
                    contentDescription = "Muna AI custom avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Crossfade(
                    targetState = mood,
                    animationSpec = tween(durationMillis = 360),
                    label = "munaPortraitMood"
                ) { activeMood ->
                    Image(
                        painter = painterResource(id = AvatarAssetProvider.resolveDrawable(activeMood)),
                        contentDescription = if (activeMood == MunaAvatarMood.HAPPY) {
                            "Muna AI cheerful avatar"
                        } else {
                            "Muna AI assistant avatar"
                        },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}
