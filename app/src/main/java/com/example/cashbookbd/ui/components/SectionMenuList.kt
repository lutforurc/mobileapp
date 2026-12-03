package com.example.cashbookbd.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.core.NavigationLabels
import com.example.cashbookbd.navigation.MenuGroups
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.SheetShape

/**
 * A menu group's title inside a section-home screen — the web sidebar's
 * `divider:<key>:<Label>`. Design C: a quiet muted label sitting at the bottom
 * of a 32dp band, no rule under it (the rows carry their own hairlines).
 */
@Composable
fun SectionHeading(title: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth().heightIn(min = 32.dp).padding(bottom = 4.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = AppFontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * The one body every section-home screen draws: its already-permission-filtered
 * [items] under the web's [MenuGroups] headings, or — once the user has
 * arranged the menu ([arranged]) — in their saved flat order, exactly as the
 * web switches between its `SIDEBAR_SUB_DEFAULTS` and the user's own order.
 *
 * Design C: one list of full-width rows on the white sheet, each group's icon
 * wells in that group's colour (see [LocalMenuTileIndex]). There is no tile
 * grid any more, so the old Modern/Classic menu style no longer changes this.
 */
@Composable
fun <T> SectionMenuList(
    menuId: String,
    items: List<T>,
    keyOf: (T) -> String,
    arranged: Boolean,
    modifier: Modifier = Modifier,
    itemContent: @Composable (T) -> Unit,
) {
    val rows: List<MenuGroups.Row<T>> = remember(menuId, items, arranged) {
        if (arranged) items.map { MenuGroups.Row.Entry(it) }
        else MenuGroups.rows(menuId, items, keyOf)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            // The sheet itself: invisible if the shell already draws one.
            .clip(SheetShape)
            .background(MaterialTheme.colorScheme.surface),
        contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp),
    ) {
        var group = -1
        rows.forEachIndexed { index, row ->
            when (row) {
                is MenuGroups.Row.Heading -> {
                    group++
                    item(key = "h$index") {
                        SectionHeading(
                            NavigationLabels.of(row.title),
                            Modifier.padding(horizontal = ScreenGutter),
                        )
                    }
                }
                is MenuGroups.Row.Entry -> {
                    // Items before the first heading (or an arranged flat list) share group 0.
                    val wellGroup = maxOf(group, 0)
                    item(key = "i$index") {
                        CompositionLocalProvider(LocalMenuTileIndex provides wellGroup) {
                            itemContent(row.item)
                        }
                    }
                }
            }
        }
    }
}
