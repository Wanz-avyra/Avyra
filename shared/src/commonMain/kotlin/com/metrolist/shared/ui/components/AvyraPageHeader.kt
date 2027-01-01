package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The one page header used across the app: an iOS-style large bold title (34sp) with an
 * optional muted subtitle and trailing actions, aligned to the start edge. Shared by
 * Search, Library, Downloads and every top-level page so the whole app reads as one family.
 */
@Composable
fun AvyraPageHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    topPadding: Dp = 12.dp,
    trailing: @Composable (() -> Unit)? = null,
    /** 0 = expanded 34sp large title, 1 = collapsed 20sp title while the page scrolls under it. */
    collapseProgress: Float = 0f,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = topPadding, bottom = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            val progress = collapseProgress.coerceIn(0f, 1f)
            Text(
                text = title,
                style =
                    MaterialTheme.typography.headlineMedium.copy(
                        fontSize = (34f + (20f - 34f) * progress).sp,
                    ),
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank() && progress < 0.98f) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 1f - progress),
                )
            }
        }
        trailing?.invoke()
    }
}
