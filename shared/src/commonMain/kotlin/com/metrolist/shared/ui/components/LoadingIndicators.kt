/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.loading
import org.jetbrains.compose.resources.stringResource

/**
 * Contained loading affordance in iOS style: a soft circular container with the spoke
 * activity indicator inside, replacing Material's expressive contained indicator.
 */
@Composable
fun ContainedLoadingIndicator(
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Unspecified,
    indicatorColor: Color = Color.Unspecified,
    label: String = stringResource(Res.string.loading),
) {
    val resolvedContainer =
        if (containerColor == Color.Unspecified) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            containerColor
        }
    Box(
        modifier
            .semantics {
                contentDescription = label
                liveRegion = LiveRegionMode.Polite
            }
            .clip(CircleShape)
            .background(resolvedContainer)
            .padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        IosActivityIndicator(color = indicatorColor)
    }
}

@Composable
fun LoadingScreen(
    modifier: Modifier = Modifier,
    label: String = stringResource(Res.string.loading),
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        ContainedLoadingIndicator(label = label)
    }
}
