package com.metrolist.android.ui.screens.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.metrolist.shared.birthday.Birthday
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.obsidianGlassCard
import com.metrolist.shared.ui.theme.Aureon
import java.util.Calendar
import kotlin.math.sin
import com.metrolist.shared.ui.components.GlassButton
import com.metrolist.shared.ui.components.GlassTextButton

private val BirthdayMonthNames =
    listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember",
    )

/** True when today matches the saved birthday (month and day only). */
fun isBirthdayToday(): Boolean {
    val calendar = Calendar.getInstance()
    return Birthday.isOn(
        Settings.shared.birthdayMonthDay,
        calendar.get(Calendar.MONTH) + 1,
        calendar.get(Calendar.DAY_OF_MONTH),
    )
}

/** Saved name, or an empty string when none is set. */
fun birthdayDisplayName(): String = Settings.shared.birthdayName.trim()

/** Days until the next birthday, or -1 when no date is saved. */
fun daysUntilBirthday(): Int {
    val calendar = Calendar.getInstance()
    return Birthday.daysUntil(
        Settings.shared.birthdayMonthDay,
        calendar.get(Calendar.MONTH) + 1,
        calendar.get(Calendar.DAY_OF_MONTH),
    )
}

/** Settings page: pick the birthday month and day, plus an optional name. */
@Composable
fun BirthdaySettingsScreen(onBack: () -> Unit) {
    val savedMonthDay = Settings.shared.birthdayMonthDay
    val initialMonth = savedMonthDay.takeIf { it.length == 5 }?.substring(0, 2)?.toIntOrNull() ?: 1
    val initialDay = savedMonthDay.takeIf { it.length == 5 }?.substring(3, 5)?.toIntOrNull()

    var month by remember { mutableStateOf(initialMonth) }
    var dayText by remember { mutableStateOf(initialDay?.toString() ?: "") }
    var name by remember { mutableStateOf(Settings.shared.birthdayName) }
    var savedNotice by remember { mutableStateOf(false) }
    val encoded = Birthday.encode(month, dayText.toIntOrNull() ?: 0)

    fun save(monthDay: String, newName: String) {
        Settings.shared.birthdayMonthDay = monthDay
        Settings.shared.birthdayName = newName.trim()
        savedNotice = true
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Ucapan ulang tahun muncul di beranda pada hari ulang tahunmu.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text("Bulan", fontWeight = FontWeight.SemiBold)
        BirthdayMonthNames.chunked(4).forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEachIndexed { colIndex, label ->
                    val index = rowIndex * 4 + colIndex + 1
                    val selected = index == month
                    GlassTextButton(
                        onClick = { month = index },
                        modifier = Modifier.weight(1f)) {
                        Text(
                            text = label.take(3),
                            color =
                                if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = dayText,
            onValueChange = { value ->
                dayText = value.filter { it.isDigit() }.take(2)
                savedNotice = false
            },
            label = { Text("Tanggal (1-31)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = dayText.isNotEmpty() && encoded.isEmpty(),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = name,
            onValueChange = {
                name = it.take(40)
                savedNotice = false
            },
            label = { Text("Nama (opsional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassButton(
                onClick = { save(encoded, name) },
                enabled = encoded.isNotEmpty()) {
                Text("Simpan")
            }
            if (savedMonthDay.isNotBlank()) {
                GlassTextButton(
                    onClick = {
                        dayText = ""
                        name = ""
                        save("", "")
                    }) {
                    Text("Hapus tanggal")
                }
            }
        }
        if (savedNotice) {
            Text(
                text = "Tersimpan.",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Spacer(Modifier.height(8.dp))
        GlassTextButton(onClick = onBack) {
            Text("Kembali")
        }
    }
}

/** Confetti dot colours for the birthday banner (emerald, rose, gold, ice). */
private val BirthdayConfettiColors =
    listOf(
        Color(0xFF20CE5E),
        Color(0xFFCB80A9),
        Color(0xFFFFD54F),
        Color(0xFFD5E3E6),
        Color(0xFF9E2C52),
    )

/**
 * Home banner shown on the user's birthday: an obsidian Liquid Glass card with a
 * soft emerald-to-rose glow, floating confetti dots and a celebratory headline.
 */
@Composable
fun BirthdayBanner(name: String) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .obsidianGlassCard(shape = shape, accent = Aureon.Green),
    ) {
        // Soft ambient glow behind the card content.
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Aureon.Green.copy(alpha = 0.16f),
                                Aureon.Rose.copy(alpha = 0.14f),
                            ),
                        ),
                    ),
        )
        // Floating confetti dots (static, zero animation cost).
        Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
            val w = size.width
            val h = size.height
            val dots = 14
            for (i in 0 until dots) {
                val fx = ((i * 0.6180339887f) % 1f)
                val fy = ((i * 0.3819660113f) % 1f)
                val r = (2.2f + (i % 3) * 1.1f) * density
                val alpha = 0.35f + 0.4f * (0.5f + 0.5f * sin(i * 1.7f))
                drawCircle(
                    color = BirthdayConfettiColors[i % BirthdayConfettiColors.size].copy(alpha = alpha),
                    radius = r,
                    center = androidx.compose.ui.geometry.Offset(w * fx, h * fy),
                )
            }
        }
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(Aureon.Green, Aureon.Rose),
                                ),
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "🎂",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Text(
                    text = if (name.isBlank()) "Selamat ulang tahun!" else "Selamat ulang tahun, $name!",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                )
            }
            Text(
                text = "Semoga hari ini penuh lagu favoritmu. Putar playlist spesialmu sekarang!",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFD5E3E6).copy(alpha = 0.85f),
            )
        }
    }
}

/** Small countdown chip shown on Home when the birthday is coming up. */
@Composable
fun BirthdayCountdownChip(days: Int) {
    if (days <= 0) return
    val shape = RoundedCornerShape(50)
    Row(
        modifier =
            Modifier
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .obsidianGlassCard(shape = shape, accent = Aureon.Rose)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(Aureon.Rose),
        )
        Text(
            text = if (days == 1) "Besok ulang tahunmu!" else "$days hari lagi ulang tahunmu",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
        )
    }
}
