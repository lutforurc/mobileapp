package com.example.cashbookbd.ui.hrm.plus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.cashbookbd.core.DateFormat
import com.example.cashbookbd.core.jBool
import com.example.cashbookbd.core.jInt
import com.example.cashbookbd.core.jNum
import com.example.cashbookbd.core.jObj
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.navigation.AuthenticatedShell
import com.example.cashbookbd.navigation.Routes
import com.example.cashbookbd.ui.components.ErrorState
import com.example.cashbookbd.ui.components.FigureCard
import com.example.cashbookbd.ui.components.FigureRow
import com.example.cashbookbd.ui.components.LoadingState
import com.example.cashbookbd.ui.components.SecondaryButton
import com.example.cashbookbd.ui.components.StatusChip
import com.example.cashbookbd.ui.components.StatusTone
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.reports.model.SimpleDate
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.ScreenGutter
import com.example.cashbookbd.ui.theme.appColors
import java.util.Locale

/** The web's Employee Profile (EmployeeProfile.tsx): one employee on one page. */
@Composable
fun EmployeeProfileScreen(employeeId: Long, navController: NavHostController, onLogout: () -> Unit) {
    val bangla = isBangla()
    var month by remember { mutableStateOf(SimpleDate.today().let { String.format(Locale.US, "%04d-%02d", it.year, it.month) }) }
    val (load, reload) = rememberLoad(employeeId, month, onLogout = onLogout) {
        get("hrms/employee/profile/$employeeId", mapOf("month" to month))
    }
    val e = load.data?.jObj("employee")

    AuthenticatedShell(
        title = e?.local("name", bangla) ?: "Employee",
        currentRoute = HrmPlusRoutes.PROFILE,
        navController = navController,
        onLogout = onLogout,
        actions = {
            if (e != null) IconButton(onClick = { navController.navigate("${Routes.EMPLOYEE_EDIT}/$employeeId") }) { Icon(Icons.Filled.Edit, "Edit") }
        },
    ) {
        val d = load.data
        when {
            d != null && e != null -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenGutter),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Header(e, bangla)
                if (e.jInt("status") == 1) {
                    SecondaryButton(
                        "Leave job",
                        onClick = { navController.navigate(HrmPlusRoutes.separation(employee = employeeId)) },
                        icon = Icons.AutoMirrored.Filled.ExitToApp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                d.jObj("probation")?.takeIf { it.jBool("on_probation") }?.let {
                    StatusChip(com.example.cashbookbd.core.NavigationLabels.of("Probation until") + " " + DateFormat.branch(it.jStr("ends")), tone = StatusTone.Warning)
                }
                if (d.get("missing_info")?.takeIf { it.isJsonArray }?.asJsonArray?.size() ?: 0 > 0) {
                    StatusChip("Information incomplete", tone = StatusTone.Warning)
                }

                AttendanceSection(d, month) { step -> month = shift(month, step) }
                Details(e)
                Section("Leave") {
                    val rows = d.list("leave")
                    if (rows.isEmpty()) Muted("No leave types set up.")
                    rows.forEach { Line(it.jStr("type"), "${money(it.jNum("remaining"))} / ${money(it.jNum("quota"))}") }
                }
                Section("Salary (last 6)") {
                    val rows = d.list("salary")
                    if (rows.isEmpty()) Muted("No salary sheet yet.")
                    rows.forEach { r ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(r.jStr("payment_month"), Modifier.weight(1f))
                            Text(money(r.jNum("net")), fontWeight = AppFontWeight.SemiBold)
                            Text("  ")
                            StatusChip(if (r.jBool("paid")) "Paid" else "Not paid", tone = if (r.jBool("paid")) StatusTone.Success else StatusTone.Warning, compact = true)
                        }
                    }
                    Line("Loan balance", money(d.jNum("loan_balance")))
                }
                CareerCard(employeeId, e, d.jObj("probation"), onLogout) { reload() }
                PayAccountCard(employeeId, onLogout)
                PortalAccessCard(employeeId, onLogout)
                if (e.jStr("gender").equals("Female", ignoreCase = true)) MaternityCard(employeeId, onLogout)
                Section("Face terminals") {
                    val devices = d.list("devices")
                    if (devices.isEmpty()) Muted("Not on any terminal.")
                    devices.forEach { dev ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(dev.jStr("name"), fontWeight = AppFontWeight.SemiBold)
                                Muted(com.example.cashbookbd.core.NavigationLabels.of("Code") + ": " + dev.jStr("code"))
                            }
                            when {
                                !dev.jBool("on_device") -> StatusChip("Not on device", tone = StatusTone.Neutral, compact = true)
                                dev.get("has_face")?.takeIf { !it.isJsonNull }?.asBoolean == true -> StatusChip("Face taken", tone = StatusTone.Success, compact = true)
                                dev.get("has_face")?.takeIf { !it.isJsonNull }?.asBoolean == false -> StatusChip("No face yet", tone = StatusTone.Warning, compact = true)
                                else -> StatusChip("—", tone = StatusTone.Neutral, compact = true)
                            }
                        }
                    }
                }
            }
            load.loading -> LoadingState()
            else -> ErrorState(load.error ?: "Could not load this employee.", onRetry = reload)
        }
    }
}

@Composable
private fun Header(e: com.google.gson.JsonObject, bangla: Boolean) {
    Section(e.local("name", bangla), trailing = {
        if (e.jInt("status") != 1) StatusChip("Turned off", tone = StatusTone.Danger, compact = true)
    }) {
        Text(
            listOf(e.local("designation", bangla), e.local("department", bangla), e.jStr("branch")).filter { it.isNotBlank() }.joinToString(" · "),
            color = MaterialTheme.appColors.textMuted,
        )
        Line("Card No.", e.jStr("card_no"))
        Line("Joining date", DateFormat.branch(e.jStr("joining_date")))
    }
}

@Composable
private fun Details(e: com.google.gson.JsonObject) {
    val bangla = isBangla()
    Section("Details") {
        Line("Sal. Sl. No.", e.jStr("serial"))
        Line("Father's name", e.local("father_name", bangla))
        Line("Mobile", e.jStr("mobile"))
        Line("Gender", e.jStr("gender"))
        Line("Blood group", e.jStr("blood_group"))
        Line("Date of birth", e.jStr("date_of_birth").takeIf { it.isNotBlank() }?.let { DateFormat.branch(it) }.orEmpty())
        Line("Grade", e.local("grade", bangla))
        Line("Basic salary", money(e.jNum("basic_salary")))
        Line("NID", e.jStr("nid"))
        Line("Present address", e.local("present_address", bangla))
    }
}

@Composable
private fun AttendanceSection(d: com.google.gson.JsonObject, month: String, onShift: (Int) -> Unit) {
    val colors = MaterialTheme.appColors
    val att = d.jObj("attendance")
    val counts = att?.jObj("counts")
    Section("Attendance") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onShift(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month") }
            Text(month, Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = AppFontWeight.Bold)
            IconButton(onClick = { onShift(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month") }
        }
        FigureRow {
            FigureCard("Present", "${counts?.jInt("present") ?: 0}", Modifier.weight(1f), tone = colors.success)
            FigureCard("Late", "${counts?.jInt("late") ?: 0}", Modifier.weight(1f), tone = colors.warning)
            FigureCard("Absent", "${counts?.jInt("absent") ?: 0}", Modifier.weight(1f), tone = colors.danger)
            FigureCard("Leave", "${counts?.jInt("leave") ?: 0}", Modifier.weight(1f))
        }
        val days = att?.list("days").orEmpty()
        if (days.isEmpty()) Muted("No entry")
        days.reversed().forEach { day ->
            val status = day.jStr("status")
            val (label, tone) = when {
                status == "absent" -> "Absent" to StatusTone.Danger
                status == "leave" -> "Leave" to StatusTone.Info
                status == "holiday" -> "Holiday" to StatusTone.Neutral
                day.jBool("late") || status == "late" -> "Late" to StatusTone.Warning
                status == "half_day" -> "Half day" to StatusTone.Warning
                else -> "Present" to StatusTone.Success
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(DateFormat.branch(day.jStr("date")), Modifier.weight(1f))
                Muted(listOf(clock(day.jStr("in_time")), clock(day.jStr("out_time"))).filter { it.isNotBlank() }.joinToString(" – ") + "  ")
                StatusChip(label, tone = tone, compact = true)
            }
        }
    }
}

/** yyyy-MM moved [step] months, never past this month. */
private fun shift(month: String, step: Int): String {
    val (y, m) = month.split('-').map { it.toInt() }
    val today = SimpleDate.today()
    val total = (y * 12 + m - 1 + step).coerceAtMost(today.year * 12 + today.month - 1)
    return String.format(Locale.US, "%04d-%02d", total / 12, total % 12 + 1)
}
