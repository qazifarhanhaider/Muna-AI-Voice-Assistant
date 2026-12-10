package com.example.ui.components

import android.net.Uri
import androidx.annotation.DrawableRes
import com.example.R
import com.example.ai.MunaAvatarMood

object AvatarAssetProvider {
    @DrawableRes
    val defaultPortraitRes: Int = R.drawable.img_muna_avatar_default

    @DrawableRes
    val happyPortraitRes: Int = R.drawable.img_muna_avatar_happy

    fun resolveDrawable(mood: MunaAvatarMood): Int = when (mood) {
        MunaAvatarMood.HAPPY -> happyPortraitRes
        MunaAvatarMood.NEUTRAL -> defaultPortraitRes
    }

    fun parseCustomUri(uriString: String?): Uri? {
        if (uriString.isNullOrBlank()) return null
        return try {
            Uri.parse(uriString)
        } catch (_: Exception) {
            null
        }
    }
}
