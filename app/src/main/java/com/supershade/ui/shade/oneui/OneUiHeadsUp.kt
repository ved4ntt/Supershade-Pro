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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.supershade.domain.notification.model.NotificationAction

// ====================================================================================
// One UI 8.5 heads-up pop-up. A compact pill: app icon, bold title, the text beside it on
// one line. Messages and urgent alerts get the iridescent pastel (and a glow, drawn by the
// host card); notifications with actions grow into a card with a divider and the actions
// along the bottom ("Reply | Like").
// ====================================================================================

/** The corner radius the host card must use for [OneUiHeadsUpBody], so the glow follows the shape. */
fun oneUiHeadsUpCorner(hasActions: Boolean) = if (hasActions) 32.dp else 40.dp

@Composable
fun OneUiHeadsUpBody(
    title: String,
    text: String,
    appName: String,
    appIcon: ImageBitmap?,
    largeIcon: ImageBitmap?,
    priority: Boolean,
    actions: List<NotificationAction>,
    onAction: (NotificationAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = oneUiTokens()
    val shape = RoundedCornerShape(oneUiHeadsUpCorner(actions.isNotEmpty()))
    val ink = if (priority || !t.dark) OneUiIridescent.Ink else Color.White
    val inkDim = ink.copy(alpha = 0.72f)
    val fill: Brush = if (priority) {
        OneUiIridescent.fill()
    } else {
        SolidColor(if (t.dark) Color(0xFF2B2B35).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.90f))
    }
    val oneLine = actions.isEmpty() && text.isNotBlank() && title.length <= 26 && text.length <= 34

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fill)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (priority) 0.40f else 0.12f), Color.Transparent)))
            .border(
                0.8.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.80f), Color.White.copy(alpha = 0.15f))),
                shape,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 20.dp, top = if (oneLine) 10.dp else 12.dp, bottom = if (oneLine) 10.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeadsUpIcon(appIcon, largeIcon, appName, ink)
            Spacer(Modifier.width(12.dp))
            if (oneLine) {
                Text(
                    text = title,
                    color = ink,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = text,
                    color = inkDim,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            } else {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title.ifBlank { appName },
                        color = ink,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (text.isNotBlank()) {
                        Text(
                            text = text,
                            color = inkDim,
                            fontSize = 14.sp,
                            lineHeight = 19.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (actions.isNotEmpty()) {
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
                    .height(50.dp),
            ) {
                actions.take(3).forEachIndexed { index, action ->
                    if (index > 0) {
                        Box(
                            Modifier
                                .width(0.8.dp)
                                .fillMaxHeight()
                                .padding(vertical = 14.dp)
                                .background(ink.copy(alpha = 0.20f))
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onAction(action) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = action.label,
                            color = ink,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeadsUpIcon(appIcon: ImageBitmap?, largeIcon: ImageBitmap?, appName: String, ink: Color) {
    val img = largeIcon ?: appIcon
    val shape = if (largeIcon != null) CircleShape else RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(shape),
        contentAlignment = Alignment.Center,
    ) {
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = null,
                contentScale = if (largeIcon != null) ContentScale.Crop else ContentScale.Fit,
                modifier = Modifier.size(42.dp),
            )
        } else {
            Box(
                Modifier
                    .size(42.dp)
                    .background(ink.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(appName.take(1).uppercase(), color = ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
