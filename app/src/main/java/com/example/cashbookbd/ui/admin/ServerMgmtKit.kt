package com.example.cashbookbd.ui.admin

import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.PillShape
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.muted
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * What the Server Management screens share: the web's tenantKit (gradient
 * cards, badges, avatar, "5 min ago", call/WhatsApp) drawn natively, with the
 * web's own Tailwind colours so both read the same.
 */

internal val SmGood = Color(0xFF059669)
internal val SmWarn = Color(0xFFD97706)
internal val SmBad = Color(0xFFE11D48)
internal val SmInfo = Color(0xFF2563EB)

private val Hues = listOf(
    Color(0xFF2563EB), Color(0xFF059669), Color(0xFF7C3AED), Color(0xFFD97706),
    Color(0xFFE11D48), Color(0xFF0891B2), Color(0xFFC026D3),
)

/** The same name always gets the same colour (the web's `hue`). */
internal fun smHue(text: String): Color = Hues[text.sumOf { it.code } % Hues.size]

/** A gradient pair, named by the web's Tailwind classes. */
internal data class SmGradient(val from: Color, val to: Color)

internal object SmGradients {
    val Emerald = SmGradient(Color(0xFF10B981), Color(0xFF0D9488))
    val Amber = SmGradient(Color(0xFFF59E0B), Color(0xFFEA580C))
    val Blue = SmGradient(Color(0xFF3B82F6), Color(0xFF4F46E5))
    val Violet = SmGradient(Color(0xFF8B5CF6), Color(0xFFC026D3))
    val Cyan = SmGradient(Color(0xFF06B6D4), Color(0xFF0284C7))
    val Rose = SmGradient(Color(0xFFF43F5E), Color(0xFFDC2626))
    val Lime = SmGradient(Color(0xFF84CC16), Color(0xFF16A34A))
    val Sky = SmGradient(Color(0xFF0EA5E9), Color(0xFF1D4ED8))
}

private val serverTime = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
private val shownTime = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.US)

private fun parse(value: String): Date? = runCatching { synchronized(serverTime) { serverTime.parse(value.replace('T', ' ').take(19)) } }.getOrNull()

internal fun smWhen(value: String): String =
    parse(value)?.let { synchronized(shownTime) { shownTime.format(it) } } ?: "-"

/** "5 min ago" beside the exact time: how long ago is what the eye looks for. */
internal fun smAgo(value: String): String {
    val at = parse(value) ?: return ""
    val min = ((System.currentTimeMillis() - at.time) / 60000).coerceAtLeast(0)
    return when {
        min < 1 -> "just now"
        min < 60 -> "$min min ago"
        min < 1440 -> "${min / 60} h ago"
        else -> "${min / 1440} d ago"
    }
}

/** yyyy-MM-dd → dd/MM/yyyy. */
internal fun smDay(value: String): String =
    if (value.isBlank()) "-" else value.take(10).split('-').reversed().joinToString("/")

internal fun smToday(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

@Composable
internal fun SmGradientCard(
    label: String,
    value: String,
    gradient: SmGradient,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(gradient.from, gradient.to)))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(value, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp, maxLines = 1)
    }
}

/** Cards, two to a row. */
@Composable
internal fun SmCardGrid(cards: List<Triple<String, String, SmGradient>>, onOpen: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        cards.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                pair.forEach { (label, value, g) ->
                    SmGradientCard(label, value, g, Modifier.weight(1f)) { onOpen(label) }
                }
                if (pair.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun SmPill(text: String, color: Color, icon: androidx.compose.ui.graphics.vector.ImageVector? = null) {
    Row(
        Modifier
            .clip(PillShape)
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) androidx.compose.material3.Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** A client name as a badge, coloured by name. */
@Composable
internal fun SmBadge(text: String) = SmPill(text.uppercase(), smHue(text))

@Composable
internal fun SmAvatar(name: String, live: Boolean = false) {
    val tone = smHue(name)
    Box(contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(tone.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(name.trim().take(2).uppercase(), color = tone, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        if (live) {
            Box(
                Modifier.align(Alignment.BottomEnd).size(12.dp).clip(CircleShape)
                    .background(MaterialTheme.appColors.card).padding(2.dp).clip(CircleShape).background(SmGood),
            )
        }
    }
}

/** Call and WhatsApp. A Bangladeshi number written 01... needs 88 in front for WhatsApp. */
@Composable
internal fun SmContact(phone: String) {
    val digits = phone.filter { it.isDigit() }
    if (digits.isEmpty()) return
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SmAction("Call", SmInfo) { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits"))) }
        SmAction("WhatsApp", SmGood) {
            val number = if (digits.startsWith("0")) "88$digits" else digits
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$number")))
        }
    }
}

@Composable
internal fun SmAction(text: String, color: Color, onClick: () -> Unit) {
    Text(
        text,
        color = color,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(PillShape)
            .clickable(onClick = onClick)
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** The tab strip: a filled chip for the open tab. */
@Composable
internal fun SmTabs(names: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        names.forEach { name ->
            val on = name == selected
            Text(
                name,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (on) Color.White else MaterialTheme.appColors.text,
                maxLines = 1,
                modifier = Modifier
                    .clip(PillShape)
                    .clickable { onSelect(name) }
                    .background(if (on) MaterialTheme.appColors.action else MaterialTheme.appColors.cardRaised)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

/** One row of the list: a card with the left avatar slot and free content. */
@Composable
internal fun SmRowCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.appColors.card)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
internal fun SmMuted(text: String, size: Int = 12) =
    Text(text, color = MaterialTheme.appColors.textMuted, fontSize = size.sp)

@Composable
internal fun SmSeen(value: String) {
    Column {
        Text(smAgo(value).ifBlank { "-" }, fontWeight = FontWeight.Medium, fontSize = 13.sp)
        if (value.isNotBlank()) SmMuted(smWhen(value), 11)
    }
}

/** Name beside avatar, with a free line under it. */
@Composable
internal fun SmPerson(name: String, sub: String = "", live: Boolean = false, trailing: @Composable () -> Unit = {}) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SmAvatar(name.ifBlank { "-" }, live)
        Column(Modifier.weight(1f)) {
            Text(name.ifBlank { "-" }, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            if (sub.isNotBlank()) SmMuted(sub)
        }
        trailing()
    }
}

/** A table column: heading, width, and how one row draws in it. */
internal class SmCol(
    val title: String,
    val width: androidx.compose.ui.unit.Dp,
    val cell: @Composable (com.google.gson.JsonObject) -> Unit,
)

/**
 * The web's table: a coloured heading row, alternate rows tinted, a "#" column.
 * One horizontal scroll carries the heading and every row together; the page's
 * own list scrolls it vertically.
 */
@Composable
internal fun SmTable(cols: List<SmCol>, rows: List<com.google.gson.JsonObject>, startIndex: Int = 0) {
    val colors = MaterialTheme.appColors
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .horizontalScroll(rememberScrollState()),
    ) {
        Column {
            Row(Modifier.background(colors.action), verticalAlignment = Alignment.CenterVertically) {
                SmCell(40.dp, 44.dp) { Text("#", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                cols.forEach { c ->
                    SmCell(c.width, 44.dp) {
                        Text(c.title.uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
            rows.forEachIndexed { i, r ->
                Row(
                    Modifier.background(if (i % 2 == 0) colors.card else colors.cardRow),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SmCell(40.dp) { SmMuted("${startIndex + i + 1}") }
                    cols.forEach { c -> SmCell(c.width) { c.cell(r) } }
                }
            }
        }
    }
}

@Composable
private fun SmCell(width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp = 64.dp, content: @Composable () -> Unit) {
    Box(Modifier.size(width = width, height = height).padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
        content()
    }
}

/** A small round icon button for the Action column. */
@Composable
internal fun SmIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(32.dp).clip(CircleShape).background(color.copy(alpha = 0.14f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Icon(icon, contentDescription = description, tint = color, modifier = Modifier.size(18.dp))
    }
}

/** Call and WhatsApp as icon buttons (01... needs 88 in front for WhatsApp). */
@Composable
internal fun SmContactIcons(phone: String) {
    val digits = phone.filter { it.isDigit() }
    if (digits.isEmpty()) return
    val context = LocalContext.current
    SmIconButton(Icons.Rounded.Call, SmInfo, "Call") {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits")))
    }
    SmIconButton(Icons.Rounded.Chat, SmGood, "WhatsApp") {
        val number = if (digits.startsWith("0")) "88$digits" else digits
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$number")))
    }
}

/** A count: coloured when above zero, grey at zero. */
@Composable
internal fun SmCount(value: String, color: Color) {
    if ((value.toIntOrNull() ?: 0) == 0) SmMuted("0", 13) else SmPill(value, color)
}

/** The web's pager: rows per page (10/20/50/100), "a-b of n", Previous / Next. */
@Composable
internal fun SmPaged(cols: List<SmCol>, rows: List<com.google.gson.JsonObject>, resetKey: Any) {
    var per by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(20) }
    var page by androidx.compose.runtime.saveable.rememberSaveable(resetKey, per) { androidx.compose.runtime.mutableStateOf(1) }
    val pages = maxOf(1, (rows.size + per - 1) / per)
    val current = page.coerceIn(1, pages)
    val from = (current - 1) * per
    val to = minOf(from + per, rows.size)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SmTable(cols, rows.subList(from, to), startIndex = from)
        SmTabs(listOf("10", "20", "50", "100"), per.toString()) { per = it.toInt() }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            SmMuted("${from + 1}-$to of ${rows.size}")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (current > 1) SmAction("Previous", SmInfo) { page = current - 1 }
                SmMuted("$current / $pages")
                if (current < pages) SmAction("Next", SmInfo) { page = current + 1 }
            }
        }
    }
}
