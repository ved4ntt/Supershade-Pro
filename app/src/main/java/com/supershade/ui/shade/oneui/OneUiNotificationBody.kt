package com.supershade.ui.shade.oneui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One UI-style notification content. The surrounding NotificationCard owns the glass
 * surface, app icon, click handling and notification actions; this composable only
 * renders the notification's text hierarchy and expand affordance.
 */
@Composable
fun OneUiNotificationBody(
    title: String,
    text: String,
    time: String,
    appName: String,
    expanded: Boolean,
    canExpand: Boolean,
    isPinned: Boolean,
    isOngoing: Boolean,
    isVip: Boolean,
    onToggleExpand: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onSurface
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    val hasStatus = isPinned || isOngoing || isVip

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .then(
                if (canExpand) Modifier.clickable(
                    role = Role.Button,
                    onClick = onToggleExpand,
                ) else Modifier
            )
            .animateContentSize()
            .padding(vertical = 1.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = appName,
                color = secondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )

            if (hasStatus) {
                Spacer(Modifier.width(6.dp))
                if (isPinned) {
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = "Pinned",
                        tint = secondary,
                        modifier = Modifier.size(12.dp),
                    )
                }
                if (isOngoing) StatusDot(Color(0xFF4598E8), "Ongoing notification")
                if (isVip) StatusDot(Color(0xFFE5A13A), "Priority notification")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 19.sp,
                maxLines = if (expanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = time,
                color = secondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            if (canExpand) {
                Spacer(Modifier.width(2.dp))
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse notification" else "Expand notification",
                    tint = secondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        if (text.isNotBlank()) {
            Text(
                text = text,
                color = secondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = if (expanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            // The full notification text is already shown above when expanded.
            Spacer(Modifier.size(1.dp))
        }
    }
}

@Composable
private fun StatusDot(color: Color, description: String) {
    Spacer(Modifier.width(4.dp))
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .then(Modifier),
    ) {
        androidx.compose.material3.Surface(
            modifier = Modifier.fillMaxWidth(),
            color = color,
            shape = CircleShape,
        ) {}
    }
}
