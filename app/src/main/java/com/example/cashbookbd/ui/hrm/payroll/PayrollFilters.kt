package com.example.cashbookbd.ui.hrm.payroll

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.ui.components.AppMenuOption
import com.example.cashbookbd.ui.components.AppMenuShape
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.DropdownAnchorField
import com.example.cashbookbd.ui.components.appMenuBorder
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.theme.Spacing

/**
 * The web's Department dropdown and Designation Level multi-select, side by
 * side (SalarySheetGenerate.tsx:1097-1115, FestivalBonusGenerate.tsx:426-445).
 * A blank department is "All Department"; no level picked is every level.
 */
@Composable
fun PayrollFilterFields(
    options: PayrollFilterOptions,
    departmentId: String,
    levelIds: List<String>,
    onDepartmentSelected: (String) -> Unit,
    onLevelsChanged: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val departments = listOf(SelectorOption("", "All Department")) + options.departments
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.field)) {
        Column(modifier = Modifier.weight(1f)) {
            AppSelectDropdown(
                label = "Department",
                options = departments,
                selected = departments.firstOrNull { it.id == departmentId },
                onSelected = { onDepartmentSelected(it.id) },
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            LevelMultiSelect(
                options = options.levels,
                selectedIds = levelIds,
                onChanged = onLevelsChanged,
            )
        }
    }
}

/** A dropdown whose options tick on and off; the list stays open while picking. */
@Composable
private fun LevelMultiSelect(
    options: List<SelectorOption>,
    selectedIds: List<String>,
    onChanged: (List<String>) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val picked = options.filter { it.id in selectedIds }
    Box(modifier = Modifier.fillMaxWidth()) {
        DropdownAnchorField(
            label = "Designation Level",
            valueText = picked.takeIf { it.isNotEmpty() }?.joinToString(", ") { it.label },
            placeholder = "All Levels",
            onClick = { if (options.isNotEmpty()) expanded = true },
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
                val on = option.id in selectedIds
                AppMenuOption(
                    label = (if (on) "✓ " else "") + option.label,
                    selected = on,
                    showDivider = index < options.lastIndex,
                    onClick = {
                        onChanged(if (on) selectedIds - option.id else selectedIds + option.id)
                    },
                )
            }
        }
    }
}
