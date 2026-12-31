package com.metrolist.android.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.metrolist.shared.birthday.Birthday
import com.metrolist.shared.settings.Settings
import java.util.Calendar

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
                    TextButton(
                        onClick = { month = index },
                        modifier = Modifier.weight(1f),
                    ) {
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
            Button(
                onClick = { save(encoded, name) },
                enabled = encoded.isNotEmpty(),
            ) {
                Text("Simpan")
            }
            if (savedMonthDay.isNotBlank()) {
                TextButton(
                    onClick = {
                        dayText = ""
                        name = ""
                        save("", "")
                    },
                ) {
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
        TextButton(onClick = onBack) {
            Text("Kembali")
        }
    }
}

/** Home banner shown on the user's birthday. */
@Composable
fun BirthdayBanner(name: String) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .background(
                    MaterialTheme.colorScheme.primaryContainer,
                    RoundedCornerShape(20.dp),
                ).padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = if (name.isBlank()) "Selamat ulang tahun!" else "Selamat ulang tahun, $name!",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        Text(
            text = "Semoga hari ini penuh lagu favoritmu.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}
