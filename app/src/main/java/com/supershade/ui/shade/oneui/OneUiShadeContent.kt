package com.supershade.ui.shade.oneui

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.supershade.domain.notification.model.ShadeCategory
import com.supershade.domain.tile.TileDefinition
import com.supershade.haptics.LocalSuperHaptics
import com.supershade.haptics.SuperHaptics
import com.supershade.plus.PlusSettings
import com.supershade.settings.ClassificationMode
import com.supershade.settings.categoriesForMode
import com.supershade.ui.shade.CategoryBar
import com.supershade.ui.shade.MediaCard
import com.supershade.viewmodel.ShadeState
import com.supershade.viewmodel.ShadeViewModel

// ====================================================================================
// Glue between the shade (ShadeRoot) and the One UI 8.5 panels: builds their callbacks from
// the view model, and lays them out for the Separate (two pages) and Together (one scroll) modes.
// ====================================================================================

@Composable
private fun rememberFeedActions(viewModel: ShadeViewModel, onDismissShade: () -> Unit): OneUiFeedActions =
    remember(viewModel, onDismissShade) {
        OneUiFeedActions(
            onDismiss = { viewModel.dismissNotification(it) },
            onClearAll = { viewModel.clearAllNotifications() },
            onNotificationClick = { notification ->
                viewModel.launchNotification(notification)
                onDismissShade()
            },
            onSnooze = { key, delayMs -> viewModel.snoozeNotification(key, delayMs) },
            onHideChannel = { pkg, channel -> viewModel.hideNotificationChannel(pkg, channel) },
            onTogglePin = { viewModel.togglePinNotification(it) },
            onReply = { notification, _ -> viewModel.recordReply(notification) },
            onOpenHistory = { viewModel.openHistorySheet() },
            onDismissShade = onDismissShade,
        )
    }

@Composable
private fun MediaForShade(
    state: ShadeState,
    viewModel: ShadeViewModel,
    mediaCollapsed: Boolean,
    onToggleMediaCollapse: () -> Unit,
) {
    val media = state.media ?: return
    MediaCard(
        media = media,
        onPlayPause = { viewModel.mediaPlayPause() },
        onSkipNext = { viewModel.mediaSkipNext() },
        onSkipPrevious = { viewModel.mediaSkipPrevious() },
        onSeek = { viewModel.mediaSeek(it) },
        mediaCollapsed = mediaCollapsed,
        onToggleCollapse = onToggleMediaCollapse,
    )
}

@Composable
private fun NotificationsFor(
    state: ShadeState,
    viewModel: ShadeViewModel,
    hasMedia: Boolean,
    mediaCollapsed: Boolean,
    onToggleMediaCollapse: () -> Unit,
    onDismissShade: () -> Unit,
    lazy: Boolean,
    modifier: Modifier,
) {
    val ctx = LocalContext.current
    val actions = rememberFeedActions(viewModel, onDismissShade)
    val tabsEnabled = remember(ctx) { PlusSettings.oneUiCategoryTabs(ctx) }
    val showTabs = tabsEnabled &&
        state.showCategoryBar &&
        state.classificationMode != ClassificationMode.UNIFIED &&
        state.allNotifications.isNotEmpty()
    val categories = remember(state.classificationMode) { categoriesForMode(state.classificationMode) }
    val counts = remember(state.allNotifications) {
        val map = mutableMapOf<ShadeCategory, Int>()
        state.allNotifications.forEach { n -> map[n.category] = (map[n.category] ?: 0) + 1 }
        map[ShadeCategory.All] = state.allNotifications.size
        map as Map<ShadeCategory, Int>
    }
    val categoryBar: (@Composable () -> Unit)? = if (showTabs) {
        {
            CategoryBar(
                categories = categories,
                selected = state.selectedCategory,
                onSelect = { viewModel.selectCategory(it) },
                counts = counts,
                mode = state.classificationMode,
            )
        }
    } else null

    OneUiNotificationPanel(
        notifications = state.visibleNotifications,
        pinnedKeys = state.pinnedKeys,
        compact = state.isNotificationCompact,
        hasMedia = hasMedia,
        mediaContent = { MediaForShade(state, viewModel, mediaCollapsed, onToggleMediaCollapse) },
        categoryBar = categoryBar,
        actions = actions,
        lazy = lazy,
        modifier = modifier,
    )
}

@Composable
private fun ControlPanelFor(
    state: ShadeState,
    viewModel: ShadeViewModel,
    compact: Boolean,
    isEditing: Boolean,
    mediaCollapsed: Boolean,
    onToggleMediaCollapse: () -> Unit,
    onTileClick: (TileDefinition) -> Unit,
    onDismissShade: () -> Unit,
) {
    val ctx = LocalContext.current
    val verticalSliders = remember(ctx) { PlusSettings.oneUiVerticalSliders(ctx) }
    OneUiControlPanel(
        tiles = state.tiles,
        brightness = state.brightness,
        onBrightnessChange = { viewModel.setBrightness(it) },
        isEditing = isEditing,
        verticalSliders = verticalSliders,
        compact = compact,
        deviceControlMode = state.deviceControlMode,
        hasMedia = state.media != null,
        mediaContent = { MediaForShade(state, viewModel, mediaCollapsed, onToggleMediaCollapse) },
        onTileClick = onTileClick,
        onTileLongClick = { viewModel.openTileDetail(it) },
        onMoveTile = { from, to -> viewModel.moveTile(from, to) },
        onRemoveTile = { viewModel.removeTile(it) },
        onAddTile = { viewModel.addTile(it) },
        onResetTiles = { viewModel.resetTiles() },
        onOpenVolumeMixer = { viewModel.openSoundModeDetail() },
        onChangeDeviceControlMode = { viewModel.setDeviceControlMode(it) },
        onDismissShade = onDismissShade,
    )
}

/** One page of the Separate layout: 0 = the notification panel, 1 = the control panel. */
@Composable
fun OneUiShadePage(
    page: Int,
    state: ShadeState,
    viewModel: ShadeViewModel,
    isEditing: Boolean,
    mediaCollapsed: Boolean,
    onToggleMediaCollapse: () -> Unit,
    nestedScroll: NestedScrollConnection,
    onTileClick: (TileDefinition) -> Unit,
    onDismissShade: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (page == 0) {
        NotificationsFor(
            state = state,
            viewModel = viewModel,
            hasMedia = state.media != null,
            mediaCollapsed = mediaCollapsed,
            onToggleMediaCollapse = onToggleMediaCollapse,
            onDismissShade = onDismissShade,
            lazy = true,
            modifier = modifier
                .fillMaxSize()
                .nestedScroll(nestedScroll),
        )
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .fadeBottomEdge()
                .nestedScroll(nestedScroll)
                .verticalScroll(rememberScrollState()),
        ) {
            ControlPanelFor(
                state = state,
                viewModel = viewModel,
                compact = false,
                isEditing = isEditing,
                mediaCollapsed = mediaCollapsed,
                onToggleMediaCollapse = onToggleMediaCollapse,
                onTileClick = onTileClick,
                onDismissShade = onDismissShade,
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

/** The Together layout: the control panel on top (pull it down to open it fully), notifications below. */
@Composable
fun OneUiTogetherContent(
    state: ShadeState,
    viewModel: ShadeViewModel,
    isQsExpanded: Boolean,
    isEditing: Boolean,
    mediaCollapsed: Boolean,
    onToggleMediaCollapse: () -> Unit,
    nestedScroll: NestedScrollConnection,
    onTileClick: (TileDefinition) -> Unit,
    onDismissShade: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val haptics = LocalSuperHaptics.current ?: remember(ctx) { SuperHaptics(ctx) }
    val panelOpen = isQsExpanded || isEditing
    Column(
        modifier = modifier
            .fillMaxWidth()
            .nestedScroll(nestedScroll)
            .verticalScroll(rememberScrollState(), enabled = !isEditing),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .draggable(
                    orientation = Orientation.Vertical,
                    enabled = !isEditing,
                    state = rememberDraggableState { delta ->
                        if (delta > 10f && !isQsExpanded) {
                            haptics.sheetDetent()
                            viewModel.setQsExpanded(true)
                        } else if (delta < -10f && isQsExpanded) {
                            haptics.sheetDetent()
                            viewModel.setQsExpanded(false)
                        }
                    },
                ),
        ) {
            ControlPanelFor(
                state = state,
                viewModel = viewModel,
                compact = !panelOpen,
                isEditing = isEditing,
                mediaCollapsed = mediaCollapsed,
                onToggleMediaCollapse = onToggleMediaCollapse,
                onTileClick = onTileClick,
                onDismissShade = onDismissShade,
            )
        }
        NotificationsFor(
            state = state,
            viewModel = viewModel,
            // The media card sits in the panel when it is open, and under "Live notifications" when it is closed.
            hasMedia = state.media != null && !panelOpen,
            mediaCollapsed = mediaCollapsed,
            onToggleMediaCollapse = onToggleMediaCollapse,
            onDismissShade = onDismissShade,
            lazy = false,
            modifier = Modifier,
        )
    }
}
