package com.example.cashbookbd.ui.components

import androidx.compose.foundation.background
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
 * One Modern Menu tile: the submenu's glyph on a soft rounded square, and its
 * name in up to two centred lines under it. A disabled ("Coming soon") tile is
 * dimmed and cannot be tapped. The square takes a vivid colour from
 * [com.example.cashbookbd.ui.theme.BrandPalette.customerCycle] and draws a white glyph on it.
 */
@Composable
fun MenuGridTile(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    // Walks the theme's eight-colour cycle by position: with four (or three)
    // tiles to a row, the tile beside and the tile below are never the same.
    val cycle = MaterialTheme.brand.customerCycle
    val position = LocalMenuTileIndex.current
    val tint = cycle[Math.floorMod(if (position >= 0) position else title.hashCode(), cycle.size)]
    val fg = MaterialTheme.brand.onGradient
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
        Box(
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(tint, tint.copy(alpha = 0.7f)))),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(28.dp))
            } else {
                Text(
                    text = label.take(1).uppercase(),
                    color = fg,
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
