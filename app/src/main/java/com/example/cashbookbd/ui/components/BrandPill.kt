package com.example.cashbookbd.ui.components

import com.example.cashbookbd.ui.theme.PillShape
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.AppFontWeight
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * A rounded status badge — "Active", "This device".
 *
 * Design C: fully round, flat, in the soft action pair (`actionSoft` /
 * `onActionSoft`) — a solid fill with its own dark ink, not a translucent wash,
 * so the badge stays legible wherever it is dropped, in both themes.
 *
 * [compact] is the smaller badge that sits inside a row of text rather than
 * beside a heading.
 */
@Composable
fun BrandPill(
    text: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Surface(
        modifier = modifier,
        shape = PillShape,
        color = MaterialTheme.appColors.actionSoft,
        contentColor = MaterialTheme.appColors.onActionSoft,
    ) {
        Text(
            text = text,
            style = if (compact) {
                MaterialTheme.typography.labelSmall
            } else {
                MaterialTheme.typography.labelLarge
            },
            fontWeight = AppFontWeight.Bold,
            modifier = Modifier.padding(
                if (compact) {
                    PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                } else {
                    PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                },
            ),
        )
    }
}
