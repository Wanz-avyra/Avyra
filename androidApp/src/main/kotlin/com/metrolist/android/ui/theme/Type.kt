/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.theme

import android.content.Context
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.metrolist.android.R
import com.metrolist.android.utils.AppFontManager
import com.metrolist.android.utils.QuickFontManager
import com.metrolist.shared.settings.FontOption
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.theme.MetrolistTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Bundled offline-first Sora font family used as Avyra's default typeface. */
val SoraFontFamily: FontFamily =
    FontFamily(
        Font(R.font.sora_regular, FontWeight.Normal, FontStyle.Normal),
        Font(R.font.sora_medium, FontWeight.Medium, FontStyle.Normal),
        Font(R.font.sora_semibold, FontWeight.SemiBold, FontStyle.Normal),
        Font(R.font.sora_bold, FontWeight.Bold, FontStyle.Normal),
    )

@Composable
fun getAppTypography(): Typography {
    val context = LocalContext.current
    val appFont = Settings.shared.appFont
    val customFontFile = Settings.shared.androidCustomFontFile
    val activeFontId = Settings.shared.androidActiveFontId
    val font by produceState<FontFamily>(SoraFontFamily, appFont, customFontFile, activeFontId) {
        value = withContext(Dispatchers.IO) { resolveFontFamily(context, appFont, customFontFile, activeFontId) }
    }
    val typography = MetrolistTypography()

    return Typography(
        fontFamily = font,
        displayLarge = typography.displayLarge.copy(fontFamily = font),
        displayMedium = typography.displayMedium.copy(fontFamily = font),
        displaySmall = typography.displaySmall.copy(fontFamily = font),
        headlineLarge = typography.headlineLarge.copy(fontFamily = font),
        headlineMedium = typography.headlineMedium.copy(fontFamily = font),
        headlineSmall = typography.headlineSmall.copy(fontFamily = font),
        titleLarge = typography.titleLarge.copy(fontFamily = font),
        titleMedium = typography.titleMedium.copy(fontFamily = font),
        titleSmall = typography.titleSmall.copy(fontFamily = font),
        bodyLarge = typography.bodyLarge.copy(fontFamily = font),
        bodyMedium = typography.bodyMedium.copy(fontFamily = font),
        bodySmall = typography.bodySmall.copy(fontFamily = font),
        labelLarge = typography.labelLarge.copy(fontFamily = font),
        labelMedium = typography.labelMedium.copy(fontFamily = font),
        labelSmall = typography.labelSmall.copy(fontFamily = font),
    )
}

private fun resolveFontFamily(
    context: Context,
    appFont: FontOption,
    customFontFile: String,
    activeFontId: String,
): FontFamily {
    when (activeFontId) {
        QuickFontManager.SORA_ID -> {
            return SoraFontFamily
        }

        QuickFontManager.SYSTEM_ID -> {
            return FontFamily.Default
        }

        QuickFontManager.CUSTOM_ID -> {
            val customFont = AppFontManager.loadFontFamily(context, customFontFile)
            return if (customFont != FontFamily.Default) customFont else SoraFontFamily
        }

        else -> {
            if (QuickFontManager.isSupportedId(activeFontId)) {
                val downloaded = QuickFontManager.loadFontFamily(context, activeFontId)
                return if (downloaded != FontFamily.Default) downloaded else SoraFontFamily
            }
        }
    }

    if (activeFontId.isNotEmpty()) return SoraFontFamily

    if (appFont == FontOption.GOOGLE_SANS) {
        val googleSans = QuickFontManager.loadFontFamily(context, QuickFontManager.GOOGLE_SANS_ID)
        return if (googleSans != FontFamily.Default) googleSans else SoraFontFamily
    }

    if (customFontFile.isNotBlank()) {
        val customFont = AppFontManager.loadFontFamily(context, customFontFile)
        if (customFont != FontFamily.Default) return customFont
    }

    return SoraFontFamily
}

/**
 * Resolves the optional dedicated lyrics typeface. Returns `null` when lyrics
 * should follow the active UI font.
 */
@Composable
fun rememberLyricsFontFamily(): FontFamily? {
    val context = LocalContext.current
    val lyricsFontId = Settings.shared.androidLyricsFontId
    val lyricsCustomFontFile = Settings.shared.androidLyricsCustomFontFile
    val font by produceState<FontFamily?>(null, lyricsFontId, lyricsCustomFontFile) {
        value = withContext(Dispatchers.IO) { resolveLyricsFontFamily(context, lyricsFontId, lyricsCustomFontFile) }
    }
    return font
}

private fun resolveLyricsFontFamily(
    context: Context,
    lyricsFontId: String,
    lyricsCustomFontFile: String,
): FontFamily? {
    when (lyricsFontId) {
        "", QuickFontManager.FOLLOW_UI_ID -> return null
        QuickFontManager.SORA_ID -> return SoraFontFamily
        QuickFontManager.SYSTEM_ID -> return FontFamily.Default
        QuickFontManager.CUSTOM_ID -> {
            return AppFontManager.loadFontFamily(context, lyricsCustomFontFile).takeIf { it != FontFamily.Default }
        }
        else -> {
            if (QuickFontManager.isSupportedId(lyricsFontId)) {
                return QuickFontManager.loadFontFamily(context, lyricsFontId).takeIf { it != FontFamily.Default }
            }
            return null
        }
    }
}
