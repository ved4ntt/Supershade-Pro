package com.supershade.ui.shade.oneui

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.nfc.NfcAdapter
import android.os.BatteryManager
import android.provider.AlarmClock
import android.telephony.TelephonyManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
// One UI 8.5 shade header: the carrier line and status icons sit in the status-bar zone,
// then a large clock + date, with edit / power / settings on the quick-panel page only.
// ====================================================================================

private data class StatusInfo(
    val carrier: String,
    val bluetooth: Boolean,
    val nfc: Boolean,
    val ringer: Int,
    val wifi: Boolean,
    val hasSim: Boolean,
)

@Suppress("DEPRECATION")
private fun readStatus(ctx: Context): StatusInfo {
    val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    val slots = try { maxOf(1, tm?.phoneCount ?: 1) } catch (_: Throwable) { 1 }
    val hasSim = (0 until slots).any { slot ->
        val st = try { tm?.getSimState(slot) } catch (_: Throwable) { null }
        st != null && st != TelephonyManager.SIM_STATE_ABSENT && st != TelephonyManager.SIM_STATE_UNKNOWN
    }
    val operator = try { tm?.networkOperatorName?.trim().orEmpty() } catch (_: Throwable) { "" }
    val carrier = when {
        !hasSim -> "No SIM \u2022 No service"
        operator.isNotEmpty() -> operator
        else -> "No service"
    }
    val bt = try {
        (ctx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter?.isEnabled == true
    } catch (_: Throwable) { false }
    val nfc = try { NfcAdapter.getDefaultAdapter(ctx)?.isEnabled == true } catch (_: Throwable) { false }
    val ringer = try {
        (ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
    } catch (_: Throwable) { AudioManager.RINGER_MODE_NORMAL }
    val wifi = try {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        cm?.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    } catch (_: Throwable) { false }
    return StatusInfo(carrier, bt, nfc, ringer, wifi, hasSim)
}

@Composable
private fun rememberStatusInfo(): StatusInfo {
    val ctx = LocalContext.current
    var info by remember { mutableStateOf(readStatus(ctx)) }
    LaunchedEffect(ctx) {
        while (true) {
            delay(2_000L)
            val next = readStatus(ctx)
            if (next != info) info = next
        }
    }
    return info
}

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
    statusBar: StatusBarState,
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
    val density = LocalDensity.current

    // The carrier row lives in the status-bar zone itself (as in One UI), so size it from the insets.
    val topInsetPx = WindowInsets.statusBars.union(WindowInsets.displayCutout).getTop(density)
    val statusH = with(density) { topInsetPx.toDp() }.coerceAtLeast(30.dp)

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

    val info = rememberStatusInfo()
    val batteryPct = remember(statusBar.batteryPct) {
        if (statusBar.batteryPct in 1..100) statusBar.batteryPct
        else try {
            (ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager)
                .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
        } catch (_: Throwable) { 100 }
    }

    Column(modifier.fillMaxWidth()) {
        // ── Status line: carrier on the left, icons + battery pill on the right ──
        AnimatedVisibility(
            visible = !isEditing,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(statusH)
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = info.carrier,
                    color = t.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (info.bluetooth) StatusIcon(Icons.Default.Bluetooth, t)
                    if (info.nfc) StatusIcon(Icons.Default.Nfc, t)
                    when (info.ringer) {
                        AudioManager.RINGER_MODE_SILENT -> StatusIcon(Icons.AutoMirrored.Filled.VolumeOff, t)
                        AudioManager.RINGER_MODE_VIBRATE -> StatusIcon(Icons.Default.Vibration, t)
                    }
                    if (info.wifi) StatusIcon(Icons.Default.Wifi, t)
                    if (info.hasSim) StatusIcon(Icons.Default.SignalCellularAlt, t)
                    BatteryPill(batteryPct, statusBar.isCharging, t) {
                        haptics.lightTap()
                        onOpenDeviceSettings()
                    }
                }
            }
        }

        // ── Edit mode swaps the clock row for the "Panel settings" / "Done" pills ──
        if (isEditing) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(statusH)
                    .padding(horizontal = 18.dp),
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
        } else {
            // ── Clock + date, and the quick-panel actions ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 14.dp, top = 4.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)),
                ) {
                    Text(
                        text = time,
                        color = t.ink,
                        fontSize = 38.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.5).sp,
                        modifier = Modifier.clickable { haptics.lightTap(); launchClock(ctx, onDismissShade) },
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = date,
                        color = t.ink,
                        fontSize = 17.sp,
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
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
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
    }
}

@Composable
private fun StatusIcon(icon: ImageVector, t: OneUiTokens) {
    Icon(icon, contentDescription = null, tint = t.ink, modifier = Modifier.size(16.dp))
}

@Composable
private fun BatteryPill(pct: Int, charging: Boolean, t: OneUiTokens, onClick: () -> Unit) {
    val low = pct <= 15 && !charging
    val bg = when {
        low -> Color(0xFFFF5A5F)
        charging -> Color(0xFF4ADE80)
        t.dark -> Color.White.copy(alpha = 0.92f)
        else -> Color(0xFF1B1D23).copy(alpha = 0.88f)
    }
    val fg = if (!low && !charging && !t.dark) Color.White else Color(0xFF14161B)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("$pct", color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
