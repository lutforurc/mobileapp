package com.example.cashbookbd.ui.hrm.payroll

import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/**
 * The Department and Designation Level choices the salary and bonus screens
 * filter by — both ride in `hrms/employee/settings` (`departments`,
 * `designationLevels`), exactly where the web reads them
 * (SalarySheetGenerate.tsx:398-415).
 */
data class PayrollFilterOptions(
    val departments: List<SelectorOption> = emptyList(),
    val levels: List<SelectorOption> = emptyList(),
)

/**
 * A generated sheet's lines (`salary-sheet-print` / `festival-bonus-sheet-print`)
 * as the server sent them: one raw object per employee line, plus the voucher.
 */
data class SheetLines(
    val lines: List<JsonObject>,
    val vrNo: String,
    val vrDate: String,
    val meta: JsonObject?,
)

/** One pay-head line of a component-engine preview row. */
data class ComponentLine(
    val code: String,
    val name: String,
    val type: String,
    val amount: Double,
    val quantity: Double,
    val rate: Double,
    val calculationType: String,
)

/** One employee row of `hrms/salary/preview` — every figure is the server's. */
data class ComponentPreviewRow(
    val employeeId: Long,
    val name: String,
    val designation: String,
    val cardNo: String,
    val monthDays: Double,
    val payableDays: Double,
    val isDailyLabour: Boolean,
    val gross: Double,
    val attendanceDeduction: Double,
    val loanDeduction: Double,
    val othersDeduction: Double,
    val totalDeduction: Double,
    val attendanceBonusNote: String,
    val components: List<ComponentLine>,
) {
    fun amountOf(code: String): Double = components.firstOrNull { it.code == code }?.amount ?: 0.0
}

/** The deduction heads with a column of their own (web salarySheetDocumentData.ts:11-17). */
val FIXED_DEDUCTION_CODES = setOf(
    "loan_deduction",
    "attendance_deduction",
    "revenue_stamp",
    "other_deduction",
    "others_deduction",
)

// ---- Raw-row reading, shared by the payroll screens ------------------------

internal fun JsonObject.str(key: String): String =
    get(key)?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()

internal fun JsonObject.num(key: String): Double =
    str(key).replace(",", "").toDoubleOrNull() ?: 0.0

internal fun JsonObject.numOrNull(key: String): Double? =
    str(key).replace(",", "").toDoubleOrNull()

/** A line's `history` snapshot, stored as an object or a JSON string. */
internal fun JsonObject.history(): JsonObject {
    val h: JsonElement = get("history")?.takeUnless { it.isJsonNull } ?: return JsonObject()
    return when {
        h.isJsonObject -> h.asJsonObject
        h.isJsonPrimitive -> runCatching { JsonParser.parseString(h.asString).asJsonObject }
            .getOrNull() ?: JsonObject()
        else -> JsonObject()
    }
}

/** The first of [keys] that holds a number, across [sources] in order (web pickNumber). */
internal fun pickNumber(sources: List<JsonObject?>, keys: List<String>, fallback: Double = 0.0): Double {
    sources.forEach { source ->
        source ?: return@forEach
        keys.forEach { key ->
            source.numOrNull(key)?.let { return it }
        }
    }
    return fallback
}

/**
 * Whether a sheet is the overtime ("Daily Basis") one — the row, its main_trx,
 * or any line's history says so (web SalarySheetUpdate.tsx:225-236).
 */
internal fun isOvertimeSheet(source: JsonObject?, lines: List<JsonObject>): Boolean {
    val sources = buildList {
        source?.let { add(it) }
        source?.get("main_trx")?.takeIf { it.isJsonObject }?.asJsonObject?.let { add(it) }
        addAll(lines)
        addAll(lines.map { it.history() })
    }
    return sources.any { it.str("salary_sheet_type") == "overtime" || it.str("note") == "salary_sheet_type:overtime" }
}

/** "5.0" → "5"; day/hour counts, not money. */
internal fun Double.compactNumber(): String =
    if (this == toLong().toDouble()) toLong().toString() else String.format(java.util.Locale.US, "%.2f", this).trimEnd('0').trimEnd('.')

/** Minutes → hours with two decimals, as the web's formatOtHours. */
internal fun otHours(minutes: Double): String = String.format(java.util.Locale.US, "%.2f", minutes / 60.0)
