package com.example.cashbookbd.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cashbookbd.core.MenuStylePref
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
fun SectionHeading(title: String, modifier: Modifier = Modifier, major: Boolean = false) {
    Box(
        modifier = modifier.fillMaxWidth().heightIn(min = if (major) 40.dp else 32.dp).padding(bottom = 4.dp),
        contentAlignment = Alignment.BottomStart,
    ) {
        // major: a web `divider:` above tab-group headings (HRM's "Attendance").
        Text(
            text = title,
            style = if (major) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelLarge,
            fontWeight = AppFontWeight.SemiBold,
            color = if (major) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * The one body every section-home screen draws: its already-permission-filtered
 * [items] under the web's [MenuGroups] headings, or — once the user has
 * arranged the menu ([arranged]) — in their saved order under their saved
 * headings ([com.example.cashbookbd.navigation.WebMenuIds.arrangedRows]), exactly as the
 * web switches between its `SIDEBAR_SUB_DEFAULTS` and the user's own order.
 *
 * Normal menu (Design C): one list of full-width rows on the white sheet, each
 * group's icon wells in that group's colour (see [LocalMenuTileIndex]).
 * Modern menu ([MenuStylePref], account menu): [ModernMenuGrid].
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
    // An arranged menu keeps the web's headings: its saved dividers and tab-group names.
    val context = LocalContext.current
    val subPrefs by remember { com.example.cashbookbd.di.ServiceLocator.provideMenuPreferencesRepository(context) }
        .subState.collectAsStateWithLifecycle()
    val rows: List<MenuGroups.Row<T>> = remember(menuId, items, arranged, subPrefs) {
        if (arranged) com.example.cashbookbd.navigation.WebMenuIds.arrangedRows(menuId, items, subPrefs, keyOf)
        else MenuGroups.rows(menuId, items, keyOf)
    }

    val modern by MenuStylePref.modern(LocalContext.current).collectAsStateWithLifecycle()
    if (modern) {
        ModernMenuGrid(rows, modifier, itemContent)
        return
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
                            major = row.major,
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

/**
 * Modern Menu: every heading's items in one card, as a grid of tiles. Items
 * before the first heading (or a user-arranged flat list) share an untitled card.
 */
@Composable
private fun <T> ModernMenuGrid(
    rows: List<MenuGroups.Row<T>>,
    modifier: Modifier,
    itemContent: @Composable (T) -> Unit,
) {
    val sections = remember(rows) {
        val out = mutableListOf<Pair<String?, MutableList<T>>>()
        val major = HashSet<Int>()
        rows.forEach { row ->
            when (row) {
                is MenuGroups.Row.Heading -> {
                    if (row.major) major += out.size
                    out += row.title to mutableListOf()
                }
                is MenuGroups.Row.Entry -> {
                    if (out.isEmpty()) out += null to mutableListOf()
                    out.last().second += row.item
                }
            }
        }
        // A section heading with no rows of its own still shows, as a bare title.
        out.filterIndexed { i, it -> it.second.isNotEmpty() || i in major }
    }
    val columns = if (LocalConfiguration.current.screenWidthDp < 360) 3 else 4

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .clip(SheetShape)
            .background(MaterialTheme.colorScheme.surface),
        contentPadding = PaddingValues(start = ScreenGutter, end = ScreenGutter, top = 10.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        sections.forEachIndexed { index, (title, items) ->
            if (items.isEmpty()) {
                item(key = "s$index") { SectionHeading(NavigationLabels.of(title.orEmpty()), major = true) }
                return@forEachIndexed
            }
            item(key = "s$index") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
                        if (title != null) {
                            Text(
                                text = NavigationLabels.of(title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = AppFontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
                            )
                        }
                        CompositionLocalProvider(LocalMenuTileMode provides true) {
                            items.chunked(columns).forEachIndexed { lineIndex, line ->
                                Row(Modifier.fillMaxWidth()) {
                                    line.forEachIndexed { i, item ->
                                        Box(Modifier.weight(1f)) {
                                            CompositionLocalProvider(
                                                LocalMenuTileIndex provides lineIndex * columns + i,
                                            ) { itemContent(item) }
                                        }
                                    }
                                    // Keep a short last row's tiles the same width as the rest.
                                    repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
