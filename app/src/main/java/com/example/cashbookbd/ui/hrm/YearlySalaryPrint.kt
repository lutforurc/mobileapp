package com.example.cashbookbd.ui.hrm

import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.window.DialogProperties
import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.TextUtils
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.R
import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.di.ServiceLocator
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.hrm.model.SalarySheetSummary
import com.example.cashbookbd.ui.hrm.model.YearEmployee
import com.example.cashbookbd.ui.hrm.model.YearMonth
import java.text.DateFormatSymbols
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * The web Salary Sheet's "Yearly Print": five papers for the searched year. The
 * figures come added up from `hrms/salary-sheet-yearly` in one request and are
 * drawn as HTML for the system print dialog.
 */
private enum class YearlyKind(val label: Int, val landscape: Boolean, val perEmployee: Boolean = false) {
    EMPLOYEE(R.string.hrm_yearly_by_employee, true),
    MONTH(R.string.hrm_yearly_by_month, true),
    STATEMENT(R.string.hrm_yearly_statement, false, true),
    DEPARTMENT(R.string.hrm_yearly_by_department, true),
    ACCOUNT(R.string.hrm_yearly_account, false, true),
}

/** Statements are a page each: more than this at once stalls the phone. */
private const val BATCH = 200

@Composable
fun YearlySalaryPrintButton(
    branchId: Long,
    branchName: String,
    year: Int,
    rows: List<SalarySheetSummary>,
    modifier: Modifier = Modifier,
    onError: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var menuOpen by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    // The per-employee paper waiting for its employee to be chosen.
    var picking by remember(branchId, year, rows) { mutableStateOf<Pair<YearlyKind, List<YearEmployee>>?>(null) }

    fun print(kind: YearlyKind, people: List<YearEmployee>) =
        printHtml(context, "Salary $year", kind.landscape, yearlyHtml(context, kind, year, branchName, rows, people))

    Box(modifier) {
        PrimaryButton(
            text = stringResource(R.string.hrm_yearly_print),
            onClick = { menuOpen = true },
            icon = Icons.Rounded.Print,
            isLoading = loading,
            enabled = !loading,
            modifier = Modifier.fillMaxWidth(),
        )
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            YearlyKind.entries.forEach { kind ->
                DropdownMenuItem(
                    text = { Text(stringResource(kind.label)) },
                    onClick = {
                        menuOpen = false
                        loading = true
                        scope.launch {
                            val repository = ServiceLocator.provideHrmRepository(context.applicationContext)
                            when (val result = repository.salarySheetYearly(branchId, year)) {
                                is Resource.Success ->
                                    if (kind.perEmployee) picking = kind to result.data else print(kind, result.data)
                                is Resource.Error -> onError(result.message)
                                Resource.Loading -> Unit
                            }
                            loading = false
                        }
                    },
                )
            }
        }
    }

    picking?.let { (kind, people) ->
        EmployeePicker(
            people = people,
            onDismiss = { picking = null },
            onChosen = { print(kind, it) },
        )
    }
}

/** Search by name, mobile, address or card; "All employees" first, in runs of [BATCH]. */
@Composable
private fun EmployeePicker(
    people: List<YearEmployee>,
    onDismiss: () -> Unit,
    onChosen: (List<YearEmployee>) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val matches = people.filter { person ->
        val text = listOf(person.name, person.nameLocal, person.mobile, person.address, person.cardNo)
            .joinToString(" ").lowercase()
        words.all { it in text }
    }

    AlertDialog(

        // Every pop-up the screen's full width, square (owner, 30 Dec 2026).

        properties = DialogProperties(usePlatformDefaultWidth = false),

        shape = RectangleShape,

        modifier = Modifier.fillMaxWidth(),
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.hrm_yearly_choose_employee)) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.hrm_yearly_close)) } },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    if (words.isEmpty()) {
                        items(people.chunked(BATCH).withIndex().toList()) { (index, group) ->
                            val range =
                                if (people.size > BATCH) " (${index * BATCH + 1}–${index * BATCH + group.size})" else ""
                            Text(
                                stringResource(R.string.hrm_yearly_all_employees) + range,
                                modifier = Modifier.fillMaxWidth().clickable { onChosen(group) }.padding(vertical = 10.dp),
                            )
                        }
                    }
                    items(matches, key = { it.key }) { person ->
                        Column(
                            modifier = Modifier.fillMaxWidth().clickable { onChosen(listOf(person)) }
                                .padding(vertical = 8.dp),
                        ) {
                            Text(person.name)
                            listOf(person.mobile, person.address).filter { it.isNotBlank() }.forEach {
                                Text(it, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
    )
}

// ---- Paper ----

/** Kept until its job is handed to the print service; a collected WebView prints nothing. */
private var printingView: WebView? = null

private fun printHtml(context: Context, title: String, landscape: Boolean, html: String) {
    val view = WebView(context)
    printingView = view
    view.webViewClient = object : WebViewClient() {
        override fun onPageFinished(page: WebView, url: String?) {
            val manager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
            val size = PrintAttributes.MediaSize.ISO_A4
            manager.print(
                title,
                page.createPrintDocumentAdapter(title),
                PrintAttributes.Builder()
                    .setMediaSize(if (landscape) size.asLandscape() else size.asPortrait())
                    .build(),
            )
            printingView = null
        }
    }
    view.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
}

private fun esc(text: String) = TextUtils.htmlEncode(text)

private fun money(value: Double) = AmountFormat.formatOrDash(value)

/** A table: the first column is text, the rest are figures; [total] is the foot row. */
private fun table(head: List<String>, body: List<List<String>>, total: List<String>): String {
    fun row(cells: List<String>, tag: String = "td") =
        cells.joinToString("", "<tr>", "</tr>") { "<$tag>$it</$tag>" }
    return "<table><thead>" + row(head.map(::esc), "th") + "</thead><tbody>" +
        body.joinToString("") { row(it) } +
        row(total).replace("<tr>", "<tr class=\"total\">") + "</tbody></table>"
}

private fun yearlyHtml(
    context: Context,
    kind: YearlyKind,
    year: Int,
    branchName: String,
    rows: List<SalarySheetSummary>,
    people: List<YearEmployee>,
): String {
    fun text(id: Int) = context.getString(id)
    val months = DateFormatSymbols(Locale.getDefault()).months.take(12)
    val shortMonths = DateFormatSymbols(Locale.getDefault()).shortMonths.take(12)
    val grand = text(R.string.hrm_yearly_grand_total)

    fun heading(title: Int) =
        "<h2>${esc(text(title))}</h2><p class=\"sub\">${esc(branchName)} &middot; $year</p>"

    fun who(person: YearEmployee) = buildString {
        append("<p><b>").append(esc(person.name)).append("</b>")
        if (person.designation.isNotBlank()) append(" (").append(esc(person.designation)).append(")")
        listOf(person.cardNo, person.mobile, person.address).filter { it.isNotBlank() }
            .forEach { append("<br>").append(esc(it)) }
        append("</p>")
    }

    fun sumByColumn(values: List<List<Double>>, width: Int) =
        List(width) { column -> values.sumOf { it[column] } }

    val pages: List<String> = when (kind) {
        YearlyKind.EMPLOYEE -> {
            val figures = people.map { person ->
                val net = List(12) { person.months[it]?.net ?: 0.0 }
                net + net.sum()
            }
            val body = people.mapIndexed { index, person ->
                val name = listOf(person.name, person.mobile, person.address, person.designation)
                    .filter { it.isNotBlank() }.joinToString("<br>") { esc(it) }
                listOf("${index + 1}. $name") + figures[index].map(::money)
            }
            listOf(
                heading(R.string.hrm_yearly_title_sheet) + table(
                    listOf(text(R.string.hrm_yearly_name)) + shortMonths + text(R.string.hrm_yearly_total),
                    body,
                    listOf(grand) + sumByColumn(figures, 13).map(::money),
                ),
            )
        }

        YearlyKind.MONTH -> {
            val figures = List(12) { month ->
                val sheets = rows.filter { it.paymentMonth.take(2).toIntOrNull() == month + 1 }
                val net = sheets.sumOf { it.net }
                val paid = sheets.sumOf { it.payment }
                listOf(
                    sheets.sumOf { it.gross },
                    sheets.sumOf { it.raw.get("overtime_amount")?.takeUnless { v -> v.isJsonNull }?.asString?.toDoubleOrNull() ?: 0.0 },
                    people.sumOf { it.bonus[month]?.amount ?: 0.0 },
                    sheets.sumOf { it.loanDeduction },
                    net,
                    paid,
                    net - paid,
                )
            }
            // Head counts of different months are not added: the same people each month.
            val counts = List(12) { month ->
                rows.filter { it.paymentMonth.take(2).toIntOrNull() == month + 1 }.sumOf { it.employees }
            }
            val head = listOf(
                R.string.hrm_yearly_month, R.string.hrm_yearly_employees, R.string.hrm_yearly_gross,
                R.string.hrm_yearly_ot, R.string.hrm_yearly_bonus, R.string.hrm_yearly_loan_ded,
                R.string.hrm_yearly_net, R.string.hrm_yearly_payment, R.string.hrm_yearly_due,
            ).map(::text)
            listOf(
                heading(R.string.hrm_yearly_title_summary) + table(
                    head,
                    List(12) { month ->
                        listOf(months[month], if (counts[month] > 0) counts[month].toString() else "-") +
                            figures[month].map(::money)
                    },
                    listOf(grand, "") + sumByColumn(figures, 7).map(::money),
                ),
            )
        }

        YearlyKind.DEPARTMENT -> {
            // Gross salary (overtime sheets included) plus festival bonus; no department last.
            val groups = people.groupBy { it.department }.toList()
                .sortedWith(compareBy({ it.first.isBlank() }, { it.first }))
            val figures = groups.map { (_, members) ->
                val cost = List(12) { month ->
                    members.sumOf { (it.months[month]?.gross ?: 0.0) + (it.bonus[month]?.amount ?: 0.0) }
                }
                cost + cost.sum()
            }
            val body = groups.mapIndexed { index, (name, members) ->
                listOf(esc(name.ifBlank { text(R.string.hrm_yearly_no_department) }), members.size.toString()) +
                    figures[index].map(::money)
            }
            listOf(
                heading(R.string.hrm_yearly_title_department) + table(
                    listOf(text(R.string.hrm_yearly_department), text(R.string.hrm_yearly_employees)) +
                        shortMonths + text(R.string.hrm_yearly_total),
                    body,
                    listOf(grand, people.size.toString()) + sumByColumn(figures, 13).map(::money),
                ),
            )
        }

        YearlyKind.STATEMENT -> people.map { person ->
            val figures = List(12) { month ->
                val f = person.months[month] ?: YearMonth()
                listOf(f.gross, f.overtime, f.loan, f.attendance, f.gross - f.loan - f.attendance - f.net, f.net, f.paid, f.net - f.paid)
            }
            val head = listOf(
                R.string.hrm_yearly_month, R.string.hrm_yearly_gross, R.string.hrm_yearly_ot,
                R.string.hrm_yearly_loan_ded, R.string.hrm_yearly_att_ded, R.string.hrm_yearly_other_ded,
                R.string.hrm_yearly_net, R.string.hrm_yearly_payment, R.string.hrm_yearly_due,
            ).map(::text)
            heading(R.string.hrm_yearly_title_statement) + who(person) + table(
                head,
                List(12) { listOf(months[it]) + figures[it].map(::money) },
                listOf(grand) + sumByColumn(figures, 8).map(::money),
            )
        }

        YearlyKind.ACCOUNT -> people.map { person ->
            var balance = person.loanOpening
            val figures = List(12) { month ->
                val salary = person.months[month]?.net ?: 0.0
                val salaryPaid = person.months[month]?.paid ?: 0.0
                val bonus = person.bonus[month]?.amount ?: 0.0
                val bonusPaid = person.bonus[month]?.paid ?: 0.0
                val taken = person.loans[month]?.taken ?: 0.0
                val recovered = person.loans[month]?.recovered ?: 0.0
                balance += taken - recovered
                listOf(salary, salaryPaid, bonus, bonusPaid, salary - salaryPaid + bonus - bonusPaid, taken, recovered, balance)
            }
            val head = listOf(
                R.string.hrm_yearly_month, R.string.hrm_yearly_net, R.string.hrm_yearly_salary_paid,
                R.string.hrm_yearly_bonus, R.string.hrm_yearly_bonus_paid, R.string.hrm_yearly_due,
                R.string.hrm_yearly_loan_taken, R.string.hrm_yearly_loan_recovered, R.string.hrm_yearly_loan_balance,
            ).map(::text)
            // A balance is carried, not added up: its total is where the year ended.
            val totals = sumByColumn(figures, 8).dropLast(1) + balance
            heading(R.string.hrm_yearly_title_account) + who(person) +
                "<p>${esc(text(R.string.hrm_yearly_opening_loan))}: ${money(person.loanOpening)}</p>" +
                table(head, List(12) { listOf(months[it]) + figures[it].map(::money) }, listOf(grand) + totals.map(::money))
        }
    }

    return """
        <html><head><meta charset="utf-8"><style>
        body { font-family: sans-serif; font-size: ${if (kind.landscape) 8 else 9}px; color: #000; margin: 0; }
        h2 { text-align: center; margin: 0; font-size: 14px; }
        .sub { text-align: center; margin: 2px 0 6px; }
        table { width: 100%; border-collapse: collapse; }
        thead { display: table-header-group; }
        tr { page-break-inside: avoid; }
        th, td { border: 1px solid #000; padding: 2px 3px; text-align: right; }
        th:first-child, td:first-child { text-align: left; }
        .total td { font-weight: bold; background: #e5e5e5; }
        .page { page-break-after: always; }
        .page:last-child { page-break-after: auto; }
        </style></head><body>
    """.trimIndent() + pages.joinToString("") { "<div class=\"page\">$it</div>" } + "</body></html>"
}
