package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.BuildConfig
import com.example.ai.MunaAppState
import com.example.data.LanguagePreference
import com.example.data.SUPPORTED_MUNA_VOICES
import com.example.ui.MunaUiState
import com.example.ui.components.AvatarAssetProvider
import com.example.ui.theme.CoralError
import com.example.ui.theme.DeepCosmicPurple
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: MunaUiState,
    onBack: () -> Unit,
    onSelectVoice: (String) -> Unit,
    onSelectLanguage: (LanguagePreference) -> Unit,
    onToggleSoundEffects: (Boolean) -> Unit,
    onToggleAutoReconnect: (Boolean) -> Unit,
    onToggleAnimations: (Boolean) -> Unit,
    onToggleMediaControl: (Boolean) -> Unit,
    onCustomAvatarSelected: (String?) -> Unit,
    onRequestMicPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    BackHandler {
        onBack()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            onCustomAvatarSelected(uri.toString())
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(ObsidianVoid, DeepCosmicPurple, ObsidianVoid)
                )
            )
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Muna",
                        tint = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "SETTINGS",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "Assistant Name: ${uiState.settings.assistantName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ElectricBlue
                    )
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 16.dp)
            ) {
                item {
                    SettingsGlassCard(
                        title = "Muna Avatar & Identity",
                        icon = Icons.Outlined.Palette
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val customUri = AvatarAssetProvider.parseCustomUri(uiState.settings.customAvatarUri)
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, ElectricBlue, CircleShape)
                            ) {
                                if (customUri != null) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(customUri)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = "Custom Muna portrait",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = AvatarAssetProvider.defaultPortraitRes),
                                        contentDescription = "Default Muna portrait",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Assistant: ${uiState.settings.assistantName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Replaceable avatar portrait",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = ElectricBlue),
                                modifier = Modifier.testTag("pick_avatar_button")
                            ) {
                                Text("Replace Avatar")
                            }
                            if (!uiState.settings.customAvatarUri.isNullOrBlank()) {
                                TextButton(
                                    onClick = { onCustomAvatarSelected(null) },
                                    modifier = Modifier.testTag("reset_avatar_button")
                                ) {
                                    Text("Reset Default", color = TextSecondary)
                                }
                            }
                        }
                    }
                }

                item {
                    SettingsGlassCard(
                        title = "Voice Selection",
                        icon = Icons.Outlined.RecordVoiceOver
                    ) {
                        Text(
                            text = "Select Muna's natural Gemini Live voice persona:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SUPPORTED_MUNA_VOICES.forEach { voice ->
                                val selected = uiState.settings.voiceName == voice.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectVoice(voice.id) },
                                    label = {
                                        Text("${voice.label} • ${voice.tone}")
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NeonViolet.copy(alpha = 0.28f),
                                        selectedLabelColor = TextPrimary,
                                        containerColor = Color.White.copy(alpha = 0.04f),
                                        labelColor = TextSecondary
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = GlassBorder,
                                        selectedBorderColor = ElectricBlue
                                    )
                                )
                            }
                        }
                    }
                }

                item {
                    SettingsGlassCard(
                        title = "Language Preference",
                        icon = Icons.Outlined.Language
                    ) {
                        Text(
                            text = "Muna automatically recognizes English, Hindi, and Nepali:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LanguagePreference.entries.forEach { lang ->
                                val selected = uiState.settings.languagePreference == lang
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (selected) ElectricBlue.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.03f)
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) ElectricBlue else GlassBorder,
                                            RoundedCornerShape(14.dp)
                                        )
                                        .clickable { onSelectLanguage(lang) }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Text(
                                        text = lang.label,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (selected) TextPrimary else TextSecondary,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selected) {
                                        Text(
                                            text = "ACTIVE",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ElectricBlue
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    SettingsGlassCard(
                        title = "Experience & Behavior",
                        icon = Icons.Outlined.Tune
                    ) {
                        SettingsSwitchRow(
                            title = "Sound Effects",
                            subtitle = "Play subtle audio chimes on connect and mute",
                            checked = uiState.settings.soundEffectsEnabled,
                            testTag = "switch_sound_effects",
                            onCheckedChange = onToggleSoundEffects
                        )
                        SettingsSwitchRow(
                            title = "Auto Reconnect",
                            subtitle = "Automatically resume session after network drops",
                            checked = uiState.settings.autoReconnectEnabled,
                            testTag = "switch_auto_reconnect",
                            onCheckedChange = onToggleAutoReconnect
                        )
                        SettingsSwitchRow(
                            title = "Animations",
                            subtitle = "Enable glowing avatar rings, particles, and reactive wave",
                            checked = uiState.settings.animationsEnabled,
                            testTag = "switch_animations",
                            onCheckedChange = onToggleAnimations
                        )
                        SettingsSwitchRow(
                            title = "Media Playback Control",
                            subtitle = "Allow Muna to pause, skip, or adjust device media volume",
                            checked = uiState.settings.mediaControlAllowed,
                            testTag = "switch_media_control",
                            onCheckedChange = onToggleMediaControl
                        )
                    }
                }

                item {
                    SettingsGlassCard(
                        title = "Permissions & Connection Status",
                        icon = Icons.Outlined.Mic
                    ) {
                        StatusRow(
                            label = "Microphone Permission",
                            value = if (uiState.micPermissionGranted) "Granted" else "Not Granted",
                            valueColor = if (uiState.micPermissionGranted) MintSuccess else CoralError
                        )
                        if (!uiState.micPermissionGranted) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onRequestMicPermission) {
                                    Text("Grant Microphone", color = ElectricBlue)
                                }
                                TextButton(onClick = {
                                    val intent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null)
                                    )
                                    context.startActivity(intent)
                                }) {
                                    Text("App Settings", color = TextSecondary)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        val apiStatusText = when {
                            uiState.isApiConnected -> "Connected (Live Audio)"
                            uiState.appState == MunaAppState.CONNECTING -> "Connecting…"
                            else -> "Disconnected"
                        }
                        val apiColor = when {
                            uiState.isApiConnected -> MintSuccess
                            uiState.appState == MunaAppState.CONNECTING -> ElectricBlue
                            else -> TextMuted
                        }
                        StatusRow(
                            label = "API Connection Status",
                            value = apiStatusText,
                            valueColor = apiColor
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        StatusRow(
                            label = "Internet Connectivity",
                            value = if (uiState.networkStatus.isConnected) {
                                "Online (${uiState.networkStatus.transportLabel})"
                            } else {
                                "Offline"
                            },
                            valueColor = if (uiState.networkStatus.isConnected) MintSuccess else CoralError
                        )
                    }
                }

                item {
                    SettingsGlassCard(
                        title = "About Muna AI",
                        icon = Icons.Outlined.Info
                    ) {
                        Text(
                            text = "Muna AI Assistant • Version ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Strict real-time audio-to-audio voice assistant powered by Gemini Live API via Firebase AI Logic & App Check. Supports automatic English, Hindi, and Nepali conversation, barge-in interruption, and secure voice tools (Time, Device Info, Calculator, Web Search, Browser Launch, and Media Controls).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingsGlassCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(GlassSurface)
            .border(1.dp, GlassBorder, RoundedCornerShape(22.dp))
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ElectricBlue,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        content()
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianVoid,
                checkedTrackColor = ElectricBlue,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = Color.White.copy(alpha = 0.1f)
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun StatusRow(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = valueColor
        )
    }
}
