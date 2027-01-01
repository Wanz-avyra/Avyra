/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.playback

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.metrolist.android.R
import com.metrolist.android.ui.theme.SoraFontFamily
import com.metrolist.shared.settings.LockScreenLyricsStyle
import com.metrolist.shared.settings.Settings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** A bundled font the lock-screen styles can use for their clock / lyric text. */
data class LockFontOption(
    val id: String,
    val label: String,
)

/**
 * Fonts offered by the lock-screen style customizer. The Google families are bundled as
 * variable fonts in `res/font`; SF Pro is Apple's proprietary face and cannot be bundled,
 * so the system families stand in for it at the end of the list.
 */
object LockFonts {
    val options: List<LockFontOption> =
        listOf(
            LockFontOption("inter", "Inter"),
            LockFontOption("plus_jakarta_sans", "Plus Jakarta Sans"),
            LockFontOption("manrope", "Manrope"),
            LockFontOption("dm_sans", "DM Sans"),
            LockFontOption("montserrat", "Montserrat"),
            LockFontOption("outfit", "Outfit"),
            LockFontOption("rubik", "Rubik"),
            LockFontOption("comfortaa", "Comfortaa"),
            LockFontOption("playfair_display", "Playfair Display"),
            LockFontOption("lora", "Lora"),
            LockFontOption("bebas_neue", "Bebas Neue"),
            LockFontOption("pacifico", "Pacifico"),
            LockFontOption("caveat", "Caveat"),
            LockFontOption("sora", "Sora"),
            LockFontOption("sans", "SansSerif (sistem)"),
            LockFontOption("serif", "Serif (sistem)"),
            LockFontOption("mono", "Monospace (sistem)"),
            LockFontOption("cursive", "Cursive (sistem)"),
        )

    fun label(id: String): String = options.firstOrNull { it.id == id }?.label ?: "Inter"

    fun family(id: String): FontFamily =
        when (id) {
            "sora" -> SoraFontFamily
            "sans" -> FontFamily.SansSerif
            "serif" -> FontFamily.Serif
            "mono" -> FontFamily.Monospace
            "cursive" -> FontFamily.Cursive
            "plus_jakarta_sans" -> plusJakartaSans
            "manrope" -> manrope
            "dm_sans" -> dmSans
            "montserrat" -> montserrat
            "outfit" -> outfit
            "rubik" -> rubik
            "comfortaa" -> comfortaa
            "playfair_display" -> playfairDisplay
            "lora" -> lora
            "bebas_neue" -> bebasNeue
            "pacifico" -> pacifico
            "caveat" -> caveat
            else -> inter
        }

    private fun variable(resId: Int): FontFamily =
        FontFamily(
            Font(resId, FontWeight.Normal, FontStyle.Normal),
            Font(resId, FontWeight.Medium, FontStyle.Normal),
            Font(resId, FontWeight.SemiBold, FontStyle.Normal),
            Font(resId, FontWeight.Bold, FontStyle.Normal),
        )

    private fun single(resId: Int): FontFamily =
        FontFamily(Font(resId, FontWeight.Normal, FontStyle.Normal))

    private val inter by lazy { variable(R.font.inter) }
    private val plusJakartaSans by lazy { variable(R.font.plus_jakarta_sans) }
    private val manrope by lazy { variable(R.font.manrope) }
    private val dmSans by lazy { variable(R.font.dm_sans) }
    private val montserrat by lazy { variable(R.font.montserrat) }
    private val outfit by lazy { variable(R.font.outfit) }
    private val rubik by lazy { variable(R.font.rubik) }
    private val comfortaa by lazy { variable(R.font.comfortaa) }
    private val playfairDisplay by lazy { variable(R.font.playfair_display) }
    private val lora by lazy { variable(R.font.lora) }
    private val bebasNeue by lazy { single(R.font.bebas_neue) }
    private val pacifico by lazy { single(R.font.pacifico) }
    private val caveat by lazy { variable(R.font.caveat) }
}

/** Swatch palette used by the color rows (clock color, background tint). */
object LockStyleColors {
    val swatches: List<String> =
        listOf(
            "C7C7CC",
            "FFD60A",
            "FF9F0A",
            "FF453A",
            "FF375F",
            "BF5AF2",
            "5E5CE6",
            "64D2FF",
            "2DD4BF",
        )

    fun parse(hex: String): Color? =
        hex
            .takeIf { it.length == 6 }
            ?.let { runCatching { Color(0xFF000000L or it.toLong(16)) }.getOrNull() }

    fun toHex(color: Color): String =
        "%02X%02X%02X".format(
            (color.red * 255f).toInt().coerceIn(0, 255),
            (color.green * 255f).toInt().coerceIn(0, 255),
            (color.blue * 255f).toInt().coerceIn(0, 255),
        )
}

/**
 * Per-style lock-screen configuration edited by the "Sesuaikan" sheet: clock font/weight/size/
 * color/alignment, time & date formats, cover shape, background, motion and visibility toggles.
 * Encoded as a single `|`-joined string so it fits one preference.
 */
data class LockStyleConfig(
    val clockFont: String = "inter",
    val clockWeight: Int = 700,
    val clockSizePct: Int = 100,
    val clockColorHex: String = "",
    val clockAlign: Int = 1,
    val timeFormat: Int = 0,
    val leadingZero: Int = 0,
    val showDate: Boolean = true,
    val dateFormat: Int = 0,
    val dateCase: Int = 0,
    val coverShape: Int = 0,
    val backgroundType: Int = 0,
    val backgroundDimPct: Int = 0,
    val backgroundTintHex: String = "",
    val motionFollow: Boolean = true,
    val showLockIcon: Boolean = true,
    val showSongCard: Boolean = true,
) {
    fun encode(): String =
        listOf(
            clockFont,
            clockWeight,
            clockSizePct,
            clockColorHex,
            clockAlign,
            timeFormat,
            leadingZero,
            if (showDate) 1 else 0,
            dateFormat,
            dateCase,
            coverShape,
            backgroundType,
            backgroundDimPct,
            backgroundTintHex,
            if (motionFollow) 1 else 0,
            if (showLockIcon) 1 else 0,
            if (showSongCard) 1 else 0,
        ).joinToString("|")

    companion object {
        fun defaultFor(style: LockScreenLyricsStyle): LockStyleConfig =
            when (style) {
                LockScreenLyricsStyle.RAKSASA,
                LockScreenLyricsStyle.POSTER,
                -> LockStyleConfig(showLockIcon = false)
                LockScreenLyricsStyle.MINIM ->
                    LockStyleConfig(showLockIcon = false, backgroundType = 5, clockWeight = 300)
                LockScreenLyricsStyle.SINEMA -> LockStyleConfig(backgroundType = 5)
                LockScreenLyricsStyle.PIRINGAN -> LockStyleConfig(coverShape = 3)
                else -> LockStyleConfig()
            }

        fun decode(raw: String?): LockStyleConfig {
            val parts = raw?.split("|").orEmpty()
            fun str(index: Int, fallback: String): String = parts.getOrNull(index)?.takeIf { it.isNotBlank() } ?: fallback
            fun int(index: Int, fallback: Int): Int = parts.getOrNull(index)?.toIntOrNull() ?: fallback
            fun bool(index: Int, fallback: Boolean): Boolean =
                when (parts.getOrNull(index)) {
                    "1" -> true
                    "0" -> false
                    else -> fallback
                }
            return LockStyleConfig(
                clockFont = str(0, "inter"),
                clockWeight = int(1, 700),
                clockSizePct = int(2, 100),
                clockColorHex = str(3, ""),
                clockAlign = int(4, 1),
                timeFormat = int(5, 0),
                leadingZero = int(6, 0),
                showDate = bool(7, true),
                dateFormat = int(8, 0),
                dateCase = boolToIntFallback(int(9, 0)),
                coverShape = int(10, 0),
                backgroundType = int(11, 0),
                backgroundDimPct = int(12, 0),
                backgroundTintHex = str(13, ""),
                motionFollow = bool(14, true),
                showLockIcon = bool(15, true),
                showSongCard = bool(16, true),
            )
        }

        private fun boolToIntFallback(value: Int): Int = value.coerceIn(0, 3)
    }
}

fun loadLockStyleConfig(style: LockScreenLyricsStyle): LockStyleConfig {
    val raw = Settings.shared.lockScreenStyleConfigs
    if (raw.isBlank()) return LockStyleConfig.defaultFor(style)
    val entry =
        raw.split(";").firstOrNull { it.startsWith("${style.name}=") }
            ?: return LockStyleConfig.defaultFor(style)
    return LockStyleConfig.decode(entry.substringAfter('='))
}

fun saveLockStyleConfig(
    style: LockScreenLyricsStyle,
    config: LockStyleConfig,
) {
    val entries =
        Settings.shared.lockScreenStyleConfigs
            .split(";")
            .filter { it.isNotBlank() && !it.startsWith("${style.name}=") }
            .toMutableList()
    entries.add("${style.name}=${config.encode()}")
    Settings.shared.lockScreenStyleConfigs = entries.joinToString(";")
}

fun resetLockStyleConfig(style: LockScreenLyricsStyle) {
    val entries =
        Settings.shared.lockScreenStyleConfigs
            .split(";")
            .filter { it.isNotBlank() && !it.startsWith("${style.name}=") }
    Settings.shared.lockScreenStyleConfigs = entries.joinToString(";")
}

/** One element of the freeform custom lock-screen style ("Gaya saya"). */
enum class LockElementType(val label: String) {
    JAM("Jam"),
    TANGGAL("Tanggal"),
    SAMPUL("Sampul"),
    JUDUL("Judul dan artis"),
    LIRIK("Lirik"),
    BERIKUTNYA("Baris berikutnya"),
    ;

    companion object {
        fun fromName(name: String?): LockElementType =
            entries.firstOrNull { it.name == name } ?: JAM
    }
}

/** Width of an element box as a fraction of the lock-screen width. */
fun lockElementWidthFraction(type: LockElementType): Float =
    if (type == LockElementType.SAMPUL) 0.46f else 0.88f

/**
 * A single positioned element. [x]/[y] are the box's top-left corner as fractions of the
 * screen width/height, [alignH]/[alignV] are 0=start, 1=center, 2=end.
 */
data class LockCustomElement(
    val id: String,
    val type: LockElementType,
    val x: Float,
    val y: Float,
    val alignH: Int = 1,
    val alignV: Int = 1,
    val font: String = "inter",
    val weight: Int = 700,
    val sizeScale: Float = 1f,
    val colorHex: String = "",
) {
    fun encode(): String =
        listOf(
            id,
            type.name,
            "%.3f".format(Locale.US, x),
            "%.3f".format(Locale.US, y),
            alignH,
            alignV,
            font,
            weight,
            "%.2f".format(Locale.US, sizeScale),
            colorHex,
        ).joinToString(",")

    companion object {
        fun decode(raw: String): LockCustomElement? {
            val parts = raw.split(",")
            if (parts.size < 4) return null
            return LockCustomElement(
                id = parts[0].ifBlank { "el" },
                type = LockElementType.fromName(parts[1]),
                x = parts.getOrNull(2)?.toFloatOrNull() ?: 0f,
                y = parts.getOrNull(3)?.toFloatOrNull() ?: 0f,
                alignH = parts.getOrNull(4)?.toIntOrNull() ?: 1,
                alignV = parts.getOrNull(5)?.toIntOrNull() ?: 1,
                font = parts.getOrNull(6)?.takeIf { it.isNotBlank() } ?: "inter",
                weight = parts.getOrNull(7)?.toIntOrNull() ?: 700,
                sizeScale = parts.getOrNull(8)?.toFloatOrNull() ?: 1f,
                colorHex = parts.getOrNull(9).orEmpty(),
            )
        }
    }
}

/** The freeform custom style: a background plus the ordered element list. */
data class LockCustomConfig(
    val backgroundType: Int = 0,
    val dimPct: Int = 0,
    val tintHex: String = "",
    val elements: List<LockCustomElement> = defaultElements(),
) {
    fun encode(): String {
        val header = "bg=$backgroundType|dim=$dimPct|tint=$tintHex"
        return if (elements.isEmpty()) header else header + "#" + elements.joinToString(";") { it.encode() }
    }

    companion object {
        fun defaultElements(): List<LockCustomElement> =
            listOf(
                LockCustomElement("el_tanggal", LockElementType.TANGGAL, 0.06f, 0.065f, weight = 500),
                LockCustomElement("el_jam", LockElementType.JAM, 0.06f, 0.105f),
                LockCustomElement("el_sampul", LockElementType.SAMPUL, 0.27f, 0.25f),
                LockCustomElement("el_lirik", LockElementType.LIRIK, 0.06f, 0.535f, weight = 750),
                LockCustomElement(
                    "el_berikutnya",
                    LockElementType.BERIKUTNYA,
                    0.06f,
                    0.695f,
                    weight = 500,
                    sizeScale = 0.72f,
                ),
                LockCustomElement("el_judul", LockElementType.JUDUL, 0.06f, 0.825f, weight = 600),
            )

        fun decode(raw: String?): LockCustomConfig {
            if (raw.isNullOrBlank()) return LockCustomConfig()
            val header = raw.substringBefore("#")
            val elementsRaw = raw.substringAfter("#", "")
            fun headerInt(key: String, fallback: Int): Int =
                header.split("|").firstOrNull { it.startsWith("$key=") }?.substringAfter('=')?.toIntOrNull() ?: fallback
            val elements =
                if (elementsRaw.isBlank()) {
                    defaultElements()
                } else {
                    elementsRaw.split(";").mapNotNull { LockCustomElement.decode(it) }
                        .ifEmpty { defaultElements() }
                }
            return LockCustomConfig(
                backgroundType = headerInt("bg", 0),
                dimPct = headerInt("dim", 0),
                tintHex = header.split("|").firstOrNull { it.startsWith("tint=") }?.substringAfter('=').orEmpty(),
                elements = elements,
            )
        }
    }
}

fun loadLockCustomConfig(): LockCustomConfig = LockCustomConfig.decode(Settings.shared.lockScreenCustom)

fun saveLockCustomConfig(config: LockCustomConfig) {
    Settings.shared.lockScreenCustom = config.encode()
}

/** Background choices shared by the Sesuaikan sheet, the editor Latar tab and the renderer. */
val lockBackgroundLabels: List<String> =
    listOf("Sampul buram", "Sampul", "Gradasi", "Warna polos", "Dua warna", "Hitam")

val lockCoverShapeLabels: List<String> =
    listOf("Sudut halus", "Persegi", "Sudut besar", "Lingkaran")

/** Formats the lock-screen clock from a config (follow-phone / 12h / 24h, leading-zero rule). */
fun formatLockTime(
    nowMs: Long,
    config: LockStyleConfig,
    is24HourSystem: Boolean,
): String {
    val calendar = Calendar.getInstance()
    calendar.timeInMillis = nowMs
    val use24Hour =
        when (config.timeFormat) {
            1 -> false
            2 -> true
            else -> is24HourSystem
        }
    val minute = calendar.get(Calendar.MINUTE).toString().padStart(2, '0')
    return if (use24Hour) {
        val hour24 = calendar.get(Calendar.HOUR_OF_DAY)
        val hourText =
            when (config.leadingZero) {
                1 -> hour24.toString().padStart(2, '0')
                2 -> hour24.toString()
                else -> hour24.toString().padStart(2, '0')
            }
        "$hourText.$minute"
    } else {
        val hour12 = calendar.get(Calendar.HOUR) % 12
        val hourValue = if (hour12 == 0) 12 else hour12
        val hourText =
            when (config.leadingZero) {
                1 -> hourValue.toString().padStart(2, '0')
                2 -> hourValue.toString()
                else -> hourValue.toString()
            }
        val suffix = if (calendar.get(Calendar.AM_PM) == Calendar.AM) "AM" else "PM"
        "$hourText.$minute $suffix"
    }
}

/** Formats the lock-screen date ("Jumat, 1 Januari" by default) with case rules applied. */
fun formatLockDate(
    nowMs: Long,
    config: LockStyleConfig,
): String {
    val pattern =
        when (config.dateFormat) {
            2 -> "EEE, d MMM"
            3 -> "d/M/yyyy"
            else -> "EEEE, d MMMM"
        }
    val base =
        SimpleDateFormat(pattern, Locale.getDefault()).format(Date(nowMs))
    return when (config.dateCase) {
        1 -> base.uppercase(Locale.getDefault())
        2 -> base.lowercase(Locale.getDefault())
        3 ->
            base.split(" ").joinToString(" ") { word ->
                word.replaceFirstChar { it.titlecase(Locale.getDefault()) }
            }
        else -> base
    }
}
