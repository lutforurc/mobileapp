package com.example.cashbookbd.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.core.NavigationLabels
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.appColors

/**
 * One tappable row in a section-home list — the "Customers", "Sales", "Reports"
 * entry that opens a screen. The single definition every section menu draws.
 *
 * Design C: a flat full-width row at least 48dp high — the item's own glyph in
 * a tinted [MenuIconWell] coloured by its group, the label, an optional muted
 * [subtitle], a chevron (dropped when [trailing] is false, e.g. an "available
 * on the web" entry) and a hairline under it. No card, no shadow.
 *
 * A disabled row is dimmed and not clickable rather than hidden, so the user can
 * still see the feature exists.
 */
@Composable
fun MenuListRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
    trailing: Boolean = true,
) {
    if (LocalMenuTileMode.current) {
        MenuGridTile(title = title, onClick = onClick, enabled = enabled, modifier = modifier)
        return
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = ScreenGutter, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MenuIconWell(
                title = title,
                tint = menuWellColor(LocalMenuTileIndex.current),
                modifier = Modifier.alpha(if (enabled) 1f else 0.45f),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = NavigationLabels.of(title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.appColors.textMuted
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = NavigationLabels.of(subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.appColors.textMuted,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (trailing) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.appColors.textMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        // Hairline starts under the label, past the icon well (36 + 12 gap).
        HorizontalDivider(
            modifier = Modifier.padding(start = ScreenGutter + 48.dp, end = ScreenGutter),
            color = MaterialTheme.appColors.divider,
        )
    }
}
