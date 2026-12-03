package com.example.cashbookbd.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.cashbookbd.ui.reports.model.BranchOption
import com.example.cashbookbd.ui.reports.model.SelectorOption

/**
 * The app's one branch picker — every report filter and form that asks
 * "which branch?" draws this, so its look and wording are decided here.
 *
 * It shows whatever list it is given; which branches a user may pick (all of
 * the company's for Head Office, only their own otherwise) is decided once in
 * `ReportRepository.getBranches`.
 *
 * Built on [AppSelectDropdown], so it wears the same frame, corners and menu
 * as every other dropdown.
 */
@Composable
fun BranchDropdown(
    branches: List<BranchOption>,
    selected: BranchOption?,
    isLoading: Boolean,
    onSelected: (BranchOption) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Select Branch",
) {
    AppSelectDropdown(
        label = label,
        options = branches.map { SelectorOption(it.id.toString(), it.name) },
        selected = selected?.let { SelectorOption(it.id.toString(), it.name) },
        onSelected = { option ->
            branches.firstOrNull { it.id.toString() == option.id }?.let(onSelected)
        },
        modifier = modifier,
        placeholder = if (isLoading) "Loading branches…" else "Select Branch",
    )
}
