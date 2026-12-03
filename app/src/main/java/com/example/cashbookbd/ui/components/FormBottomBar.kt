package com.example.cashbookbd.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.Spacing
import com.example.cashbookbd.ui.theme.appColors

/**
 * The bar every entry form ends in (design C): pinned under the scrolling
 * fields, so Save is always under the thumb and never somewhere in the middle
 * of the form.
 *
 * Put it as the last child of the sheet's column, after a `weight(1f)` scroll
 * area. It lifts itself above the keyboard and the system navigation bar.
 *
 * @param summary the figure that matters while saving — [FormBarFigure]
 *   ("Due 45,000") — on the left; omit it and [action] takes the whole bar.
 * @param action the form's primary button(s); given the remaining width, so
 *   pass `Modifier.fillMaxWidth()` to the button.
 */
@Composable
fun FormBottomBar(
    modifier: Modifier = Modifier,
    summary: (@Composable RowScope.() -> Unit)? = null,
    action: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
            .imePadding(),
    ) {
        HorizontalDivider(color = MaterialTheme.appColors.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ScreenGutter, vertical = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            summary?.invoke(this)
            Box(modifier = Modifier.weight(1f)) { action() }
        }
    }
}

/**
 * The usual [FormBottomBar] summary: a small caption over one strong figure.
 * A caption alone (blank [value]) is how a form says what Save still needs.
 */
@Composable
fun FormBarFigure(label: String, value: String, modifier: Modifier = Modifier) {
    // Capped so a long figure or hint never squeezes the Save button away.
    Column(modifier = modifier.widthIn(max = 168.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.appColors.textMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (value.isNotBlank()) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = AppFontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The one figure a form's blue zone carries (design C): the running total,
 * large, with a quiet caption beside it. Goes in `HeroSheet`'s `hero` slot.
 */
@Composable
fun FormHeroFigure(figure: String, caption: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenGutter)
            .padding(bottom = Spacing.lg),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Text(
            text = figure,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = AppFontWeight.Bold,
            color = MaterialTheme.appColors.onHeroZone,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = caption,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.appColors.onHeroZoneMuted,
            maxLines = 1,
        )
    }
}
