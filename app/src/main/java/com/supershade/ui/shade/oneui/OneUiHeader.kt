package com.supershade.ui.shade.oneui

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.supershade.haptics.LocalSuperHaptics
import com.supershade.haptics.SuperHaptics
import com.supershade.viewmodel.StatusBarState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ====================================================================================
// One UI 8.5 shade header: a large clock + date, and edit / power / settings on the
// quick-panel page only. The carrier text and status icons are the phone's own status bar,
// which stays visible above the shade, so nothing is drawn over it here.
// ====================================================================================

private fun launchClock(ctx: Context, onDone: () -> Unit) {
    try {
        ctx.startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        onDone()
    } catch (_: Throwable) { /* no clock app */ }
}

private fun launchCalendar(ctx: Context, onDone: () -> Unit) {
    try {
        val intent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(intent)
        onDone()
    } catch (_: Throwable) { /* no calendar app */ }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OneUiHeader(
    @Suppress("UNUSED_PARAMETER") statusBar: StatusBarState,
    /** 0 on the notification page, 1 on the quick panel (read in the draw phase, no recomposition). */
    quickProgress: () -> Float,
    isEditing: Boolean,
    onOpenPowerMenu: () -> Unit,
    onOpenEdit: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDeviceSettings: () -> Unit,
    onLockScreen: () -> Unit,
    onDismissShade: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val t = oneUiTokens()
    val haptics = LocalSuperHaptics.current ?: remember(ctx) { SuperHaptics(ctx) }

    val is24 = remember(ctx) { android.text.format.DateFormat.is24HourFormat(ctx) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay((60_000L - nowMs % 60_000L).coerceAtLeast(500L))
        }
    }
    val time = remember(nowMs, is24) {
        SimpleDateFormat(if (is24) "HH:mm" else "h:mm", Locale.getDefault()).format(Date(nowMs))
    }
    val date = remember(nowMs) { SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(nowMs)) }

    if (isEditing) {
        // Edit mode swaps the clock row for the "Panel settings" / "Done" pills.
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EditPill(t, onClick = { haptics.lightTap(); onOpenSettings() }) {
                Icon(Icons.Default.Settings, null, tint = t.ink, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(7.dp))
                Text("Panel settings", color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
            EditPill(t, onClick = { haptics.lightTap(); onOpenEdit() }) {
                Text("Done", color = t.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        return
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 14.dp, top = 2.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)),
        ) {
            Text(
                text = time,
                color = t.ink,
                fontSize = 36.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.5).sp,
                modifier = Modifier.clickable { haptics.lightTap(); launchClock(ctx, onDismissShade) },
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = date,
                color = t.ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .padding(bottom = 6.dp)
                    .clickable { haptics.lightTap(); launchCalendar(ctx, onDismissShade) },
            )
        }
        // Double-tap the empty part of the row to lock, as on the stock shade.
        Box(
            Modifier
                .weight(1f)
                .height(48.dp)
                .combinedClickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                    onDoubleClick = { haptics.lightTap(); onLockScreen() },
                )
        )
        Row(
            modifier = Modifier.graphicsLayer { alpha = quickProgress().coerceIn(0f, 1f) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeaderIcon(Icons.Default.Edit, "Edit quick panel", t.ink) {
                if (quickProgress() > 0.6f) { haptics.lightTap(); onOpenEdit() }
            }
            HeaderIcon(Icons.Default.PowerSettingsNew, "Power menu", t.ink) {
                if (quickProgress() > 0.6f) { haptics.lightTap(); onOpenPowerMenu() }
            }
            HeaderIcon(Icons.Default.Settings, "Settings", t.ink, onLongClick = {
                if (quickProgress() > 0.6f) { haptics.sheetDetent(); onOpenSettings() }
            }) {
                if (quickProgress() > 0.6f) { haptics.lightTap(); onOpenDeviceSettings() }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HeaderIcon(
    icon: ImageVector,
    description: String,
    tint: Color,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(23.dp))
    }
}

@Composable
private fun EditPill(t: OneUiTokens, onClick: () -> Unit, content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .oneUiGlass(RoundedCornerShape(50), t)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}
