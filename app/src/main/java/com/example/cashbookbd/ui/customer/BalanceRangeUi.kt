package com.example.cashbookbd.ui.customer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.R
import com.example.cashbookbd.core.LocalDigits
import com.example.cashbookbd.ui.components.AppDialog
import com.example.cashbookbd.ui.components.AppTextField
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.appColors

/**
 * The ▾ at the search box's end: the branch's balance ranges, and — for whoever
 * may edit customers — "Arrange list…".
 */
@Composable
fun BalanceRangeMenuButton(
    ranges: List<BalanceRange>,
    canEdit: Boolean,
    onPick: (expression: String) -> Unit,
    onArrange: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = stringResource(R.string.balance_ranges_button),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ranges.forEach { range ->
                DropdownMenuItem(
                    text = { Text(range.name) },
                    onClick = {
                        expanded = false
                        onPick(BalanceRanges.expression(range))
                    },
                )
            }
            if (canEdit) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(R.string.balance_ranges_arrange),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    onClick = {
                        expanded = false
                        onArrange()
                    },
                )
            }
        }
    }
}

/** The Arrange list editor: name/from/to rows, add, delete, move, reset, save. */
@Composable
fun BalanceRangeEditor(
    initial: List<BalanceRange>,
    isSaving: Boolean,
    serverError: String?,
    onSave: (List<BalanceRange>) -> Unit,
    onDismiss: () -> Unit,
) {
    val bangla = LocalDigits.isBangla
    val draft = remember { mutableStateListOf(*initial.map(BalanceRanges::toDraft).toTypedArray()) }
    var problem by remember { mutableStateOf<BalanceRanges.Invalid?>(null) }

    fun edit(i: Int, row: BalanceRangeDraft) {
        draft[i] = row
        problem = null
    }

    fun move(i: Int, step: Int) {
        val row = draft.removeAt(i)
        draft.add(i + step, row)
    }

    AppDialog(
        title = stringResource(R.string.balance_ranges_title),
        confirmText = stringResource(R.string.common_save),
        onConfirm = {
            val (rows, invalid) = BalanceRanges.validate(draft)
            problem = invalid
            // The defaults as they stand are saved as nothing, so they keep
            // following the reader's language instead of freezing in this one.
            if (rows != null) onSave(if (rows == BalanceRanges.defaults(bangla)) emptyList() else rows)
        },
        onDismiss = onDismiss,
        isLoading = isSaving,
        neutralText = stringResource(R.string.balance_ranges_reset),
        onNeutral = {
            draft.clear()
            draft.addAll(BalanceRanges.defaults(bangla).map(BalanceRanges::toDraft))
            problem = null
        },
    ) {
        Column(modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
            draft.forEachIndexed { i, row ->
                AppTextField(
                    value = row.name,
                    onValueChange = { edit(i, row.copy(name = it.take(50))) },
                    label = stringResource(R.string.balance_ranges_name),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    // Text keyboard: a bound may be negative (an advance below -5,000).
                    AppTextField(
                        value = row.from,
                        onValueChange = { edit(i, row.copy(from = it)) },
                        label = stringResource(R.string.balance_ranges_from),
                        modifier = Modifier.weight(1f),
                    )
                    AppTextField(
                        value = row.to,
                        onValueChange = { edit(i, row.copy(to = it)) },
                        label = stringResource(R.string.balance_ranges_to),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { move(i, -1) }, enabled = i > 0, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.KeyboardArrowUp, stringResource(R.string.balance_ranges_move_up))
                    }
                    IconButton(
                        onClick = { move(i, 1) },
                        enabled = i < draft.lastIndex,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(Icons.Filled.KeyboardArrowDown, stringResource(R.string.balance_ranges_move_down))
                    }
                    IconButton(onClick = { draft.removeAt(i); problem = null }, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Filled.Delete,
                            stringResource(R.string.common_delete),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            LinkButton(
                text = stringResource(R.string.balance_ranges_add),
                onClick = { draft.add(BalanceRangeDraft()) },
                enabled = draft.size < BalanceRanges.MAX_RANGES,
                icon = Icons.Filled.Add,
            )
            Text(
                text = stringResource(R.string.balance_ranges_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val message = problem?.let {
                val res = when (it.problem) {
                    BalanceRanges.Problem.NAME -> R.string.balance_ranges_err_name
                    BalanceRanges.Problem.NUMBER -> R.string.balance_ranges_err_number
                    BalanceRanges.Problem.LIMIT -> R.string.balance_ranges_err_limit
                    BalanceRanges.Problem.ORDER -> R.string.balance_ranges_err_order
                }
                stringResource(res, it.row)
            } ?: serverError
            if (message != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.appColors.dangerText,
                )
            }
        }
    }
}
