package com.example.cashbookbd.ui.hrm.attendance

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.core.NavigationLabels
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.AppDateField
import com.example.cashbookbd.ui.components.AppSelectDropdown
import com.example.cashbookbd.ui.components.FieldFrame
import com.example.cashbookbd.ui.components.FieldTextInput
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.launch

/**
 * Rotation roster (web RotationRoster.tsx, api shift-rosters/rotation,
 * 2026-12-31): a section's rosters for weeks at once, the shifts taken in turn
 * -- e.g. 10 days 08-16, 10 days 16-24, 10 days 00-08, then round again. With
 * "Split into groups" the employees (by serial) are dealt into one group per
 * shift, each starting on its own shift, so every hour is covered. A day
 * already rostered is kept unless replaced; a salary-made month is never touched.
 */
@Composable
internal fun RotationRosterContent(onLogout: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val api = remember { ServiceLocator.provideWebApi(context) }
    val hrm = remember { ServiceLocator.provideHrmRepository(context) }
    val reports = remember { ServiceLocator.provideReportRepository(context) }

    var branches by remember { mutableStateOf<List<SelectorOption>>(emptyList()) }
    var departments by remember { mutableStateOf<List<SelectorOption>>(emptyList()) }
    var shifts by remember { mutableStateOf<List<SelectorOption>>(emptyList()) }

    var branchId by remember { mutableStateOf("") }
    var departmentId by remember { mutableStateOf("") }
    var shift1 by remember { mutableStateOf("") }
    var shift2 by remember { mutableStateOf("") }
    var shift3 by remember { mutableStateOf("") }
    var days by remember { mutableStateOf("10") }
    var from by remember { mutableStateOf<SimpleDate?>(null) }
    var to by remember { mutableStateOf<SimpleDate?>(null) }
    var start by remember { mutableStateOf("split") }
    var overwrite by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }

    fun toast(text: String) = Toast.makeText(context, NavigationLabels.of(text), Toast.LENGTH_LONG).show()

    LaunchedEffect(Unit) {
        (reports.getBranches() as? Resource.Success)?.data?.branches?.let { list ->
            branches = list.map { SelectorOption(it.id.toString(), it.name) }
        }
        (hrm.payrollFilterOptions() as? Resource.Success)?.data?.departments?.let { departments = it }
        when (val r = hrm.getShiftOptions()) {
            is Resource.Success -> shifts = r.data.map { SelectorOption(it.id, it.name) }
            is Resource.Error -> if (r.isUnauthorized) onLogout()
            Resource.Loading -> Unit
        }
    }

    val shiftIds = listOf(shift1, shift2, shift3).filter { it.isNotBlank() }
    val shiftChoices = listOf(SelectorOption("", "Select Shift")) + shifts
    val startChoices = listOf(SelectorOption("split", "Split into groups (all hours covered)")) +
        shiftIds.mapIndexed { i, id -> SelectorOption("$i", "Everyone starts on: " + (shifts.firstOrNull { it.id == id }?.label ?: id)) }

    fun submit() {
        val body = JsonObject().apply {
            add("shift_ids", JsonArray().apply { shiftIds.forEach { id -> id.toLongOrNull()?.let { add(it) } } })
            addProperty("days_per_shift", days.toIntOrNull()?.coerceIn(1, 62) ?: 10)
            addProperty("date_from", from!!.toApi())
            addProperty("date_to", to!!.toApi())
            if (branchId.isNotBlank()) addProperty("branch_id", branchId.toLong())
            if (departmentId.isNotBlank()) addProperty("department_id", departmentId.toLong())
            addProperty("split", if (start == "split") 1 else 0)
            addProperty("start_index", start.toIntOrNull() ?: 0)
            addProperty("overwrite", if (overwrite) 1 else 0)
        }
        busy = true
        scope.launch {
            val r = api.post("hrms/attendance/shift-rosters/rotation", body)
            busy = false
            when (r) {
                is Resource.Success -> {
                    val d = r.data.jObj("data")?.jObj("data") ?: r.data.jObj("data")
                    toast(
                        NavigationLabels.of("Employees") + ": ${d?.jInt("employees") ?: 0} · " +
                            NavigationLabels.of("Saved") + ": ${d?.jInt("saved") ?: 0} · " +
                            NavigationLabels.of("Kept") + ": ${d?.jInt("kept") ?: 0}",
                    )
                }
                is Resource.Error -> if (r.isUnauthorized) onLogout() else toast(r.message)
                Resource.Loading -> Unit
            }
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Rotation roster") },
            text = { Text("Make the rotation roster for these employees and dates?") },
            confirmButton = { TextButton(onClick = { confirm = false; submit() }) { Text("Make rotation roster") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                "Make a section's rosters for weeks at once: each shift for the days given, then the next, and round again. Split puts the employees in one group per shift, so every hour is covered. A single day can still be changed in Shift Rosters.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.appColors.textMuted,
            )
        }
        item {
            val choices = listOf(SelectorOption("", "All Branches")) + branches
            AppSelectDropdown(label = "Branch", options = choices, selected = choices.firstOrNull { it.id == branchId }, onSelected = { branchId = it.id })
        }
        item {
            val choices = listOf(SelectorOption("", "All Department")) + departments
            AppSelectDropdown(label = "Department", options = choices, selected = choices.firstOrNull { it.id == departmentId }, onSelected = { departmentId = it.id })
        }
        item { AppSelectDropdown(label = "Shift 1", options = shiftChoices, selected = shiftChoices.firstOrNull { it.id == shift1 }, onSelected = { shift1 = it.id }) }
        item { AppSelectDropdown(label = "Shift 2", options = shiftChoices, selected = shiftChoices.firstOrNull { it.id == shift2 }, onSelected = { shift2 = it.id }) }
        item { AppSelectDropdown(label = "Shift 3", options = shiftChoices, selected = shiftChoices.firstOrNull { it.id == shift3 }, onSelected = { shift3 = it.id }) }
        item {
            FieldFrame(label = "Days on each shift") {
                FieldTextInput(value = days, onValueChange = { v -> days = v.filter(Char::isDigit).take(2) }, placeholder = "10")
            }
        }
        item { AppSelectDropdown(label = "Who starts where", options = startChoices, selected = startChoices.firstOrNull { it.id == start } ?: startChoices.first(), onSelected = { start = it.id }) }
        item { AppDateField("Start Date", from, { from = it }) }
        item { AppDateField("End Date", to, { to = it }) }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = overwrite, onCheckedChange = { overwrite = it })
                Text("Replace days already rostered")
            }
        }
        item {
            PrimaryButton(
                text = "Make rotation roster",
                isLoading = busy,
                enabled = !busy,
                onClick = {
                    when {
                        shiftIds.isEmpty() -> toast("Choose at least one shift.")
                        from == null || to == null -> toast("Choose the start and end dates.")
                        branchId.isBlank() && departmentId.isBlank() -> toast("Choose a branch or a department.")
                        else -> confirm = true
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
