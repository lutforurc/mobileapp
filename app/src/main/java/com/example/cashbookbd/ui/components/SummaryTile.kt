package com.example.cashbookbd.ui.components

import com.example.cashbookbd.ui.theme.SmallShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The little figure block the reports put above their tables — the Debit/Credit
 * totals, the Gross Profit strip, the Net Profit/Loss band.
 *
 * Design C: figures are a strip of numbers, not boxed tiles — so the tile has
 * no fill, no border and no shadow. Placed in a row (with dividers between, if
 * the screen wants them) several of them read as one strip on the sheet. It is
 * still a [Surface] so `LocalContentColor` becomes `onSurface` inside.
 *
 * Callers keep their own inner layout and pass spacing through [modifier] /
 * [contentPadding]; the tile only owns the padding and the ink.
 */

/** Only what a caller's own `background`/`clickable` on the tile clips to. */
private val TileShape = SmallShape

/** The padding the report summary boxes settled on. */
private val TilePadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)

/** A stacked tile — a label over its value. */
@Composable
fun SummaryTile(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = TilePadding,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = TileShape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/** The same tile laid out across the width — a label at one end, a figure at the other. */
@Composable
fun SummaryTileRow(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = TilePadding,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    content: @Composable RowScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = TileShape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(contentPadding),
            horizontalArrangement = horizontalArrangement,
            verticalAlignment = verticalAlignment,
            content = content,
        )
    }
}
