package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * iOS-style pull-to-refresh affordance: a small glass pill whose spoke spinner fades and
 * slides in with the pull distance, then rests while refreshing. Replaces Material's
 * expressive arc loading indicator at every pull-to-refresh host.
 */
@Composable
fun RefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier,
) {
    val fraction = state.distanceFraction
    if (!isRefreshing && fraction <= 0f) {
        Box(modifier)
        return
    }
    val density = LocalDensity.current
    val appearanceAlpha = if (isRefreshing) 1f else fraction.coerceIn(0f, 1f)
    val slideDp = if (isRefreshing) 8.dp else (fraction.coerceIn(0f, 1f) * 20f).dp
    Box(
        modifier
            .graphicsLayer {
                translationY = with(density) { slideDp.toPx() }
                alpha = appearanceAlpha
            }
            .liquidGlass(shape = RoundedCornerShape(50), tintAlpha = 0.55f)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        IosActivityIndicator(Modifier.size(18.dp))
    }
}
