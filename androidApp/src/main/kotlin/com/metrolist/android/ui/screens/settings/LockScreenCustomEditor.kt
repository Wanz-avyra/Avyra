/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.playback.LockCustomConfig
import com.metrolist.android.playback.LockCustomElement
import com.metrolist.android.playback.LockElementType
import com.metrolist.android.playback.LockFonts
import com.metrolist.android.playback.LockStyleColors
import com.metrolist.android.playback.lockBackgroundLabels
import com.metrolist.android.playback.lockCoverShapeLabels
import com.metrolist.android.playback.lockElementWidthFraction
import com.metrolist.android.playback.loadLockCustomConfig
import com.metrolist.android.playback.loadLockStyleConfig
import com.metrolist.android.playback.saveLockCustomConfig
import com.metrolist.android.playback.saveLockStyleConfig
import com.metrolist.android.playback.CustomLockStyleContent
import com.metrolist.shared.settings.LockScreenLyricsStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.SegmentedToggle
import com.metrolist.shared.ui.icons.MetrolistIcons

private data class LockEditorSnapshot(
    val elements: List<LockCustomElement>,
    val backgroundType: Int,
    val dimPct: Int,
    val tintHex: String,
)

private fun Modifier.lockDashedBorder(
    color: Color,
    width: Dp,
): Modifier =
    drawBehind {
        drawRoundRect(
            color = color,
            style =
                Stroke(
                    width = width.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
                ),
            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
        )
    }

private fun lockElementEstimateHeight(
    element: LockCustomElement,
    widthDp: Float,
    uiScale: Float,
): Float =
    when (element.type) {
        LockElementType.SAMPUL -> widthDp
        LockElementType.JAM -> 92f * element.sizeScale * uiScale
        LockElementType.TANGGAL -> 30f * element.sizeScale * uiScale
        LockElementType.JUDUL -> 58f * element.sizeScale * uiScale
        LockElementType.LIRIK -> 96f * element.sizeScale * uiScale
        LockElementType.BERIKUTNYA -> 66f * element.sizeScale * uiScale
    }

private fun lockDefaultElement(
    type: LockElementType,
    index: Int,
): LockCustomElement {
    val id = "el_${type.name.lowercase()}_${System.currentTimeMillis().toString(36)}_$index"
    return when (type) {
        LockElementType.JAM -> LockCustomElement(id, type, 0.06f, 0.30f)
        LockElementType.TANGGAL -> LockCustomElement(id, type, 0.06f, 0.24f, weight = 500)
        LockElementType.SAMPUL -> LockCustomElement(id, type, 0.27f, 0.30f)
        LockElementType.JUDUL -> LockCustomElement(id, type, 0.06f, 0.80f, weight = 600)
        LockElementType.LIRIK -> LockCustomElement(id, type, 0.06f, 0.55f, weight = 750)
        LockElementType.BERIKUTNYA ->
            LockCustomElement(id, type, 0.06f, 0.66f, weight = 500, sizeScale = 0.72f)
    }
}

/**
 * The freeform "Gaya saya" editor: live phone preview with dashed element boxes, element
 * chips, add-element list, and Elemen / Latar / Gaya panels with undo & redo history.
 */
@Composable
fun LockScreenCustomEditorScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val previewData = rememberLockPreviewData()
    val previewClock =
        rememberLockPreviewClock(followPlayerPosition = previewData.lines !== sampleLockLines)
    val calls = rememberLockPreviewCallbacks(previewClock, previewData.durationMs)
    val is24HourSystem = remember { android.text.format.DateFormat.is24HourFormat(context) }

    val initial = remember { loadLockCustomConfig() }
    var elements by remember { mutableStateOf(initial.elements) }
    var backgroundType by remember { mutableIntStateOf(initial.backgroundType) }
    var dimPct by remember { mutableIntStateOf(initial.dimPct) }
    var tintHex by remember { mutableStateOf(initial.tintHex) }
    var coverShape by remember { mutableIntStateOf(loadLockStyleConfig(LockScreenLyricsStyle.CUSTOM).coverShape) }
    var selectedId by
        remember {
            mutableStateOf(
                (elements.firstOrNull { it.type == LockElementType.JAM } ?: elements.firstOrNull())?.id,
            )
        }
    var tab by remember { mutableIntStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }
    var largeStep by remember { mutableStateOf(false) }
    var undoStack by remember { mutableStateOf<List<LockEditorSnapshot>>(emptyList()) }
    var redoStack by remember { mutableStateOf<List<LockEditorSnapshot>>(emptyList()) }
    var fontTargetId by remember { mutableStateOf<String?>(null) }

    fun snapshot() = LockEditorSnapshot(elements, backgroundType, dimPct, tintHex)

    fun pushUndo() {
        undoStack = undoStack + snapshot()
        redoStack = emptyList()
    }

    fun applySnapshot(snap: LockEditorSnapshot) {
        elements = snap.elements
        backgroundType = snap.backgroundType
        dimPct = snap.dimPct
        tintHex = snap.tintHex
        if (elements.none { it.id == selectedId }) {
            selectedId = elements.firstOrNull()?.id
        }
    }

    fun mutateElement(
        id: String,
        transform: (LockCustomElement) -> LockCustomElement,
    ) {
        pushUndo()
        elements = elements.map { element -> if (element.id == id) transform(element) else element }
    }

    val selected = elements.firstOrNull { it.id == selectedId }

    if (fontTargetId != null && selected != null) {
        LockFontPickerScreen(
            title =
                when (selected.type) {
                    LockElementType.JAM -> "Huruf jam"
                    LockElementType.TANGGAL -> "Huruf tanggal"
                    else -> "Huruf"
                },
            backLabel = "Gaya",
            currentId = selected.font,
            onBack = { fontTargetId = null },
            onPick = { fontId ->
                mutateElement(fontTargetId!!) { it.copy(font = fontId) }
                fontTargetId = null
            },
        )
        return
    }

    val activeIndex = lockPreviewActiveIndex(previewData.lines, previewClock)
    val transition = rememberLockPreviewTransition(activeIndex)
    val previewConfig =
        remember(coverShape) {
            loadLockStyleConfig(LockScreenLyricsStyle.CUSTOM).copy(coverShape = coverShape)
        }
    val previewState =
        previewData.toLockStyleState(
            style = LockScreenLyricsStyle.CUSTOM,
            config = previewConfig,
            custom = LockCustomConfig(backgroundType, dimPct, tintHex, elements),
            previewClock = previewClock,
            transition = transition,
            activeIndex = activeIndex,
            is24HourSystem = is24HourSystem,
        )

    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black).padding(bottom = 104.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LockActionPill(text = "Batal") { onBack() }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "Gaya saya",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.weight(1f))
            LockActionPill(text = "Simpan") {
                saveLockCustomConfig(LockCustomConfig(backgroundType, dimPct, tintHex, elements))
                saveLockStyleConfig(
                    LockScreenLyricsStyle.CUSTOM,
                    loadLockStyleConfig(LockScreenLyricsStyle.CUSTOM).copy(coverShape = coverShape),
                )
                Settings.shared.lockScreenStyle = LockScreenLyricsStyle.CUSTOM.name
                onSaved()
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LockActionPill(
                text = "Urungkan",
                enabled = undoStack.isNotEmpty(),
            ) {
                val snap = undoStack.lastOrNull() ?: return@LockActionPill
                redoStack = redoStack + snapshot()
                undoStack = undoStack.dropLast(1)
                applySnapshot(snap)
            }
            LockActionPill(
                text = "Ulangi",
                enabled = redoStack.isNotEmpty(),
            ) {
                val snap = redoStack.lastOrNull() ?: return@LockActionPill
                undoStack = undoStack + snapshot()
                redoStack = redoStack.dropLast(1)
                applySnapshot(snap)
            }
            LockActionPill(text = "Atur ulang") {
                pushUndo()
                elements = LockCustomConfig.defaultElements()
                backgroundType = 0
                dimPct = 0
                tintHex = ""
                selectedId = elements.firstOrNull { it.type == LockElementType.JAM }?.id
            }
        }
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val density = LocalDensity.current
                val phoneWidth = minOf(maxWidth, maxHeight * 0.475f)
                val phoneHeight = phoneWidth / 0.475f
                val uiScale = phoneWidth.value / 360f
                Box(
                    modifier =
                        Modifier
                            .size(phoneWidth, phoneHeight)
                            .clip(RoundedCornerShape(30.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(30.dp)),
                ) {
                    CustomLockStyleContent(
                        state = previewState,
                        callbacks = calls,
                        modifier = Modifier.fillMaxSize(),
                        uiScale = uiScale,
                        interactive = false,
                    )
                    elements.forEach { element ->
                        val elementWidth = phoneWidth * lockElementWidthFraction(element.type)
                        val elementHeight =
                            with(density) {
                                lockElementEstimateHeight(element, elementWidth.value, uiScale).dp
                            }
                        val isSelected = element.id == selectedId
                        Box(
                            modifier =
                                Modifier
                                    .offset(x = phoneWidth * element.x, y = phoneHeight * element.y)
                                    .size(elementWidth, elementHeight)
                                    .lockDashedBorder(
                                        color =
                                            if (isSelected) {
                                                Color.White.copy(alpha = 0.95f)
                                            } else {
                                                Color.White.copy(alpha = 0.35f)
                                            },
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                    ).clickable { selectedId = element.id },
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val labelCounts = elements.groupingBy { it.type }.eachCount()
                val seenTypes = mutableSetOf<LockElementType>()
                elements.forEach { element ->
                    val duplicateIndex =
                        if (labelCounts[element.type] ?: 0 > 1) {
                            seenTypes.add(element.type)
                            seenTypes.count { it == element.type }
                        } else {
                            0
                        }
                    val chipLabel =
                        if (duplicateIndex > 1) {
                            "${element.type.label} $duplicateIndex"
                        } else {
                            element.type.label
                        }
                    LockActionPill(
                        text = chipLabel,
                        selected = element.id == selectedId,
                    ) {
                        selectedId = element.id
                    }
                }
                if (showAdd) {
                    LockActionPill(text = "Kembali") { showAdd = false }
                } else {
                    LockActionPill(text = "Tambah elemen") {
                        showAdd = true
                        tab = 0
                    }
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
            SegmentedToggle(
                selectedIndex = tab,
                labels = listOf("Elemen", "Latar", "Gaya"),
                onSelected = { index ->
                    tab = index
                    if (index != 0) showAdd = false
                },
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth().height(322.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            if (showAdd) {
                LockSectionCard {
                    LockElementType.entries.forEachIndexed { index, type ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        pushUndo()
                                        val newElement = lockDefaultElement(type, elements.size)
                                        elements = elements + newElement
                                        selectedId = newElement.id
                                        showAdd = false
                                    }.padding(vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = type.label,
                                color = Color.White,
                                fontSize = 16.sp,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = MetrolistIcons.Filled.Add,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        if (index < LockElementType.entries.lastIndex) {
                            HorizontalDivider(color = Color.White.copy(alpha = 0.07f), thickness = 1.dp)
                        }
                    }
                }
            } else {
                when (tab) {
                    0 -> {
                        Column(
                            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        ) {
                            if (selected == null) {
                                Text(
                                    text = "Pilih elemen di pratinjau untuk mengubahnya.",
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 15.sp,
                                )
                            } else {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    LockActionPill(text = "Maju") {
                                        val index = elements.indexOfFirst { it.id == selected.id }
                                        if (index in 0 until elements.lastIndex) {
                                            pushUndo()
                                            elements =
                                                elements.toMutableList().apply {
                                                    val item = removeAt(index)
                                                    add(index + 1, item)
                                                }
                                        }
                                    }
                                    LockActionPill(text = "Mundur") {
                                        val index = elements.indexOfFirst { it.id == selected.id }
                                        if (index > 0) {
                                            pushUndo()
                                            elements =
                                                elements.toMutableList().apply {
                                                    val item = removeAt(index)
                                                    add(index - 1, item)
                                                }
                                        }
                                    }
                                    LockActionPill(text = "Gandakan") {
                                        pushUndo()
                                        val copy =
                                            selected.copy(
                                                id =
                                                    "el_${selected.type.name.lowercase()}_" +
                                                        System.currentTimeMillis().toString(36),
                                                x = (selected.x + 0.04f).coerceIn(0f, 0.9f),
                                                y = (selected.y + 0.03f).coerceIn(0f, 0.95f),
                                            )
                                        elements = elements + copy
                                        selectedId = copy.id
                                    }
                                    LockActionPill(
                                        text = "Hapus",
                                        textColor = Color(0xFFFF453A),
                                    ) {
                                        pushUndo()
                                        val index = elements.indexOfFirst { it.id == selected.id }
                                        elements = elements.filter { it.id != selected.id }
                                        selectedId =
                                            elements.getOrNull(index)?.id
                                                ?: elements.lastOrNull()?.id
                                    }
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "Letak",
                                    color = Color.White.copy(alpha = 0.55f),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                LockSectionCard {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        LockNudgeButton(
                                            icon = MetrolistIcons.Filled.ChevronLeft,
                                            onClick = {
                                                mutateElement(selected.id) { element ->
                                                    element.copy(
                                                        x =
                                                            (element.x - if (largeStep) 0.05f else 0.012f)
                                                                .coerceIn(0f, 0.95f),
                                                    )
                                                }
                                            },
                                        )
                                        LockNudgeButton(
                                            icon = MetrolistIcons.Filled.ChevronRight,
                                            onClick = {
                                                mutateElement(selected.id) { element ->
                                                    element.copy(
                                                        x =
                                                            (element.x + if (largeStep) 0.05f else 0.012f)
                                                                .coerceIn(0f, 0.95f),
                                                    )
                                                }
                                            },
                                        )
                                        LockNudgeButton(
                                            icon = MetrolistIcons.Outlined.KeyboardArrowUp,
                                            onClick = {
                                                mutateElement(selected.id) { element ->
                                                    element.copy(
                                                        y =
                                                            (element.y - if (largeStep) 0.05f else 0.012f)
                                                                .coerceIn(0f, 0.95f),
                                                    )
                                                }
                                            },
                                        )
                                        LockNudgeButton(
                                            icon = MetrolistIcons.Outlined.KeyboardArrowDown,
                                            onClick = {
                                                mutateElement(selected.id) { element ->
                                                    element.copy(
                                                        y =
                                                            (element.y + if (largeStep) 0.05f else 0.012f)
                                                                .coerceIn(0f, 0.95f),
                                                    )
                                                }
                                            },
                                        )
                                    }
                                    LockCardDivider()
                                    LockSwitchRow(
                                        label = "Langkah besar",
                                        checked = largeStep,
                                        onCheckedChange = { largeStep = it },
                                    )
                                    LockCardDivider()
                                    Text(text = "Rata", color = Color.White, fontSize = 16.sp)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    SegmentedToggle(
                                        selectedIndex = selected.alignH.coerceIn(0, 2),
                                        labels = listOf("Awal", "Tengah", "Akhir"),
                                        onSelected = { index ->
                                            mutateElement(selected.id) { element ->
                                                val snappedX =
                                                    if (element.type == LockElementType.SAMPUL) {
                                                        when (index) {
                                                            0 -> 0.02f
                                                            2 -> 0.52f
                                                            else -> 0.27f
                                                        }
                                                    } else {
                                                        element.x
                                                    }
                                                element.copy(alignH = index, x = snappedX)
                                            }
                                        },
                                    )
                                    LockCardDivider()
                                    Text(text = "Letak vertikal", color = Color.White, fontSize = 16.sp)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    SegmentedToggle(
                                        selectedIndex = selected.alignV.coerceIn(0, 2),
                                        labels = listOf("Atas", "Tengah", "Bawah"),
                                        onSelected = { index ->
                                            mutateElement(selected.id) { element ->
                                                val snappedY =
                                                    when (index) {
                                                        0 -> 0.04f
                                                        2 -> if (element.type == LockElementType.SAMPUL) 0.74f else 0.84f
                                                        else -> 0.44f
                                                    }
                                                element.copy(alignV = index, y = snappedY)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                    1 -> {
                        Column(
                            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        ) {
                            LockSectionCard {
                                lockBackgroundLabels.forEachIndexed { index, label ->
                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    pushUndo()
                                                    backgroundType = index
                                                }.padding(vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = label,
                                            color =
                                                if (index == backgroundType) {
                                                    Color.White
                                                } else {
                                                    Color.White.copy(alpha = 0.8f)
                                                },
                                            fontSize = 16.sp,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (index == backgroundType) {
                                            Icon(
                                                imageVector = MetrolistIcons.Filled.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                    if (index < lockBackgroundLabels.lastIndex) {
                                        HorizontalDivider(color = Color.White.copy(alpha = 0.07f), thickness = 1.dp)
                                    }
                                }
                                LockCardDivider()
                                LockSliderRow(
                                    label = "Redupkan latar",
                                    valueText = "$dimPct %",
                                    value = dimPct.toFloat(),
                                    valueRange = 0f..90f,
                                    onValueChange = { value ->
                                        dimPct = value.toInt().coerceIn(0, 90)
                                    },
                                )
                                LockColorRow(
                                    label = "Nuansa warna latar",
                                    selectedHex = tintHex,
                                    firstIsNone = true,
                                    onSelect = { hex ->
                                        pushUndo()
                                        tintHex = hex
                                    },
                                )
                            }
                        }
                    }
                    else -> {
                        Column(
                            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        ) {
                            if (selected == null) {
                                Text(
                                    text = "Pilih elemen di pratinjau untuk mengubah gayanya.",
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 15.sp,
                                )
                            } else if (selected.type == LockElementType.SAMPUL) {
                                LockSectionCard(title = "Sampul") {
                                    Text(text = "Bentuk sampul", color = Color.White, fontSize = 16.sp)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    SegmentedToggle(
                                        selectedIndex = coverShape.coerceIn(0, 3),
                                        labels = lockCoverShapeLabels,
                                        onSelected = { index ->
                                            pushUndo()
                                            coverShape = index
                                        },
                                    )
                                }
                            } else {
                                LockSectionCard(title = selected.type.label) {
                                    LockSettingRow(
                                        label =
                                            when (selected.type) {
                                                LockElementType.JAM -> "Huruf jam"
                                                LockElementType.TANGGAL -> "Huruf tanggal"
                                                else -> "Huruf"
                                            },
                                        value = LockFonts.label(selected.font),
                                        onClick = { fontTargetId = selected.id },
                                    )
                                    LockCardDivider()
                                    LockSliderRow(
                                        label =
                                            if (selected.type == LockElementType.JAM) {
                                                "Ketebalan jam"
                                            } else {
                                                "Ketebalan"
                                            },
                                        valueText = selected.weight.toString(),
                                        value = selected.weight.toFloat(),
                                        valueRange = 100f..900f,
                                        steps = 7,
                                        onValueChange = { value ->
                                            elements =
                                                elements.map { element ->
                                                    if (element.id == selected.id) {
                                                        element.copy(weight = value.toInt().coerceIn(100, 900))
                                                    } else {
                                                        element
                                                    }
                                                }
                                        },
                                    )
                                    LockSliderRow(
                                        label = "Ukuran",
                                        valueText = "${(selected.sizeScale * 100).toInt()} %",
                                        value = selected.sizeScale * 100f,
                                        valueRange = 50f..200f,
                                        onValueChange = { value ->
                                            elements =
                                                elements.map { element ->
                                                    if (element.id == selected.id) {
                                                        element.copy(sizeScale = (value / 100f).coerceIn(0.5f, 2f))
                                                    } else {
                                                        element
                                                    }
                                                }
                                        },
                                    )
                                    LockColorRow(
                                        label = "Warna",
                                        selectedHex = selected.colorHex,
                                        onSelect = { hex ->
                                            mutateElement(selected.id) { it.copy(colorHex = hex) }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LockNudgeButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.06f))
                .border(1.dp, Color.White.copy(alpha = 0.09f), CircleShape)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.dp),
        )
    }
}
