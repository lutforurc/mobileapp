package com.example.cashbookbd.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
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

/**
 * The index of the group a menu row sits in, provided by [SectionMenuList].
 * Design C colours the icon well per group ([menuWellColor]); -1 outside a
 * section menu takes the action teal.
 */
val LocalMenuTileIndex = compositionLocalOf { -1 }

/**
 * Kept so existing callers compile: design C has no tile grid, so a "tile" is
 * the same full-width [MenuListRow] every section menu draws.
 */
@Composable
fun MenuGridTile(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = MenuListRow(title = title, onClick = onClick, modifier = modifier, enabled = enabled)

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
