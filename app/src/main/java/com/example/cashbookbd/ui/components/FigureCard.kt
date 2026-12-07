package com.example.cashbookbd.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.asTint

/**
 * One headline figure: its name, the number, and where there is one the
 * [working] that produced it. A square card like every other, with a bar of
 * its colour down the leading edge -- [tone] where the figure has a meaning
 * (absent, approved, arriving), the action colour otherwise. [lead] tints the
 * whole card for the one figure a screen wants read first. Lay them out with
 * [FigureRow] / [FigureGrid] so a row's cards share a width and a height.
 */
@Composable
fun FigureCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    working: String? = null,
    tone: Color? = null,
    lead: Boolean = false,
) {
    val colors = MaterialTheme.appColors
    val accent = tone ?: colors.action
    Card(
        modifier = modifier.fillMaxHeight(),
        colors = CardDefaults.cardColors(containerColor = if (lead) accent.asTint() else MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (lead) accent else colors.cardBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .drawBehind { drawRect(accent, size = Size(3.dp.toPx(), size.height)) }
                .padding(start = 13.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = AppFontWeight.Bold,
                color = tone ?: colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!working.isNullOrBlank()) {
                Text(
                    text = working,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** A row of [FigureCard]s (give each `Modifier.weight(1f)`), all as tall as the tallest. */
@Composable
fun FigureRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) = Row(
    modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    content = content,
)

/**
 * [items] as [FigureCard]s, [columns] to a row across the full width; a short
 * last row keeps the same card width instead of stretching.
 */
@Composable
fun <T> FigureGrid(items: List<T>, columns: Int, modifier: Modifier = Modifier, card: @Composable RowScope.(T) -> Unit) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(columns).forEach { row ->
            FigureRow {
                row.forEach { card(it) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
