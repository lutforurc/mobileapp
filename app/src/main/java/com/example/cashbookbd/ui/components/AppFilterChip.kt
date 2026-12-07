package com.example.cashbookbd.ui.components

import androidx.compose.material3.FilterChip as MaterialFilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.cashbookbd.ui.theme.ControlShape

/**
 * The app's `FilterChip` — the row of choices above a list (All / Draft / Sent).
 *
 * Square, like the inputs and buttons beside it (owner, 2026-12-07). Material's
 * chip takes its corner from the theme's `small` slot, which other components
 * share, so the corner is pinned here instead. Screens import this name instead
 * of Material's, the same arrangement as the app's `Card` and `Text`.
 */
@Composable
fun FilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: SelectableChipColors = FilterChipDefaults.filterChipColors(),
) = MaterialFilterChip(
    selected = selected,
    onClick = onClick,
    label = label,
    modifier = modifier,
    enabled = enabled,
    shape = ControlShape,
    colors = colors,
)
