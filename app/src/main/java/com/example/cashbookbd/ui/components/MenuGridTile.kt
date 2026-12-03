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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.core.NavigationLabels
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.SmallShape
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.asTint
import com.example.cashbookbd.ui.theme.brand

/** True inside a Modern Menu grid cell: [MenuListRow] then draws a [MenuGridTile]. */
val LocalMenuTileMode = compositionLocalOf { false }

/**
 * Normal menu: the index of the group a row sits in -- Design C colours the
 * icon well per group ([menuWellColor]). Modern menu: the tile's position in
 * its card, so neighbours always differ. -1 outside a section menu.
 */
val LocalMenuTileIndex = compositionLocalOf { -1 }

/**
 * One Modern Menu tile: a vivid gradient square from the theme's colour cycle
 * with the white glyph (or the title's first letter) in it, and the name in up
 * to two centred lines under it. A disabled ("Coming soon") tile is dimmed and
 * cannot be tapped. Kept exactly as the owner knew it (2026-12-03).
 */
@Composable
fun MenuGridTile(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    // Walks the cycle by position: with four (or three) tiles to a row, the
    // tile beside and the tile below are never the same colour.
    val cycle = MaterialTheme.brand.customerCycle
    val position = LocalMenuTileIndex.current
    val tint = cycle[Math.floorMod(if (position >= 0) position else title.hashCode(), cycle.size)]
    val fg = MaterialTheme.brand.onGradient
    val label = NavigationLabels.of(title)
    val icon = MenuIcons.forTitle(title)

    // The badge sinks a little under the finger, then springs back.
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, label = "tilePress")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (enabled) Modifier.clickable(interactionSource = press, indication = null, onClick = onClick)
                else Modifier,
            )
            .alpha(if (enabled) 1f else 0.45f)
            .padding(top = 8.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .size(54.dp)
                // A soft glow in the tile's own hue lifts it off the card.
                .shadow(6.dp, TileShape, ambientColor = tint, spotColor = tint)
                .clip(TileShape)
                // Lit from the top-left: a lighter shade of the hue into a deeper one.
                .background(Brush.linearGradient(listOf(lerp(tint, Color.White, 0.18f), lerp(tint, Color.Black, 0.12f))))
                // A gloss on the upper half, fading out.
                .background(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.22f), 0.55f to Color.Transparent)),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(26.dp))
            } else {
                Text(
                    text = label.take(1).uppercase(),
                    color = fg,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = AppFontWeight.Bold,
                )
            }
        }
        Text(
            text = label,
            // 12/16 (the floor); a long name ("গ্রাহক সরবরাহকারী বিবরণী") takes a
            // third line rather than being cut.
            style = MaterialTheme.typography.labelMedium.copy(lineBreak = LineBreak.Paragraph),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 3,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

private val TileShape = RoundedCornerShape(16.dp)

/**
 * The colour of a group's icon wells: the brand teal for the first group, then
 * the theme's colour cycle, so neighbouring groups differ in both themes.
 */
@Composable
fun menuWellColor(group: Int): Color {
    if (group < 0) return MaterialTheme.appColors.action
    val cycle = listOf(MaterialTheme.brand.tertiary) + MaterialTheme.brand.customerCycle
    return cycle[group % cycle.size]
}

/**
 * The 36dp tinted well a menu row's glyph sits in — a flat wash of [tint] with
 * the glyph in full hue. One definition for section menus and the drawer.
 * [icon] defaults to the item's own glyph from [MenuIcons]; a title with none
 * shows its first letter.
 */
@Composable
fun MenuIconWell(
    title: String,
    tint: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = MenuIcons.forTitle(title),
    background: Color = tint.asTint(),
) {
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(SmallShape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        } else {
            Text(
                text = NavigationLabels.of(title).take(1),
                color = tint,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = AppFontWeight.SemiBold,
            )
        }
    }
}
