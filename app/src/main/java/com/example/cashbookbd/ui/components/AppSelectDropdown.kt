package com.example.cashbookbd.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.theme.BoxShape
import com.example.cashbookbd.ui.theme.appColors

/**
 * The shared [FieldFrame] anchor every dropdown field renders through, so a
 * picker's closed state is the same box as a typed [AppTextField]. Shows
 * [valueText], or [placeholder] in the muted colour when nothing is selected.
 *
 * @param trailingIcon defaults to the dropdown arrow; pass e.g. a spinner
 *   while options load.
 */
@Composable
fun DropdownAnchorField(
    label: String,
    valueText: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    FieldFrame(
        label = label,
        modifier = modifier,
        onClick = onClick,
        trailingIcon = trailingIcon ?: {
            Icon(
                Icons.Filled.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    ) {
        Text(
            text = valueText ?: placeholder,
            // Nothing picked yet reads as a hint, not as a value.
            style = if (valueText == null) fieldPlaceholderTextStyle() else fieldValueTextStyle(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * The app's non-searchable "pick one from a fixed list" dropdown — the shared
 * component for warehouse, variance type, branch/business type, role, etc. Kept
 * in one place so every such picker looks and behaves the same (see the OOP
 * component rule). For type-ahead server search use [SearchableSelectDropdown].
 *
 * The anchor is a [DropdownAnchorField] (a [FieldFrame]), so it shares the same
 * box as every other form field.
 *
 * @param options the choices; each option's [SelectorOption.label] is shown.
 * @param selected the current selection (drives the field text); null shows [placeholder].
 * @param onSelected called with the chosen option.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSelectDropdown(
    label: String,
    options: List<SelectorOption>,
    selected: SelectorOption?,
    onSelected: (SelectorOption) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placeholder: String = "",
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier.fillMaxWidth()) {
        DropdownAnchorField(
            label = label,
            valueText = selected?.label,
            placeholder = placeholder,
            onClick = { if (enabled && options.isNotEmpty()) expanded = true },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = AppMenuShape,
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = MenuDefaults.ShadowElevation,
            border = appMenuBorder(),
        ) {
            options.forEachIndexed { index, option ->
                AppMenuOption(
                    label = option.label,
                    selected = option.id == selected?.id,
                    showDivider = index < options.lastIndex,
                    onClick = { onSelected(option); expanded = false },
                )
            }
        }
    }
}

/*
 * THE OPEN LIST of every dropdown and searchable picker (design C): surface,
 * the 16dp box corner, a hairline between options, the picked option in the
 * soft action colour. AppSelectDropdown and both searchable dropdowns draw
 * their menus from the three pieces below, so the look is decided once.
 */

/** The corner of an open dropdown list. */
internal val AppMenuShape = com.example.cashbookbd.ui.theme.ControlShape

/** The hairline round an open list -- what separates it from the page, with the menu's own small shadow. */
@Composable
internal fun appMenuBorder() = BorderStroke(1.dp, MaterialTheme.appColors.cardBorder)

/**
 * One option in an open list: [label], an optional muted [sublabel] under it,
 * and any [detailLines] beneath that (the party's father/mobile/address, one
 * line each), at least 48dp tall. [selected] fills the row with the soft action
 * colour.
 */
@Composable
internal fun AppMenuOption(
    label: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    sublabel: String? = null,
    detailLines: List<String> = emptyList(),
    showDivider: Boolean = true,
) {
    val colors = MaterialTheme.appColors
    val ink = if (selected) colors.onActionSoft else MaterialTheme.colorScheme.onSurface
    val detailInk = if (selected) ink else MaterialTheme.colorScheme.onSurfaceVariant
    DropdownMenuItem(
        text = {
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!sublabel.isNullOrBlank()) {
                    Text(
                        text = sublabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = detailInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // Father / mobile / address under a party: read at a glance on
                // a phone, so a size up from the sublabel, and a long address
                // may take a second line.
                detailLines.forEach { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyMedium,
                        color = detailInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        onClick = onClick,
        modifier = if (selected) Modifier.background(colors.actionSoft) else Modifier,
    )
    if (showDivider) HorizontalDivider(color = colors.divider)
}

/** A non-clickable status row (keep typing / searching / error / nothing found) inside an open list. */
@Composable
internal fun AppMenuInfoRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
    }
}
