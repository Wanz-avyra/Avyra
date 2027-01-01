package com.metrolist.shared.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * One row of an iOS inset-grouped list: rows stack into a single continuous card with square
 * corners between rows, rounded corners only on the section's outer edge and a hairline
 * separator inset to the row text. The surface stays opaque like iOS lists — liquid glass is
 * reserved for controls and navigation, not content rows.
 */
@Composable
fun GroupedListItem(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    isCurrent: Boolean = false,
    content: @Composable () -> Unit,
) {
    val corner = 10.dp
    val itemShape =
        RoundedCornerShape(
            topStart = if (index == 0) corner else 0.dp,
            topEnd = if (index == 0) corner else 0.dp,
            bottomStart = if (index == count - 1) corner else 0.dp,
            bottomEnd = if (index == count - 1) corner else 0.dp,
        )

    val colors =
        animateCurrentSongColors(
            isCurrent = isCurrent,
            container = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = itemShape,
        color = colors.container,
        content = {
            Box {
                content()
                if (index < count - 1) {
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(start = 16.dp)
                            .height(0.5.dp)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                    )
                }
            }
        },
    )
}
