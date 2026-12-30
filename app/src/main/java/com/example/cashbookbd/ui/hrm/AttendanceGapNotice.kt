package com.example.cashbookbd.ui.hrm

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.core.LocalDigits
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.core.jArr
import com.example.cashbookbd.core.jLong
import com.example.cashbookbd.core.jObjs
import com.example.cashbookbd.core.jPayload
import com.example.cashbookbd.core.jStr
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.appColors
import com.google.gson.JsonArray
import com.google.gson.JsonObject

/** One employee's working days the salary will dock only because attendance is missing or pending. */
data class AttendanceGap(val employeeId: Long, val missing: List<String>, val pending: List<String>)

data class AttendanceGaps(val employees: List<AttendanceGap> = emptyList(), val recordedThrough: String? = null)

private fun say(en: String, bn: String): String = if (LocalDigits.isBangla) bn else en

/**
 * Asks `POST hrms/salary-attendance-gaps` once per search (web be68170a,
 * AttendanceGapNotice). No employees (an overtime sheet) asks nothing. A failed
 * check never blocks the salary screen: it only loses the warning.
 */
@Composable
fun rememberAttendanceGaps(branchId: Long?, monthId: String, employeeIds: List<Long>): AttendanceGaps {
    val context = LocalContext.current
    val api = remember { ServiceLocator.provideWebApi(context) }
    var gaps by remember { mutableStateOf(AttendanceGaps()) }
    val key = employeeIds.joinToString(",")
    LaunchedEffect(branchId, monthId, key) {
        gaps = AttendanceGaps()
        if (monthId.isBlank() || employeeIds.isEmpty()) return@LaunchedEffect
        val body = JsonObject().apply {
            branchId?.let { addProperty("branch_id", it) }
            addProperty("month_id", monthId)
            add("employee_ids", JsonArray().apply { employeeIds.forEach { add(it) } })
        }
        val r = api.post("hrms/salary-attendance-gaps", body)
        if (r is Resource.Success) {
            val data = r.data.jPayload()
            gaps = AttendanceGaps(
                employees = data.jObjs("employees").map { e ->
                    AttendanceGap(
                        employeeId = e.jLong("employee_id") ?: 0L,
                        missing = e.jArr("missing_dates").map { it.asString },
                        pending = e.jArr("pending_dates").map { it.asString },
                    )
                },
                recordedThrough = data.jStr("recorded_through").ifBlank { null },
            )
        }
    }
    return gaps
}

/** The confirm dialog's extra line when someone will be docked. */
fun attendanceGapConfirmLine(count: Int): String = say(
    "Warning: incomplete attendance days of $count employee(s) will be docked as absent.",
    "সতর্কতা: $count জন কর্মীর অসম্পূর্ণ হাজিরার দিন অনুপস্থিত হিসেবে কাটা যাবে।",
)

/** The amber notice above the salary rows, with a list of who and which days. */
@Composable
fun AttendanceGapNotice(gaps: AttendanceGaps, nameOf: (Long) -> String, modifier: Modifier = Modifier) {
    if (gaps.employees.isEmpty()) return
    val colors = MaterialTheme.appColors
    var open by remember { mutableStateOf(false) }
    val days = { dates: List<String> -> dates.joinToString(", ") { it.drop(8).take(2) } }
    Column(
        modifier.fillMaxWidth().background(colors.warning.copy(alpha = 0.13f)).padding(12.dp),
    ) {
        Text(
            say("Attendance incomplete for ${gaps.employees.size} employee(s)", "${gaps.employees.size} জন কর্মীর হাজিরা অসম্পূর্ণ"),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = colors.textOnScreen,
        )
        Text(
            "The days below have no attendance entered, or are still pending approval. The salary will dock them as absent. Fix the attendance first, or go ahead knowingly.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textOnScreen,
            modifier = Modifier.padding(top = 4.dp),
        )
        gaps.recordedThrough?.let {
            Text(
                say("Attendance for this branch is entered through $it.", "এই শাখার হাজিরা $it পর্যন্ত দেওয়া আছে।"),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textOnScreen,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        LinkButton(text = if (open) "Hide list" else "Show list", onClick = { open = !open })
        if (open) {
            gaps.employees.forEachIndexed { i, g ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("${i + 1}. ${nameOf(g.employeeId)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.textOnScreen)
                        if (g.missing.isNotEmpty()) {
                            Text("${say("Not entered", "দেওয়া হয়নি")}: ${g.missing.size} (${days(g.missing)})", style = MaterialTheme.typography.bodySmall, color = colors.textOnScreen)
                        }
                        if (g.pending.isNotEmpty()) {
                            Text("${say("Pending approval", "অনুমোদনের অপেক্ষায়")}: ${g.pending.size} (${days(g.pending)})", style = MaterialTheme.typography.bodySmall, color = colors.textOnScreen)
                        }
                    }
                }
            }
        }
    }
}
