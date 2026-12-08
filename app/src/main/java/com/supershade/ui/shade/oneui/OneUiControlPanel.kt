package com.supershade.ui.shade.oneui

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Speaker
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.supershade.domain.audio.AudioRepository
import com.supershade.domain.tile.CANONICAL_TILES
import com.supershade.domain.tile.TileDefinition
import com.supershade.domain.tile.canonicalTileId
import com.supershade.domain.tile.humanizeTileLabel
import com.supershade.haptics.LocalSuperHaptics
import com.supershade.haptics.SuperHaptics
import com.supershade.plus.MediaOutputPanel
import com.supershade.plus.PlusSettings
import com.supershade.settings.DeviceControlMode
import com.supershade.ui.shade.tileIcon
import kotlin.math.roundToInt

// ====================================================================================
// One UI 8.5 control panel (the quick panel page), built to match the reference:
//   [ Wi-Fi ][ Bluetooth ]            wide pills, round toggle + name + subtitle
//   ( 4 x 2 round tiles in a container, page bar underneath )
//   [ brightness slider ] (dark)       light pill sliders, each with a round button
//   [ volume slider ]     (sound)
//   [ media bar / media card ]
//   [ Modes ][ Privacy display ]       wide tiles
//   [ Device control ] (media output)
// A "vertical sliders" layout (tall sliders on the left, wide pills on the right) is selectable.
// ====================================================================================

private const val GRID_COLUMNS = 4
private const val GRID_PAGE_SIZE = 8
private val CircleSize = 48.dp
private val RowGap = 14.dp
private val EditRowPitch = 84.dp
private val PanelGap = 10.dp
private val ControlHeight = 60.dp

/** Tiles with long names that read better as wide pills than as icon-only circles. */
private val WideBottomIds = setOf(
    "modes", "qr_code_scanner", "smartthings", "controls", "wallet", "screenprivacy",
    "secure_folder", "quick_share", "smart_view", "link_to_windows", "music_share",
    "voicenote", "notes", "hearing_devices", "font_scaling",
)
private val TopOrderHorizontal = listOf("wifi", "bt")
private val TopOrderVertical = listOf("wifi", "cell", "bt", "flashlight")

private fun TileDefinition.idKey(): String = canonicalTileId(id).lowercase()

private class PanelParts(
    val wideTop: List<TileDefinition>,
    val moon: TileDefinition?,
    val sound: TileDefinition?,
    val grid: List<TileDefinition>,
    val wideBottom: List<TileDefinition>,
)

private fun partition(
    tiles: List<TileDefinition>,
    order: List<String>,
    maxTop: Int,
    wide: Set<String>,
    compact: Set<String>,
): PanelParts {
    val top = tiles
        .filter { it.idKey() in order }
        .distinctBy { it.idKey() }
        .sortedBy { order.indexOf(it.idKey()) }
        .take(maxTop)
    val moon = tiles.firstOrNull { it.idKey() == "dark" }
    val sound = tiles.firstOrNull { it.idKey() == "mute" }
    val used = HashSet<String>()
    top.forEach { used.add(it.id) }
    moon?.let { used.add(it.id) }
    sound?.let { used.add(it.id) }
    val rest = tiles.filter { it.id !in used }
    // A tile is a wide pill when the user made it one, or when it has a long name and the user didn't shrink it.
    fun isWide(t: TileDefinition) = t.id in wide || (t.idKey() in WideBottomIds && t.id !in compact)
    return PanelParts(
        wideTop = top,
        moon = moon,
        sound = sound,
        grid = rest.filter { !isWide(it) },
        wideBottom = rest.filter { isWide(it) },
    )
}

// ------------------------------------------------------------------------------------
// The panel
// ------------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OneUiControlPanel(
    tiles: List<TileDefinition>,
    brightness: Int,
    onBrightnessChange: (Int) -> Unit,
    isEditing: Boolean,
    verticalSliders: Boolean,
    compact: Boolean,
    deviceControlMode: DeviceControlMode,
    hasMedia: Boolean,
    mediaContent: @Composable () -> Unit,
    onTileClick: (TileDefinition) -> Unit,
    onTileLongClick: (TileDefinition) -> Unit,
    onMoveTile: (Int, Int) -> Unit,
    onRemoveTile: (String) -> Unit,
    onAddTile: (String) -> Unit,
    onResetTiles: () -> Unit,
    onOpenVolumeMixer: () -> Unit,
    onChangeDeviceControlMode: (DeviceControlMode) -> Unit,
    onDismissShade: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val haptics = LocalSuperHaptics.current ?: remember(ctx) { SuperHaptics(ctx) }
    val t = oneUiTokens()
    val useVertical = verticalSliders && !compact && !isEditing
    // The user's layout: tiles made wide or compact, and sections switched off (edit mode).
    var wideSet by remember { mutableStateOf(PlusSettings.oneUiStringSet(ctx, "oneui_wide_tiles")) }
    var compactSet by remember { mutableStateOf(PlusSettings.oneUiStringSet(ctx, "oneui_compact_tiles")) }
    var hidden by remember { mutableStateOf(PlusSettings.oneUiStringSet(ctx, "oneui_hidden_sections")) }
    fun toggleSize(tile: TileDefinition, currentlyWide: Boolean) {
        if (currentlyWide) {
            wideSet = wideSet - tile.id
            compactSet = compactSet + tile.id
        } else {
            compactSet = compactSet - tile.id
            wideSet = wideSet + tile.id
        }
        PlusSettings.putOneUiStringSet(ctx, "oneui_wide_tiles", wideSet)
        PlusSettings.putOneUiStringSet(ctx, "oneui_compact_tiles", compactSet)
    }
    fun toggleSection(name: String) {
        hidden = if (name in hidden) hidden - name else hidden + name
        PlusSettings.putOneUiStringSet(ctx, "oneui_hidden_sections", hidden)
    }
    val showBrightness = "brightness" !in hidden
    val showVolume = "volume" !in hidden
    val showMedia = "media" !in hidden
    val parts = remember(tiles, useVertical, wideSet, compactSet) {
        partition(
            tiles,
            if (useVertical) TopOrderVertical else TopOrderHorizontal,
            if (useVertical) 4 else 2,
            wideSet,
            compactSet,
        )
    }
    var showAdd by remember { mutableStateOf(false) }
    LaunchedEffect(isEditing) { if (!isEditing) showAdd = false }

    val showDeviceRow = when (deviceControlMode) {
        DeviceControlMode.DONT_SHOW -> false
        DeviceControlMode.SHOW_WHEN_EXPANDED -> !compact
        else -> true
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .animateContentSize(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)),
        verticalArrangement = Arrangement.spacedBy(PanelGap),
    ) {
        if (isEditing) {
            Text(
                text = "Touch and hold to change order.",
                color = t.ink,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 6.dp),
            )
        }

        if (useVertical) {
            VerticalTop(
                parts = parts,
                brightness = brightness,
                onBrightnessChange = onBrightnessChange,
                onTileClick = onTileClick,
                onTileLongClick = onTileLongClick,
                onOpenVolumeMixer = onOpenVolumeMixer,
                onDismissShade = onDismissShade,
            )
        } else if (parts.wideTop.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PanelGap)) {
                parts.wideTop.forEach { tile ->
                    key(tile.id) {
                        OneUiWideTile(
                            tile = tile,
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp),
                            onToggle = { onTileClick(tile) },
                            onOpen = { onTileLongClick(tile) },
                        )
                    }
                }
                if (parts.wideTop.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        if (!compact) {
            TileGridCard(
                grid = parts.grid,
                master = tiles,
                isEditing = isEditing,
                onTileClick = onTileClick,
                onTileLongClick = onTileLongClick,
                onMoveTile = onMoveTile,
                onRemoveTile = onRemoveTile,
                onToggleSize = { toggleSize(it, false) },
                haptics = haptics,
            )
        }

        if (!useVertical && showBrightness) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PanelGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrightnessControl(
                    brightness = brightness,
                    onChange = onBrightnessChange,
                    vertical = false,
                    onDismissShade = onDismissShade,
                    modifier = Modifier.weight(1f),
                )
                if (!compact) {
                    parts.moon?.let { moon ->
                        OneUiCircleTile(
                            tile = moon,
                            size = ControlHeight,
                            iconSize = 26.dp,
                            onClick = { onTileClick(moon) },
                            onLongClick = { onTileLongClick(moon) },
                        )
                    }
                }
            }
        }

        if (!compact) {
            if (!useVertical && showVolume) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(PanelGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VolumeControl(
                        vertical = false,
                        onOpenMixer = onOpenVolumeMixer,
                        modifier = Modifier.weight(1f),
                    )
                    parts.sound?.let { sound ->
                        OneUiCircleTile(
                            tile = sound,
                            size = ControlHeight,
                            iconSize = 26.dp,
                            onClick = { onTileClick(sound) },
                            onLongClick = { onTileLongClick(sound) },
                        )
                    }
                }
            }

            if (showMedia) {
                if (hasMedia) mediaContent() else PlayMusicBar(onDismissShade)
            }

            parts.wideBottom.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PanelGap)) {
                    row.forEach { tile ->
                        key(tile.id) {
                            Box(Modifier.weight(1f)) {
                                OneUiWideTile(
                                    tile = tile,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(68.dp),
                                    onToggle = { onTileClick(tile) },
                                    onOpen = { onTileLongClick(tile) },
                                )
                                if (isEditing) {
                                    MinusBadge(
                                        Modifier
                                            .align(Alignment.TopStart)
                                            .offset(2.dp, (-2).dp),
                                    ) { onRemoveTile(tile.id) }
                                    SizeBadge(
                                        Modifier
                                            .align(Alignment.TopEnd)
                                            .offset((-2).dp, (-2).dp),
                                        wide = true,
                                    ) { toggleSize(tile, true) }
                                }
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            if (showDeviceRow) {
                DeviceControlRow(
                    isEditing = isEditing,
                    onRemove = { onChangeDeviceControlMode(DeviceControlMode.DONT_SHOW) },
                    onDismissShade = onDismissShade,
                )
            }

            if (isEditing) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassButton(Icons.Outlined.AddCircleOutline, "Add a control") {
                        haptics.lightTap()
                        showAdd = !showAdd
                    }
                    Spacer(Modifier.width(10.dp))
                    GlassButton(Icons.Default.RestartAlt, "Reset") {
                        haptics.sheetDetent()
                        wideSet = emptySet()
                        compactSet = emptySet()
                        hidden = emptySet()
                        PlusSettings.putOneUiStringSet(ctx, "oneui_wide_tiles", wideSet)
                        PlusSettings.putOneUiStringSet(ctx, "oneui_compact_tiles", compactSet)
                        PlusSettings.putOneUiStringSet(ctx, "oneui_hidden_sections", hidden)
                        onResetTiles()
                    }
                }
                // Which parts of the panel are shown.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    SectionChip("Brightness", showBrightness) { toggleSection("brightness") }
                    SectionChip("Volume", showVolume) { toggleSection("volume") }
                    SectionChip("Media", showMedia) { toggleSection("media") }
                }
                AnimatedVisibility(
                    visible = showAdd,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    val activeIds = remember(tiles) { tiles.map { it.idKey() }.toSet() }
                    val available = remember(activeIds) { CANONICAL_TILES.filter { it.lowercase() !in activeIds } }
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .oneUiGlass(RoundedCornerShape(28.dp), t, fill = t.container)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (deviceControlMode == DeviceControlMode.DONT_SHOW) {
                            AddChip(Icons.Outlined.Devices, "Device control") {
                                haptics.lightTap()
                                onChangeDeviceControlMode(DeviceControlMode.SHOW_ALWAYS)
                            }
                        }
                        available.forEach { id ->
                            AddChip(tileIcon(id, false, null), humanizeTileLabel(id)) {
                                haptics.lightTap()
                                onAddTile(id)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------
// Vertical-sliders layout: tall sliders on the left, four wide pills on the right
// ------------------------------------------------------------------------------------

@Composable
private fun VerticalTop(
    parts: PanelParts,
    brightness: Int,
    onBrightnessChange: (Int) -> Unit,
    onTileClick: (TileDefinition) -> Unit,
    onTileLongClick: (TileDefinition) -> Unit,
    onOpenVolumeMixer: () -> Unit,
    onDismissShade: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp),
        horizontalArrangement = Arrangement.spacedBy(PanelGap),
    ) {
        Column(
            modifier = Modifier
                .width(60.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(PanelGap),
        ) {
            BrightnessControl(
                brightness = brightness,
                onChange = onBrightnessChange,
                vertical = true,
                onDismissShade = onDismissShade,
                modifier = Modifier.weight(1f),
            )
            val moon = parts.moon
            if (moon != null) {
                OneUiCircleTile(moon, 60.dp, 26.dp, onClick = { onTileClick(moon) }, onLongClick = { onTileLongClick(moon) })
            } else {
                Spacer(Modifier.height(60.dp))
            }
        }
        Column(
            modifier = Modifier
                .width(60.dp)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(PanelGap),
        ) {
            VolumeControl(vertical = true, onOpenMixer = onOpenVolumeMixer, modifier = Modifier.weight(1f))
            val sound = parts.sound
            if (sound != null) {
                OneUiCircleTile(sound, 60.dp, 26.dp, onClick = { onTileClick(sound) }, onLongClick = { onTileLongClick(sound) })
            } else {
                Spacer(Modifier.height(60.dp))
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            parts.wideTop.forEach { tile ->
                key(tile.id) {
                    OneUiWideTile(
                        tile = tile,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        onToggle = { onTileClick(tile) },
                        onOpen = { onTileLongClick(tile) },
                    )
                }
            }
            repeat((4 - parts.wideTop.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
        }
    }
}

// ------------------------------------------------------------------------------------
// Tiles
// ------------------------------------------------------------------------------------

/** A round tile: white with a dark icon when on, dark glass with a light icon when off. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun OneUiCircleTile(
    tile: TileDefinition,
    size: Dp,
    iconSize: Dp,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val haptics = LocalSuperHaptics.current ?: remember(ctx) { SuperHaptics(ctx) }
    val t = oneUiTokens()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "oneUiTileScale",
    )
    val bg by animateColorAsState(if (tile.isActive) t.circleOn else t.circleOff, tween(220), label = "oneUiTileBg")
    val fg by animateColorAsState(if (tile.isActive) t.iconOn else t.iconOff, tween(220), label = "oneUiTileFg")
    val icon = tileIcon(tile.id, tile.isActive, tile.subtitle)
    val custom = tile.customIcon

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(bg)
            .then(
                if (enabled) {
                    Modifier.combinedClickable(
                        interactionSource = source,
                        indication = null,
                        role = Role.Switch,
                        onClick = {
                            if (tile.isActive) haptics.tileToggleOff() else haptics.tileToggleOn()
                            onClick()
                        },
                        onLongClick = onLongClick?.let { lc ->
                            {
                                haptics.sheetDetent()
                                lc()
                            }
                        },
                    )
                } else Modifier
            )
            .semantics {
                contentDescription = tile.label
                stateDescription = if (tile.isActive) "On" else "Off"
            },
        contentAlignment = Alignment.Center,
    ) {
        if (icon == Icons.Filled.Widgets && custom != null) {
            Image(
                bitmap = custom,
                contentDescription = null,
                colorFilter = ColorFilter.tint(fg),
                modifier = Modifier.size(iconSize),
            )
        } else {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(iconSize))
        }
    }
}

/** A wide pill: the round toggle on the left (toggles), the name and subtitle (opens details). */
@Composable
internal fun OneUiWideTile(
    tile: TileDefinition,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
) {
    val t = oneUiTokens()
    val label = tile.label.ifBlank { humanizeTileLabel(tile.id) }
    val sub = tile.subtitle?.takeIf { it.isNotBlank() }
    Row(
        modifier = modifier.oneUiGlass(RoundedCornerShape(50), t),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OneUiCircleTile(
            tile = tile,
            size = 46.dp,
            iconSize = 24.dp,
            modifier = Modifier.padding(start = 11.dp),
            onClick = onToggle,
            onLongClick = onOpen,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(onClick = onOpen)
                .padding(start = 12.dp, end = 16.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
                color = t.ink.copy(alpha = if (tile.isActive) 1f else 0.80f),
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (sub != null) {
                Text(
                    text = sub,
                    color = t.inkDim,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MinusBadge(modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Remove" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(10.dp, 2.5.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0xFFE5484D))
        )
    }
}

// ------------------------------------------------------------------------------------
// The 4 x 2 grid of round tiles
// ------------------------------------------------------------------------------------

@Composable
private fun TileGridCard(
    grid: List<TileDefinition>,
    master: List<TileDefinition>,
    isEditing: Boolean,
    onTileClick: (TileDefinition) -> Unit,
    onTileLongClick: (TileDefinition) -> Unit,
    onMoveTile: (Int, Int) -> Unit,
    onRemoveTile: (String) -> Unit,
    onToggleSize: (TileDefinition) -> Unit,
    haptics: SuperHaptics,
) {
    if (grid.isEmpty() && !isEditing) return
    val t = oneUiTokens()
    val pages = remember(grid) { grid.chunked(GRID_PAGE_SIZE) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .oneUiGlass(RoundedCornerShape(36.dp), t, fill = t.container)
            .padding(start = 12.dp, end = 12.dp, top = 18.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when {
            isEditing -> EditableTileGrid(
                grid = grid,
                master = master,
                onMoveTile = onMoveTile,
                onRemoveTile = onRemoveTile,
                onToggleSize = onToggleSize,
                haptics = haptics,
            )
            pages.size <= 1 -> TileRows(grid, onTileClick, onTileLongClick)
            else -> {
                val pagerState = rememberPagerState(pageCount = { pages.size })
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CircleSize * 2 + RowGap),
                ) { page ->
                    TileRows(pages[page], onTileClick, onTileLongClick)
                }
                Spacer(Modifier.height(12.dp))
                PageIndicator(pages.size, pagerState.currentPage, t)
                return@Column
            }
        }
        Spacer(Modifier.height(12.dp))
        PageIndicator(1, 0, t)
    }
}

@Composable
private fun TileRows(
    tiles: List<TileDefinition>,
    onTileClick: (TileDefinition) -> Unit,
    onTileLongClick: (TileDefinition) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(RowGap)) {
        tiles.chunked(GRID_COLUMNS).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                for (i in 0 until GRID_COLUMNS) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        row.getOrNull(i)?.let { tile ->
                            key(tile.id) {
                                OneUiCircleTile(
                                    tile = tile,
                                    size = CircleSize,
                                    iconSize = 24.dp,
                                    onClick = { onTileClick(tile) },
                                    onLongClick = { onTileLongClick(tile) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PageIndicator(count: Int, current: Int, t: OneUiTokens) {
    if (count <= 1) {
        Box(
            Modifier
                .width(30.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(t.ink.copy(alpha = 0.45f))
        )
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(count) { i ->
                val w by animateDpAsState(
                    targetValue = if (i == current) 18.dp else 6.dp,
                    animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
                    label = "oneUiDot",
                )
                Box(
                    Modifier
                        .width(w)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(t.ink.copy(alpha = if (i == current) 0.85f else 0.35f))
                )
            }
        }
    }
}

/** Edit mode: every tile in one grid, long-press and drag to reorder, minus badge to remove. */
@Composable
private fun EditableTileGrid(
    grid: List<TileDefinition>,
    master: List<TileDefinition>,
    onMoveTile: (Int, Int) -> Unit,
    onRemoveTile: (String) -> Unit,
    onToggleSize: (TileDefinition) -> Unit,
    haptics: SuperHaptics,
) {
    val t = oneUiTokens()
    val density = LocalDensity.current
    val rowPitchPx = with(density) { EditRowPitch.toPx() }
    val circlePx = with(density) { CircleSize.toPx() }
    val gridState by rememberUpdatedState(grid)
    val masterState by rememberUpdatedState(master)
    val moveState by rememberUpdatedState(onMoveTile)

    var widthPx by remember { mutableFloatStateOf(1f) }
    var dragIndex by remember { mutableIntStateOf(-1) }
    var targetIndex by remember { mutableIntStateOf(-1) }
    var finger by remember { mutableStateOf(Offset.Zero) }

    fun indexAt(p: Offset): Int {
        val g = gridState
        if (g.isEmpty()) return -1
        val col = (p.x / (widthPx / GRID_COLUMNS)).toInt().coerceIn(0, GRID_COLUMNS - 1)
        val row = (p.y / rowPitchPx).toInt().coerceAtLeast(0)
        return (row * GRID_COLUMNS + col).coerceIn(0, g.lastIndex)
    }

    val preview = remember(grid, dragIndex, targetIndex) {
        if (dragIndex < 0 || targetIndex < 0 || dragIndex == targetIndex || dragIndex > grid.lastIndex) grid
        else grid.toMutableList().also { list ->
            val moved = list.removeAt(dragIndex)
            list.add(targetIndex.coerceIn(0, list.size), moved)
        }
    }
    val rows = ((preview.size + GRID_COLUMNS - 1) / GRID_COLUMNS).coerceAtLeast(1)
    val cellWidthDp = with(density) { (widthPx / GRID_COLUMNS).toDp() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(EditRowPitch * rows)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { offset ->
                        val i = indexAt(offset)
                        if (i >= 0) {
                            dragIndex = i
                            targetIndex = i
                            finger = offset
                            haptics.gestureStart()
                        }
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        finger = change.position
                        if (dragIndex >= 0) {
                            val i = indexAt(change.position)
                            if (i != targetIndex) {
                                targetIndex = i
                                haptics.segmentTick()
                            }
                        }
                    },
                    onDragEnd = {
                        val from = dragIndex
                        val to = targetIndex
                        dragIndex = -1
                        targetIndex = -1
                        if (from >= 0 && to >= 0 && from != to) {
                            val g = gridState
                            val m = masterState
                            val a = m.indexOfFirst { it.id == g.getOrNull(from)?.id }
                            val b = m.indexOfFirst { it.id == g.getOrNull(to)?.id }
                            haptics.tileDrop()
                            if (a >= 0 && b >= 0) moveState(a, b)
                        } else if (from >= 0) {
                            haptics.gestureEnd()
                        }
                    },
                    onDragCancel = {
                        dragIndex = -1
                        targetIndex = -1
                    },
                )
            },
    ) {
        preview.forEachIndexed { index, tile ->
            key(tile.id) {
                val target = IntOffset(
                    x = ((index % GRID_COLUMNS) * (widthPx / GRID_COLUMNS)).roundToInt(),
                    y = ((index / GRID_COLUMNS) * rowPitchPx).roundToInt(),
                )
                val animated by animateIntOffsetAsState(
                    targetValue = target,
                    animationSpec = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMedium),
                    label = "oneUiEditSlot",
                )
                val isDragged = dragIndex >= 0 && tile.id == gridState.getOrNull(dragIndex)?.id
                Column(
                    modifier = Modifier
                        .offset { animated }
                        .size(cellWidthDp, EditRowPitch)
                        .graphicsLayer { alpha = if (isDragged) 0.25f else 1f },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box {
                        OneUiCircleTile(tile, CircleSize, 24.dp, enabled = false)
                        MinusBadge(
                            Modifier
                                .align(Alignment.TopStart)
                                .offset((-6).dp, (-6).dp),
                        ) { onRemoveTile(tile.id) }
                        SizeBadge(
                            Modifier
                                .align(Alignment.TopEnd)
                                .offset(6.dp, (-6).dp),
                            wide = false,
                        ) { onToggleSize(tile) }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = tile.label.ifBlank { humanizeTileLabel(tile.id) },
                        color = t.ink.copy(alpha = 0.82f),
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
        if (dragIndex >= 0) {
            gridState.getOrNull(dragIndex)?.let { dragged ->
                OneUiCircleTile(
                    tile = dragged,
                    size = CircleSize,
                    iconSize = 24.dp,
                    enabled = false,
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (finger.x - circlePx / 2f).roundToInt(),
                                (finger.y - circlePx / 2f).roundToInt(),
                            )
                        }
                        .graphicsLayer {
                            scaleX = 1.18f
                            scaleY = 1.18f
                            alpha = 0.95f
                        },
                )
            }
        }
    }
}

// ------------------------------------------------------------------------------------
// Sliders
// ------------------------------------------------------------------------------------

/**
 * A One UI 8.5 slider: a light glass track and a white fill that starts as a round cap holding the
 * icon and grows to the full length. [vertical] draws the fill from the bottom up.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun OneUiSlider(
    fraction: Float,
    onFraction: (Float) -> Unit,
    onDraggingChange: (Boolean) -> Unit,
    icon: ImageVector,
    description: String,
    vertical: Boolean,
    steps: Int,
    modifier: Modifier = Modifier,
    thickness: Dp = ControlHeight,
    onIconClick: () -> Unit = {},
    onIconLongClick: (() -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val haptics = LocalSuperHaptics.current ?: remember(ctx) { SuperHaptics(ctx) }
    val t = oneUiTokens()
    val onFractionState by rememberUpdatedState(onFraction)
    val onDraggingState by rememberUpdatedState(onDraggingChange)

    var value by remember { mutableFloatStateOf(fraction.coerceIn(0f, 1f)) }
    var dragging by remember { mutableStateOf(false) }
    var sizePx by remember { mutableStateOf(IntSize.Zero) }
    var lastStep by remember { mutableIntStateOf(-1) }
    LaunchedEffect(fraction) { if (!dragging) value = fraction.coerceIn(0f, 1f) }

    val shown = animateFloatAsState(
        targetValue = value,
        animationSpec = if (dragging) snap<Float>() else spring(0.85f, 500f),
        label = "oneUiSliderFill",
    )

    fun fractionAt(p: Offset): Float {
        val w = sizePx.width.toFloat()
        val h = sizePx.height.toFloat()
        return if (!vertical) {
            ((p.x - h / 2f) / (w - h).coerceAtLeast(1f)).coerceIn(0f, 1f)
        } else {
            ((h - p.y - w / 2f) / (h - w).coerceAtLeast(1f)).coerceIn(0f, 1f)
        }
    }

    fun update(f: Float) {
        if (f == value) return
        val atEdge = (f <= 0f && value > 0f) || (f >= 1f && value < 1f)
        value = f
        val step = (f * steps).roundToInt()
        if (atEdge) haptics.sliderBoundary()
        else if (step != lastStep) {
            lastStep = step
            haptics.sliderTick()
        }
        onFractionState(f)
    }

    Box(
        modifier = modifier
            .then(if (vertical) Modifier.width(thickness) else Modifier.height(thickness))
            .clip(RoundedCornerShape(50))
            .background(t.sliderTrack)
            .drawBehind {
                val f = shown.value.coerceIn(0f, 1f)
                val w = size.width
                val h = size.height
                if (!vertical) {
                    val fw = h + (w - h) * f
                    drawRoundRect(t.sliderFill, size = Size(fw, h), cornerRadius = CornerRadius(h / 2f))
                } else {
                    val fh = w + (h - w) * f
                    drawRoundRect(
                        t.sliderFill,
                        topLeft = Offset(0f, h - fh),
                        size = Size(w, fh),
                        cornerRadius = CornerRadius(w / 2f),
                    )
                }
            }
            .onSizeChanged { sizePx = it }
            .pointerInput(vertical) {
                detectTapGestures(onTap = { p -> update(fractionAt(p)) })
            }
            .pointerInput(vertical) {
                if (!vertical) {
                    detectHorizontalDragGestures(
                        onDragStart = { p ->
                            dragging = true
                            onDraggingState(true)
                            update(fractionAt(p))
                        },
                        onDragEnd = {
                            dragging = false
                            onDraggingState(false)
                        },
                        onDragCancel = {
                            dragging = false
                            onDraggingState(false)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            update(fractionAt(change.position))
                        },
                    )
                } else {
                    detectVerticalDragGestures(
                        onDragStart = { p ->
                            dragging = true
                            onDraggingState(true)
                            update(fractionAt(p))
                        },
                        onDragEnd = {
                            dragging = false
                            onDraggingState(false)
                        },
                        onDragCancel = {
                            dragging = false
                            onDraggingState(false)
                        },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            update(fractionAt(change.position))
                        },
                    )
                }
            }
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                setProgress { target ->
                    update(target.coerceIn(0f, 1f))
                    true
                }
            },
    ) {
        Box(
            modifier = Modifier
                .size(thickness)
                .align(if (vertical) Alignment.BottomCenter else Alignment.CenterStart)
                .clip(CircleShape)
                .combinedClickable(
                    role = Role.Button,
                    onClick = {
                        haptics.lightTap()
                        onIconClick()
                    },
                    onLongClick = onIconLongClick?.let { lc ->
                        {
                            haptics.sheetDetent()
                            lc()
                        }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = t.sliderIcon, modifier = Modifier.size(26.dp))
        }
    }
}

private fun isAutoBrightness(ctx: Context): Boolean = try {
    Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE) ==
        Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
} catch (_: Throwable) {
    false
}

@Composable
private fun BrightnessControl(
    brightness: Int,
    onChange: (Int) -> Unit,
    vertical: Boolean,
    onDismissShade: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    var auto by remember { mutableStateOf(isAutoBrightness(ctx)) }
    OneUiSlider(
        fraction = ((brightness - 1) / 254f).coerceIn(0f, 1f),
        onFraction = { f -> onChange(1 + (f * 254f).roundToInt()) },
        onDraggingChange = {},
        icon = if (auto) Icons.Default.BrightnessAuto else Icons.Default.LightMode,
        description = "Brightness",
        vertical = vertical,
        steps = 20,
        thickness = if (vertical) 60.dp else ControlHeight,
        modifier = modifier,
        onIconClick = {
            if (Settings.System.canWrite(ctx)) {
                try {
                    Settings.System.putInt(
                        ctx.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        if (auto) Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                        else Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
                    )
                    auto = !auto
                } catch (_: Throwable) { /* ignore */ }
            } else {
                try {
                    ctx.startActivity(
                        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                    onDismissShade()
                } catch (_: Throwable) { /* ignore */ }
            }
        },
    )
}

@Composable
private fun VolumeControl(
    vertical: Boolean,
    onOpenMixer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val audio = remember(ctx) { ctx.getSystemService(AudioManager::class.java) }
    val maxVol = remember(audio) {
        try { audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15 } catch (_: Throwable) { 15 }
    }.coerceAtLeast(1)
    var volume by remember {
        mutableIntStateOf(try { audio?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0 } catch (_: Throwable) { 0 })
    }
    var lastNonZero by remember { mutableIntStateOf((maxVol / 2).coerceAtLeast(1)) }
    var dragging by remember { mutableStateOf(false) }
    val repo = remember(ctx) { AudioRepository(ctx) }
    LaunchedEffect(repo) {
        repo.musicVolume.collect { vs ->
            if (!dragging) {
                val v = vs.current.toInt()
                volume = v
                if (v > 0) lastNonZero = v
            }
        }
    }

    fun setVolume(v: Int) {
        val clamped = v.coerceIn(0, maxVol)
        volume = clamped
        if (clamped > 0) lastNonZero = clamped
        try { audio?.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, 0) } catch (_: Throwable) { /* DND policy */ }
    }

    OneUiSlider(
        fraction = volume / maxVol.toFloat(),
        onFraction = { f ->
            val v = (f * maxVol).roundToInt()
            if (v != volume) setVolume(v)
        },
        onDraggingChange = { dragging = it },
        icon = if (volume == 0) Icons.Default.MusicOff else Icons.Default.MusicNote,
        description = "Media volume",
        vertical = vertical,
        steps = maxVol,
        thickness = if (vertical) 60.dp else ControlHeight,
        modifier = modifier,
        onIconClick = { setVolume(if (volume == 0) lastNonZero else 0) },
        onIconLongClick = onOpenMixer,
    )
}

// ------------------------------------------------------------------------------------
// Media bar, device control, buttons
// ------------------------------------------------------------------------------------

private fun launchMusicApp(ctx: Context, onDone: () -> Unit) {
    try {
        ctx.startActivity(
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        onDone()
    } catch (_: Throwable) {
        val pkgs = listOf("com.spotify.music", "com.google.android.apps.youtube.music", "com.sec.android.app.music")
        for (pkg in pkgs) {
            val launch = try { ctx.packageManager.getLaunchIntentForPackage(pkg) } catch (_: Throwable) { null } ?: continue
            try {
                ctx.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                onDone()
                return
            } catch (_: Throwable) { /* try next */ }
        }
    }
}

private fun openMediaOutput(ctx: Context, onDone: () -> Unit) {
    if (MediaOutputPanel.show()) return
    val intents = listOf(
        Intent("com.android.settings.panel.action.MEDIA_OUTPUT")
            .putExtra("com.android.settings.panel.extra.PACKAGE_NAME", ctx.packageName),
        Intent(Settings.ACTION_SOUND_SETTINGS),
    )
    for (intent in intents) {
        try {
            ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            onDone()
            return
        } catch (_: Throwable) { /* try next */ }
    }
}

private fun launchDeviceControls(ctx: Context, onDone: () -> Unit) {
    val intents = listOf(
        Intent("android.intent.action.VIEW_CONTROLS"),
        Intent("com.samsung.android.oneconnect.action.DEVICE_CONTROL"),
        try { ctx.packageManager.getLaunchIntentForPackage("com.samsung.android.oneconnect") } catch (_: Throwable) { null },
        try { ctx.packageManager.getLaunchIntentForPackage("com.google.android.apps.chromecast.app") } catch (_: Throwable) { null },
        Intent(Settings.ACTION_SETTINGS),
    )
    for (intent in intents) {
        if (intent == null) continue
        try {
            ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            onDone()
            return
        } catch (_: Throwable) { /* try next */ }
    }
}

@Composable
private fun PlayMusicBar(onDismissShade: () -> Unit) {
    val ctx = LocalContext.current
    val haptics = LocalSuperHaptics.current ?: remember(ctx) { SuperHaptics(ctx) }
    val t = oneUiTokens()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .oneUiGlass(RoundedCornerShape(34.dp), t)
            .clickable {
                haptics.lightTap()
                launchMusicApp(ctx, onDismissShade)
            }
            .padding(start = 24.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.MusicNote, contentDescription = null, tint = t.ink, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(
            text = "Play music",
            color = t.ink,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .clickable {
                    haptics.lightTap()
                    openMediaOutput(ctx, onDismissShade)
                }
                .semantics { contentDescription = "Media output" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Speaker, contentDescription = null, tint = t.ink, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun DeviceControlRow(
    isEditing: Boolean,
    onRemove: () -> Unit,
    onDismissShade: () -> Unit,
) {
    val ctx = LocalContext.current
    val haptics = LocalSuperHaptics.current ?: remember(ctx) { SuperHaptics(ctx) }
    val t = oneUiTokens()
    val hasSmartThings = remember(ctx) {
        try { ctx.packageManager.getLaunchIntentForPackage("com.samsung.android.oneconnect") != null } catch (_: Throwable) { false }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(PanelGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .oneUiGlass(RoundedCornerShape(50), t)
                    .clickable {
                        haptics.lightTap()
                        launchDeviceControls(ctx, onDismissShade)
                    }
                    .padding(start = 11.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(t.circleOff),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Devices, contentDescription = null, tint = t.iconOff, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.Center) {
                    Text(
                        text = if (hasSmartThings) "SmartThings" else "Device control",
                        color = t.ink,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (hasSmartThings) {
                        Text("Device control", color = t.inkDim, fontSize = 13.sp, maxLines = 1)
                    }
                }
            }
            if (isEditing) {
                MinusBadge(
                    Modifier
                        .align(Alignment.TopStart)
                        .offset(2.dp, (-2).dp),
                    onClick = onRemove,
                )
            }
        }
        Box(
            modifier = Modifier
                .size(68.dp)
                .oneUiGlass(CircleShape, t)
                .clickable {
                    haptics.lightTap()
                    openMediaOutput(ctx, onDismissShade)
                }
                .semantics { contentDescription = "Media output" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Speaker, contentDescription = null, tint = t.ink, modifier = Modifier.size(26.dp))
        }
    }
}

/** Edit mode: makes a tile a wide pill (or a round tile again). */
@Composable
private fun SizeBadge(modifier: Modifier, wide: Boolean, onClick: () -> Unit) {
    val t = oneUiTokens()
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(onClick = onClick)
            .semantics { contentDescription = if (wide) "Make this tile small" else "Make this tile wide" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = null,
            tint = Color(0xFF1B1B22),
            modifier = Modifier
                .size(14.dp)
                .graphicsLayer { rotationZ = if (wide) 45f else 0f },
        )
    }
}

/** Edit mode: a part of the panel that can be shown or hidden. */
@Composable
private fun SectionChip(text: String, shown: Boolean, onClick: () -> Unit) {
    val t = oneUiTokens()
    Row(
        modifier = Modifier
            .oneUiGlass(RoundedCornerShape(50), t, fill = if (shown) t.circleOn else t.pill)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (shown) text else "$text (hidden)",
            color = if (shown) t.iconOn else t.ink,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun GlassButton(icon: ImageVector, text: String, onClick: () -> Unit) {
    val t = oneUiTokens()
    Row(
        modifier = Modifier
            .oneUiGlass(RoundedCornerShape(50), t)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = t.ink, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = t.ink, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AddChip(icon: ImageVector, text: String, onClick: () -> Unit) {
    val t = oneUiTokens()
    Row(
        modifier = Modifier
            .oneUiGlass(RoundedCornerShape(50), t, fill = t.pill)
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Add, contentDescription = null, tint = t.ink, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Icon(icon, contentDescription = null, tint = t.ink, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = t.ink, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}
