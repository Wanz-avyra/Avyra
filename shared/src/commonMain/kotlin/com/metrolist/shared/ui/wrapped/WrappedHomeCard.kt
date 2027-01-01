@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.wrapped

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.wrapped_home_body
import com.metrolist.shared.generated.resources.wrapped_home_card_dismissed
import com.metrolist.shared.generated.resources.wrapped_home_title
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.rememberArtworkShapeRotation
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.playback.LocalPlaybackController
import com.metrolist.shared.ui.utils.toPolygonShape
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import com.metrolist.shared.ui.icons.IosTabIcons

internal fun wrappedHomeCardPending(today: LocalDate): Boolean =
    today.month == Month.DECEMBER && Settings.shared.wrappedCardDismissedYear != today.year

/** The Home card runs from December 3 until it is swiped away or the recap is watched to its last chapter. */
internal fun wrappedHomeCardDue(today: LocalDate): Boolean = wrappedHomeCardPending(today) && today.day >= 3

/**
 * A December Home card announcing this year's Metrolist Wrapped. Tapping opens the recap; swiping it away
 * retires it for the year and reports where Wrapped stays available through [onDismissed].
 */
@Composable
fun WrappedHomeCard(
    onClick: () -> Unit,
    onDismissed: (message: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
    var dismissed by remember { mutableStateOf(false) }
    if (dismissed || !wrappedHomeCardDue(today)) return
    val message = stringResource(Res.string.wrapped_home_card_dismissed, today.year.toString())
    val state =
        remember {
            SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold = { it * 0.4f })
        }
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        backgroundContent = {},
        onDismiss = {
            Settings.shared.wrappedCardDismissedYear = today.year
            dismissed = true
            onDismissed(message)
        },
    ) {
        WrappedHomeCardContent(today.year.toString(), onClick)
    }
}

@Composable
private fun WrappedHomeCardContent(
    year: String,
    onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    // Editorial gradient stage: a primary → tertiary sweep with a giant watermark year,
    // a spinning soft-burst medallion in a glass ring and a round CTA chip.
    val gradStart = c.primary
    val gradEnd = c.tertiary
    val content = if (gradStart.luminance() < 0.5f) Color.White else Color(0xFF101014)
    val playback = LocalPlaybackController.current
    val isPlaying by remember(playback) { playback.state.map { it.isPlaying }.distinctUntilChanged() }
        .collectAsState(playback.state.value.isPlaying)
    // Spins like current-song artwork: every step repaints the whole window, so an idle Home stays still.
    val turn = rememberArtworkShapeRotation(spinning = isPlaying, motionEnabled = wrappedMotionEnabled())
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(28.dp),
        color = Color.Transparent,
        contentColor = content,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    val w = size.width
                    val h = size.height
                    drawRect(
                        brush =
                            Brush.linearGradient(
                                0f to gradStart.copy(alpha = 0.94f),
                                0.55f to androidx.compose.ui.graphics.lerp(gradStart, gradEnd, 0.45f).copy(alpha = 0.90f),
                                1f to gradEnd.copy(alpha = 0.88f),
                                start = Offset(0f, h * 0.15f),
                                end = Offset(w, h),
                            ),
                    )
                    // Diagonal light streak sweeping the stage.
                    drawRect(
                        brush =
                            Brush.linearGradient(
                                0f to Color.Transparent,
                                0.45f to Color.Transparent,
                                0.5f to Color.White.copy(alpha = 0.10f),
                                0.55f to Color.Transparent,
                                1f to Color.Transparent,
                                start = Offset(-w * 0.2f, 0f),
                                end = Offset(w * 0.8f, h),
                            ),
                    )
                    // Thin top catch-light.
                    drawLine(
                        brush =
                            Brush.horizontalGradient(
                                0f to Color.Transparent,
                                0.5f to Color.White.copy(alpha = 0.30f),
                                1f to Color.Transparent,
                            ),
                        start = Offset(0f, 1f),
                        end = Offset(w, 1f),
                        strokeWidth = 1f,
                    )
                },
        ) {
            // Giant watermark year bleeding off the right edge.
            Text(
                text = year,
                style =
                    MaterialTheme.typography.displayLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-2).sp,
                    ),
                color = content.copy(alpha = 0.12f),
                maxLines = 1,
                modifier = Modifier.align(Alignment.CenterEnd).offset(x = 26.dp).graphicsLayer { alpha = 0.9f },
            )
            Row(
                Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Medallion: spinning soft-burst inside a glass ring.
                Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(84.dp)
                            .border(1.dp, content.copy(alpha = 0.35f), RoundedCornerShape(50)),
                    )
                    Box(
                        Modifier
                            .size(64.dp)
                            .graphicsLayer { rotationZ = turn.value }
                            .background(content.copy(alpha = 0.18f), MaterialShapes.SoftBurst.toPolygonShape())
                            .border(1.dp, content.copy(alpha = 0.45f), MaterialShapes.SoftBurst.toPolygonShape()),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(year.takeLast(2), color = content, style = wrappedLabelStyle())
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(content.copy(alpha = 0.16f))
                                .border(1.dp, content.copy(alpha = 0.30f), RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            MetrolistIcons.Filled.Star,
                            null,
                            tint = content,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = year,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        stringResource(Res.string.wrapped_home_title, year),
                        style = wrappedTitleStyle(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(stringResource(Res.string.wrapped_home_body), style = MaterialTheme.typography.bodyMedium)
                }
                Box(
                    modifier =
                        Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(50))
                            .background(content.copy(alpha = 0.18f))
                            .border(1.dp, content.copy(alpha = 0.38f), RoundedCornerShape(50)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(IosTabIcons.ChevronRight, null, tint = content)
                }
            }
        }
    }
}
