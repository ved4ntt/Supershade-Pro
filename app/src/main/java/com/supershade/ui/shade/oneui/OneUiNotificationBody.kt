package com.supershade.ui.shade.oneui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The content of a One UI 8.5 notification card (it replaces the app-name header row):
 * a bold title with the time beside it, the text under it, and a chevron on the right to expand.
 * The app name only appears once the card is expanded.
 *
 * Emitted into the card's icon row, so it adds the text column and the chevron as siblings of the icon.
 */
@Composable
fun RowScope.OneUiNotificationBody(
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
    /** Every message of the conversation; shown one per line once the card is expanded. */
    lines: List<String> = emptyList(),
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .weight(1f)
            .padding(top = 1.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                color = scheme.onSurface,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = time,
                color = scheme.onSurfaceVariant.copy(alpha = 0.80f),
                fontSize = 12.sp,
                maxLines = 1,
            )
            if (isPinned || isOngoing) {
                Spacer(Modifier.width(5.dp))
                Icon(
                    imageVector = Icons.Default.PushPin,
                    contentDescription = if (isPinned) "Pinned" else "Ongoing",
                    tint = scheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.size(12.dp),
                )
            }
            if (isVip) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Urgent",
                    tint = scheme.error,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
        if (expanded && appName.isNotBlank()) {
            Text(
                text = appName,
                color = scheme.onSurfaceVariant.copy(alpha = 0.70f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (expanded && lines.size > 1) {
            // Every message of the conversation, not just the newest.
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                lines.takeLast(12).forEach { line ->
                    Text(
                        text = line,
                        color = scheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else if (text.isNotBlank()) {
            Text(
                text = text,
                color = scheme.onSurfaceVariant,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                maxLines = if (expanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (canExpand) {
        val rotation by animateFloatAsState(
            targetValue = if (expanded) 180f else 0f,
            animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow),
            label = "oneUiChevron",
        )
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleExpand)
                .semantics {
                    contentDescription = if (expanded) "Collapse notification" else "Expand notification"
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer { rotationZ = rotation },
            )
        }
    }
}
