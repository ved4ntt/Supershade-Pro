package com.supershade.ui.shade.oneui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.supershade.domain.notification.model.NotificationAction

// ====================================================================================
// One UI 8.5 heads-up pop-up.
//  - Collapsed: a small pill (app icon, bold title, the text beside it on one line). Tap opens
//    the notification; swipe up hides it; swipe sideways dismisses it.
//  - Expanded (press and hold, or pull the pill down): a card with the full text and the
//    actions along the bottom ("Reply | Mark as read | Settings").
// Messages and urgent alerts get the iridescent pastel and a glow (drawn by the host card).
// ====================================================================================

/** The corner radius the host card must use for [OneUiHeadsUpBody], so the glow follows the shape. */
fun oneUiHeadsUpCorner(expanded: Boolean) = if (expanded) 30.dp else 40.dp

private fun Modifier.popupSurface(shape: Shape, fill: Brush, priority: Boolean): Modifier = this
    .clip(shape)
    .background(fill)
    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (priority) 0.40f else 0.12f), Color.Transparent)))
    .border(
        0.8.dp,
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.80f), Color.White.copy(alpha = 0.15f))),
        shape,
    )

@Composable
fun OneUiHeadsUpBody(
    title: String,
    text: String,
    appName: String,
    appIcon: ImageBitmap?,
    largeIcon: ImageBitmap?,
    priority: Boolean,
    actions: List<NotificationAction>,
    expanded: Boolean,
    onAction: (NotificationAction) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    lines: List<String> = emptyList(),
) {
    val t = oneUiTokens()
    val shape = RoundedCornerShape(oneUiHeadsUpCorner(expanded))
    val ink = if (priority || !t.dark) OneUiIridescent.Ink else Color.White
    val inkDim = ink.copy(alpha = 0.72f)
    val fill: Brush = if (priority) {
        OneUiIridescent.fill()
    } else {
        SolidColor(if (t.dark) Color(0xFF2B2B35).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.92f))
    }
    val heading = title.ifBlank { appName }

    if (!expanded) {
        // A small pill, like One UI 8.5's: about 36dp tall and only as wide as what it says.
        Row(
            modifier = modifier
                .widthIn(max = 310.dp)
                .popupSurface(shape, fill, priority)
                .padding(start = 6.dp, end = 16.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeadsUpIcon(appIcon, largeIcon, appName, ink, 26)
            Spacer(Modifier.width(9.dp))
            Text(
                text = heading,
                color = ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (text.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = text.replace('\n', ' '),
                    color = inkDim,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .popupSurface(shape, fill, priority),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 18.dp, top = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            HeadsUpIcon(appIcon, largeIcon, appName, ink, 42)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = heading,
                    color = ink,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (lines.size > 1) {
                    lines.takeLast(4).forEach { line ->
                        Text(
                            text = line,
                            color = inkDim,
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else if (text.isNotBlank()) {
                    Text(
                        text = text,
                        color = inkDim,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(0.8.dp)
                .padding(horizontal = 18.dp)
                .background(ink.copy(alpha = 0.14f))
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            val shown = actions.take(2)
            shown.forEachIndexed { index, action ->
                if (index > 0) PopupDivider(ink)
                ActionCell(action.label, ink) { onAction(action) }
            }
            if (shown.isNotEmpty()) PopupDivider(ink)
            ActionCell("Settings", ink) { onOpenSettings() }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.ActionCell(label: String, ink: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = ink,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}

@Composable
private fun PopupDivider(ink: Color) {
    Box(
        Modifier
            .width(0.8.dp)
            .fillMaxHeight()
            .padding(vertical = 14.dp)
            .background(ink.copy(alpha = 0.20f))
    )
}

@Composable
private fun HeadsUpIcon(appIcon: ImageBitmap?, largeIcon: ImageBitmap?, appName: String, ink: Color, sizeDp: Int) {
    val img = largeIcon ?: appIcon
    val shape = if (largeIcon != null) CircleShape else RoundedCornerShape((sizeDp / 3).dp)
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(shape),
        contentAlignment = Alignment.Center,
    ) {
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = null,
                contentScale = if (largeIcon != null) ContentScale.Crop else ContentScale.Fit,
                modifier = Modifier.size(sizeDp.dp),
            )
        } else {
            Box(
                Modifier
                    .size(sizeDp.dp)
                    .background(ink.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(appName.take(1).uppercase(), color = ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
