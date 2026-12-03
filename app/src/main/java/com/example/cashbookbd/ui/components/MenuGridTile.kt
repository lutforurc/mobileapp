package com.example.cashbookbd.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import com.example.cashbookbd.ui.theme.brand
import com.example.cashbookbd.ui.theme.accents
import com.example.cashbookbd.ui.theme.asTint
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.core.NavigationLabels
import com.example.cashbookbd.ui.theme.AppFontWeight

/** True inside a Modern Menu grid cell: [MenuListRow] then draws a [MenuGridTile]. */
val LocalMenuTileMode = compositionLocalOf { false }

/**
 * A tile's position within its section, provided by the Modern grid. Colour
 * goes by position, so neighbours always differ — a hash of the title put
 * three pinks side by side. -1 outside a grid falls back to the title.
 */
val LocalMenuTileIndex = compositionLocalOf { -1 }

/**
 * One Modern Menu tile: the submenu's glyph on an [IconBadge], and its name in
 * up to two centred lines under it. A disabled ("Coming soon") tile is dimmed
 * and cannot be tapped.
 *
 * v2 (app-redesign-v2-plan.md): a soft wash with the glyph in colour, instead
 * of a vivid gradient square with a white glyph; and the colour says what the
 * item IS ([tileColor]) -- returns red, purchases amber, money in green --
 * falling back to the position cycle only for a title no rule recognises.
 */
@Composable
fun MenuGridTile(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val position = LocalMenuTileIndex.current
    val tint = tileColor(title, if (position >= 0) position else title.hashCode())
    val scheme = MaterialTheme.colorScheme
    val label = NavigationLabels.of(title)
    val icon = MenuIcons.forTitle(title)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .alpha(if (enabled) 1f else 0.45f)
            .padding(vertical = 8.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // The menu tile's badge: its hue as a soft diagonal wash (stronger at
        // the top-left, fading out), a hairline ring in the same hue, and the
        // rounded glyph in full hue -- lighter than a solid block, richer than
        // a flat tint.
        val badgeShape = RoundedCornerShape(16.dp)
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(badgeShape)
                .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.22f), tint.copy(alpha = 0.06f))))
                .border(1.dp, tint.copy(alpha = 0.22f), badgeShape),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
            } else {
                Text(
                    text = label.take(1).uppercase(),
                    color = tint,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = AppFontWeight.SemiBold,
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The tile's colour from what its title names. Order matters: "Sales Return"
 * must hit "return" before "sale", "Purchase Import" "import" before "purchase".
 * A title no rule recognises walks the theme's eight-colour cycle by position,
 * as every tile did before v2, so neighbours still differ.
 */
@Composable
private fun tileColor(title: String, position: Int): androidx.compose.ui.graphics.Color {
    val t = title.lowercase()
    val a = MaterialTheme.accents
    val teal = MaterialTheme.brand.tertiary
    // The accent blue is the brand's deep slate -- right for text, dull as a
    // tile wash. Tiles take the cycle's vivid blue instead (both themes carry one).
    val blue = MaterialTheme.brand.customerCycle.first()
    fun has(vararg words: String) = words.any { it in t }
    return when {
        has("return", "refund", "payment", "expense", "loss", "deduct") -> a.red
        has("import", "bank", "cheque", "transfer", "journal", "reconcil") -> blue
        has("receiv", "cash", "income", "collection", "advance") -> a.green
        has("purchase", "requisition", "order", "delivery", "stock", "product") -> a.amber
        has("sale", "invoice", "booking") -> teal
        has("report", "ledger", "statement", "register", "summary", "book", "ageing") -> a.purple
        has("employee", "customer", "staff", "member", "labour", "user", "party") -> a.rose
        else -> MaterialTheme.brand.customerCycle.let { it[Math.floorMod(position, it.size)] }
    }
}
