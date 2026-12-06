package com.supershade.ui.shade.oneui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import com.supershade.plus.ShadeDragLink
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import com.supershade.domain.notification.model.ShadeNotification
import com.supershade.haptics.LocalSuperHaptics
import com.supershade.haptics.SuperHaptics
import com.supershade.ui.shade.GroupedNotificationCard
import com.supershade.ui.shade.NotificationAccessCard
import com.supershade.ui.shade.NotificationCard
import com.supershade.ui.shade.NotificationGroup
import com.supershade.ui.shade.toGroups
import kotlinx.coroutines.delay

// ====================================================================================
// One UI 8.5 notification panel: "Live notifications" (the media card), "Priority
// notifications" (iridescent glow), the rest of the notifications, and the floating
// "Notification settings" / "Clear" pills. "No notifications" when it is empty.
// ====================================================================================

/** What the panel does with a notification; the same callbacks the classic feed takes. */
@Immutable
class OneUiFeedActions(
    val onDismiss: (String) -> Unit,
    val onClearAll: () -> Unit,
    val onNotificationClick: (ShadeNotification) -> Unit,
    val onSnooze: (String, Long) -> Unit,
    val onHideChannel: (String, String) -> Unit,
    val onTogglePin: (String) -> Unit,
    val onReply: (ShadeNotification, String) -> Unit,
    val onOpenHistory: () -> Unit,
    val onDismissShade: () -> Unit,
)

private sealed interface FeedBlock {
    val key: String
}

private class HeaderBlock(val title: String) : FeedBlock {
    override val key: String = "oneui_header_$title"
}

private class MediaBlock : FeedBlock {
    override val key: String = "oneui_media"
}

private class GroupBlock(val group: NotificationGroup, val priority: Boolean) : FeedBlock {
    // Same key the classic feed uses, so a card keeps its swipe and expanded state when groups move around.
    override val key: String = "${group.packageName}::${group.groupKey.orEmpty()}"
}

private fun buildBlocks(
    notifications: List<ShadeNotification>,
    pinnedKeys: Set<String>,
    hasMedia: Boolean,
): List<FeedBlock> {
    val groups = notifications.toGroups()

    fun isLive(g: NotificationGroup): Boolean =
        g.preview.isOngoing && (g.preview.isProgressIndeterminate || g.preview.progressMax > 0)

    fun isPriorityCandidate(g: NotificationGroup): Boolean = g.notifications.any {
        it.key in pinnedKeys || it.isVipAlert || it.otpCode != null || (it.isConversation && it.isClearable)
    }

    val live = groups.filter { isLive(it) }
    val rest = groups.filter { !isLive(it) }
    // Pinned first, then the rest, capped so the glow stays special rather than covering the shade.
    val priority = rest
        .filter { isPriorityCandidate(it) }
        .sortedByDescending { g -> g.notifications.any { it.key in pinnedKeys } }
        .take(4)
    val prioritySet = priority.toSet()
    val normal = rest.filter { it !in prioritySet }

    val blocks = ArrayList<FeedBlock>()
    if (hasMedia || live.isNotEmpty()) {
        blocks.add(HeaderBlock("Live notifications"))
        if (hasMedia) blocks.add(MediaBlock())
        live.forEach { blocks.add(GroupBlock(it, priority = false)) }
    }
    if (priority.isNotEmpty()) {
        blocks.add(HeaderBlock("Priority notifications"))
        priority.forEach { blocks.add(GroupBlock(it, priority = true)) }
    }
    normal.forEach { blocks.add(GroupBlock(it, priority = false)) }
    return blocks
}

private fun hasListenerAccess(ctx: Context): Boolean = try {
    NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
} catch (_: Throwable) {
    true
}

private fun openNotificationSettings(ctx: Context, onDone: () -> Unit) {
    val intents = listOf(
        Intent("android.settings.ALL_APPS_NOTIFICATION_SETTINGS"),
        Intent("android.settings.NOTIFICATION_SETTINGS"),
        Intent(Settings.ACTION_SOUND_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )
    for (intent in intents) {
        try {
            ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            onDone()
            return
        } catch (_: Throwable) { /* try the next one */ }
    }
}

@Composable
fun OneUiNotificationPanel(
    notifications: List<ShadeNotification>,
    pinnedKeys: Set<String>,
    compact: Boolean,
    hasMedia: Boolean,
    mediaContent: (@Composable () -> Unit)?,
    categoryBar: (@Composable () -> Unit)?,
    actions: OneUiFeedActions,
    /** True in the notification page (a LazyColumn with floating pills); false inside the Together scroll. */
    lazy: Boolean,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val isAccessGranted by produceState(initialValue = hasListenerAccess(ctx), ctx) {
        while (true) {
            delay(2_000L)
            value = hasListenerAccess(ctx)
        }
    }
    if (!isAccessGranted) {
        NotificationAccessCard(modifier = modifier)
        return
    }

    val blocks = remember(notifications, pinnedKeys, hasMedia) { buildBlocks(notifications, pinnedKeys, hasMedia) }
    val canClear = remember(notifications, pinnedKeys) { notifications.any { it.isClearable && it.key !in pinnedKeys } }
    val gap = if (compact) 6.dp else 8.dp

    if (lazy) {
        val listState = rememberLazyListState()
        // Tell the shade whether this list can scroll: when it can't, a swipe up anywhere closes the shade.
        LaunchedEffect(listState) {
            snapshotFlow { listState.canScrollForward || listState.canScrollBackward }
                .collect { ShadeDragLink.feedScrollable.value = it }
        }
        DisposableEffect(Unit) { onDispose { ShadeDragLink.feedScrollable.value = true } }
        Column(modifier) {
            Column(Modifier.weight(1f).fillMaxWidth()) {
                categoryBar?.invoke()
                if (blocks.isEmpty()) {
                    EmptyState(actions, Modifier.weight(1f).fillMaxWidth())
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .fadeBottomEdge(),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        items(blocks, key = { it.key }) { block ->
                            RenderBlock(block, actions, pinnedKeys, compact, mediaContent, Modifier.animateItem())
                        }
                    }
                }
            }
            // Its own row under the list (not floating over it), so it can never sit on top of a card.
            BottomBar(canClear, actions, Modifier)
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .animateContentSize(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            categoryBar?.invoke()
            if (blocks.isEmpty()) {
                EmptyState(actions, Modifier.fillMaxWidth().padding(vertical = 36.dp))
            } else {
                blocks.forEach { block ->
                    key(block.key) {
                        RenderBlock(block, actions, pinnedKeys, compact, mediaContent, Modifier)
                    }
                }
            }
            BottomBar(canClear, actions, Modifier.padding(horizontal = 0.dp))
            Spacer(Modifier.height(56.dp))
        }
    }
}

@Composable
private fun RenderBlock(
    block: FeedBlock,
    actions: OneUiFeedActions,
    pinnedKeys: Set<String>,
    compact: Boolean,
    mediaContent: (@Composable () -> Unit)?,
    modifier: Modifier,
) {
    when (block) {
        is HeaderBlock -> {
            val t = oneUiTokens()
            Text(
                text = block.title,
                color = t.ink.copy(alpha = 0.86f),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                modifier = modifier.padding(start = 10.dp, top = 8.dp, bottom = 2.dp),
            )
        }
        is MediaBlock -> Box(modifier.fillMaxWidth()) { mediaContent?.invoke() }
        is GroupBlock -> GroupItem(block, actions, pinnedKeys, compact, modifier)
    }
}

@Composable
private fun GroupItem(
    block: GroupBlock,
    actions: OneUiFeedActions,
    pinnedKeys: Set<String>,
    compact: Boolean,
    modifier: Modifier,
) {
    val group = block.group
    if (group.isStacked) {
        GroupedNotificationCard(
            group = group,
            onDismissGroup = { group.notifications.filter { it.isClearable }.forEach { actions.onDismiss(it.key) } },
            onDismiss = actions.onDismiss,
            onNotificationClick = actions.onNotificationClick,
            onSnooze = actions.onSnooze,
            onHideChannel = actions.onHideChannel,
            pinnedKeys = pinnedKeys,
            onTogglePin = actions.onTogglePin,
            compact = compact,
            onReply = actions.onReply,
            modifier = modifier,
        )
    } else {
        val n = group.preview
        val card: @Composable () -> Unit = {
            NotificationCard(
                notification = n,
                onDismiss = { actions.onDismiss(n.key) },
                onClick = { actions.onNotificationClick(n) },
                onSnooze = { delayMs -> actions.onSnooze(n.key, delayMs) },
                onHideChannel = actions.onHideChannel,
                isPinned = n.key in pinnedKeys,
                onTogglePin = { actions.onTogglePin(n.key) },
                compact = compact,
                onReply = actions.onReply,
                priority = block.priority,
                modifier = modifier,
            )
        }
        if (block.priority) PriorityScheme(card) else card()
    }
}

/**
 * A priority card is pastel in light and dark mode alike, so its text has to be dark ink in both.
 * The container goes transparent (the card draws the iridescent fill itself, inside the swipe).
 */
@Composable
private fun PriorityScheme(content: @Composable () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val ink = OneUiIridescent.Ink
    val scheme = remember(cs) {
        cs.copy(
            surfaceContainer = Color.Transparent,
            surfaceContainerHigh = Color.White,
            surfaceContainerHighest = Color.White,
            onSurface = ink,
            onSurfaceVariant = ink.copy(alpha = 0.74f),
            primary = Color(0xFF3B5BDB),
            primaryContainer = Color.White.copy(alpha = 0.70f),
            onPrimaryContainer = ink,
            secondaryContainer = Color.White,
            onSecondaryContainer = ink,
            errorContainer = Color.White,
            onErrorContainer = ink,
            outlineVariant = Color.Black.copy(alpha = 0.16f),
        )
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
        content = content,
    )
}

@Composable
private fun EmptyState(actions: OneUiFeedActions, modifier: Modifier) {
    val ctx = LocalContext.current
    val haptics = LocalSuperHaptics.current ?: remember(ctx) { SuperHaptics(ctx) }
    val t = oneUiTokens()
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "No notifications",
            color = t.ink.copy(alpha = 0.92f),
            fontSize = 17.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable {
                    haptics.sheetDetent()
                    actions.onOpenHistory()
                }
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.History, contentDescription = null, tint = t.inkDim, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text("Notification history", color = t.inkDim, fontSize = 13.sp)
        }
    }
}

@Composable
private fun BottomBar(canClear: Boolean, actions: OneUiFeedActions, modifier: Modifier) {
    val ctx = LocalContext.current
    val haptics = LocalSuperHaptics.current ?: remember(ctx) { SuperHaptics(ctx) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BarChip(
            text = "Notification settings",
            onClick = {
                haptics.lightTap()
                openNotificationSettings(ctx, actions.onDismissShade)
            },
            onLongClick = {
                haptics.sheetDetent()
                actions.onOpenHistory()
            },
        )
        AnimatedVisibility(
            visible = canClear,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
        ) {
            BarChip(
                text = "Clear",
                onClick = {
                    haptics.sheetDetent()
                    actions.onClearAll()
                },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BarChip(text: String, onClick: () -> Unit, onLongClick: (() -> Unit)? = null) {
    val t = oneUiTokens()
    Box(
        modifier = Modifier
            .oneUiGlass(
                RoundedCornerShape(50),
                t,
                fill = if (t.dark) Color.Black.copy(alpha = 0.38f) else Color.White.copy(alpha = 0.62f),
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = t.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}
