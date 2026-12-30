package com.example.cashbookbd.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * A tab in a TabRow. Material's own tab draws the picked and the other tabs in
 * the same colour (the row's content colour), so on the navy you could not
 * tell which tab was open (30 Dec 2026). The picked tab is the brand colour,
 * the others the page's ordinary ink -- not a grey.
 */
@Composable
fun AppTab(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    text: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    interactionSource: MutableInteractionSource? = null,
) {
    Tab(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        text = text,
        icon = icon,
        selectedContentColor = MaterialTheme.colorScheme.primary,
        unselectedContentColor = MaterialTheme.colorScheme.onSurface,
        interactionSource = interactionSource,
    )
}
