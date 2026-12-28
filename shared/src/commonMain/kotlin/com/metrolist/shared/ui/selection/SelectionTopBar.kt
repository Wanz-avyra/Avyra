@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.selection

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.deselect_all
import com.metrolist.shared.generated.resources.menu
import com.metrolist.shared.generated.resources.n_selected
import com.metrolist.shared.generated.resources.select_all
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.navigationPopupSource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The one selection top bar used by every screen: close (X), "N selected", a select-all
 * checkbox and the three-dots button that opens the screen's selection menu.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionTopBar(
    count: Int,
    allSelected: Boolean,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    moreEnabled: Boolean = count > 0,
    showSelectAll: Boolean = true,
    showClose: Boolean = true,
) {
    val selectedLabel = pluralStringResource(Res.plurals.n_selected, count, count)
    val selectAllChecked = allSelected && count > 0
    val selectAllLabel = stringResource(if (selectAllChecked) Res.string.deselect_all else Res.string.select_all)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showClose) {
            Box(
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        MetrolistIcons.Filled.Close,
                        contentDescription = stringResource(Res.string.cancel),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
        val pillShape = RoundedCornerShape(14.dp)
        Box(modifier = Modifier.weight(1f)) {
            Text(
                text = selectedLabel,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .clip(pillShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f), pillShape)
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        if (showSelectAll) {
            Checkbox(
                modifier =
                    Modifier.semantics(mergeDescendants = true) {
                        contentDescription = selectAllLabel
                    },
                checked = selectAllChecked,
                onCheckedChange = { onSelectAll() },
            )
        }
        Box(
            modifier =
                Modifier
                    .navigationPopupSource()
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(enabled = moreEnabled, role = Role.Button, onClick = onMore),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    MetrolistIcons.Default.MoreVert,
                    contentDescription = stringResource(Res.string.menu),
                    modifier = Modifier.size(22.dp),
                    tint =
                        MaterialTheme.colorScheme.onSurface.copy(
                            alpha = if (moreEnabled) 1f else 0.38f,
                        ),
                )
            }
        }
    }
}
