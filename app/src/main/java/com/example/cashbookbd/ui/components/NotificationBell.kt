package com.example.cashbookbd.ui.components

import com.example.cashbookbd.ui.theme.PillShape
import com.example.cashbookbd.ui.theme.asTint
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.AppShape
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cashbookbd.notifications.AppNotification
import com.example.cashbookbd.notifications.NotificationCenter
import com.example.cashbookbd.notifications.NotificationPreviewRow
import com.example.cashbookbd.notifications.NotificationTone
import com.example.cashbookbd.ui.theme.accents

/**
 * The top-bar notification center, mirroring the web's DropdownNotification: a
 * bell with an unread badge, opening a list of tone-coloured alerts. Tapping an
 * item opens its target (via [onOpen]); the ✕ marks it read (via [onDismiss]).
 */
@Composable
fun NotificationBell(
    state: NotificationCenter.State,
    onRefresh: () -> Unit,
    onOpen: (AppNotification) -> Unit,
    onDismiss: (AppNotification) -> Unit,
    modifier: Modifier = Modifier,
    /** The bell's colour; the shell passes the gradient's ink. */
    iconTint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onBackground,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        IconButton(
            onClick = {
                expanded = true
                onRefresh()
            },
        ) {
            BadgedBox(
                badge = {
                    if (state.totalCount > 0) {
                        Badge(
                            containerColor = MaterialTheme.appColors.danger,
                            contentColor = MaterialTheme.appColors.textOnAccent,
                        ) {
                            Text(if (state.totalCount > 99) "99+" else state.totalCount.toString())
                        }
                    }
                },
            ) {
                Icon(
                    imageVector = Icons.Filled.Notifications,
                    contentDescription = com.example.cashbookbd.ui.dashboard.bn("Notifications", "নোটিফিকেশন"),
                    // The bar's on-colour, so the bell matches the menu/refresh/
                    // avatar icons beside it instead of standing out in primary.
                    tint = iconTint,
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.width(340.dp),
        ) {
            NotificationHeader(
                totalCount = state.totalCount,
                isLoading = state.isLoading,
                onRefresh = onRefresh,
            )
            HorizontalDivider()

            when {
                state.isLoading && state.items.isEmpty() -> EmptyRow("Loading notifications…")
                state.items.isEmpty() -> EmptyRow(
                    text = "No important notification right now.",
                    // All clear — a green check so the empty inbox reads as good
                    // news rather than a dead end.
                    icon = Icons.Filled.CheckCircle,
                )
                else -> Column(modifier = Modifier.heightIn(max = 420.dp)) {
                    state.items.forEach { item ->
                        NotificationRow(
                            item = item,
                            onClick = {
                                expanded = false
                                onOpen(item)
                            },
                            onDismiss = { onDismiss(item) },
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationHeader(totalCount: Int, isLoading: Boolean, onRefresh: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The same badged-header look as Filter & Approval / Attendance List.
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(MaterialTheme.appColors.primaryTint, AppShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Notifications,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Notification Center",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = AppFontWeight.Bold,
            )
            Text(
                text = if (totalCount > 0) "$totalCount item(s) need attention" else "Everything looks clear",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onRefresh, enabled = !isLoading) {
            Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
        }
    }
}

@Composable
private fun EmptyRow(text: String, icon: ImageVector? = null) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (icon != null) {
            val green = MaterialTheme.appColors.success
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(green.asTint(), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = green,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NotificationRow(
    item: AppNotification,
    onClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = toneColor(item.tone)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clickable(onClick = onClick),
    ) {
        // The web card's accent stripe: a slim tone-coloured bar down the left.
        Box(
            modifier = Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(accent),
        )
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 4.dp, top = 10.dp, bottom = 10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(accent.asTint(), AppShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = toneIcon(item.tone),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = AppFontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    if (item.count > 0) {
                        Box(
                            modifier = Modifier
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    PillShape,
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = item.count.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = AppFontWeight.Bold,
                            )
                        }
                    }
                }
                if (item.message.isNotBlank()) {
                    // Larger, in the text colour, one paragraph per line, "quoted" words bold (web 820eef20).
                    noticeParagraphs(item.message).forEachIndexed { i, paragraph ->
                        Spacer(Modifier.height(if (i == 0) 4.dp else 8.dp))
                        androidx.compose.material3.Text(
                            text = paragraph,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                item.preview.forEach { row -> PreviewRow(row) }
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Dismiss ${item.title}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun PreviewRow(row: NotificationPreviewRow) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .background(MaterialTheme.appColors.cardMuted, AppShape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = AppFontWeight.SemiBold,
                maxLines = 1,
            )
            if (row.meta.isNotBlank()) {
                Text(
                    text = row.meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        if (row.value.isNotBlank()) {
            Text(
                text = row.value,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = AppFontWeight.Bold,
            )
        }
    }
}

@Composable
private fun toneColor(tone: NotificationTone): Color = when (tone) {
    NotificationTone.DANGER -> MaterialTheme.accents.red
    NotificationTone.WARNING -> MaterialTheme.accents.amber
    NotificationTone.INFO -> MaterialTheme.accents.blue
    NotificationTone.SUCCESS -> MaterialTheme.appColors.success
}

private fun toneIcon(tone: NotificationTone): ImageVector = when (tone) {
    NotificationTone.DANGER -> Icons.Filled.Warning
    NotificationTone.WARNING -> Icons.Filled.Warning
    NotificationTone.INFO -> Icons.Filled.Info
    NotificationTone.SUCCESS -> Icons.Filled.CheckCircle
}

/**
 * A notice's words as the reader should see them: a line break starts a new
 * paragraph, and a word in quotes ("CashBookBD") is set in bold. The server
 * sends plain text, so nothing here can carry markup in.
 */
internal fun noticeParagraphs(message: String): List<androidx.compose.ui.text.AnnotatedString> {
    val quoted = Regex("[\"\u201C][^\"\u201D]+[\"\u201D]")
    return message.split(Regex("\n+")).map { it.trim() }.filter { it.isNotEmpty() }.map { paragraph ->
        androidx.compose.ui.text.buildAnnotatedString {
            var at = 0
            quoted.findAll(paragraph).forEach { m ->
                append(paragraph.substring(at, m.range.first))
                pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold))
                append(m.value.substring(1, m.value.length - 1))
                pop()
                at = m.range.last + 1
            }
            append(paragraph.substring(at))
        }
    }
}
