package com.example.cashbookbd.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.Card as MaterialCard
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardElevation
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.ui.theme.appColors

/**
 * The app's `Card` — every card in every screen.
 *
 * Material's own filled card paints with `surfaceContainerHighest`, which here
 * is the *chip* step ([com.example.cashbookbd.ui.theme.BrandPalette.cardRaised]):
 * so cards came out as flat grey slabs, greyer than the fields sitting on them,
 * and ignored the palette's `card` colour altogether. This one draws what the
 * palette describes — the `card` fill with a hairline edge — which is what
 * lets a card read as a sheet on the backdrop in both themes.
 *
 * Screens import this name instead of Material's (the same arrangement as the
 * app's `Text`), so the look of a card is decided here and nowhere else. A
 * caller that needs a tinted or raised card still passes [colors]/[elevation].
 */
@Composable
fun Card(
    modifier: Modifier = Modifier,
    // v2: cards round more than the fields inside them.
    shape: Shape = com.example.cashbookbd.ui.theme.CardShape,
    colors: CardColors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surface,
    ),
    elevation: CardElevation = CardDefaults.cardElevation(),
    border: BorderStroke? = BorderStroke(1.dp, MaterialTheme.appColors.cardBorder),
    content: @Composable ColumnScope.() -> Unit,
) = MaterialCard(
    modifier = modifier,
    shape = shape,
    colors = colors,
    elevation = elevation,
    border = border,
    content = content,
)
