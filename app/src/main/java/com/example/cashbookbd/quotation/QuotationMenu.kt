package com.example.cashbookbd.quotation

import com.example.cashbookbd.session.MenuPermissions
import com.example.cashbookbd.session.Permission
import com.example.cashbookbd.session.Permissions

/** One entry of the Quotation menu (the web sidebar's `quotation` group). */
data class QuotationItem(val key: String, val title: String, val anyOf: List<String>, val route: String)

/**
 * The web's Quotation menu (react f8c08eab), its own main menu between
 * Company Scheme and Requisition. Keys are the web sidebar's own entry ids.
 * The web's "Print Design" entry is not here: the app has no print designer.
 *
 * The drawer also needs the branch's `quotation_module` switch, exactly as the
 * web sidebar checks it; every api/quotation route refuses without it.
 */
object QuotationMenu {

    const val PERM_VIEW = "quotation.view"
    const val PERM_CREATE = "quotation.create"
    const val PERM_EDIT = "quotation.edit"
    const val PERM_CONVERT = "quotation.convert"
    const val PERM_REPORT = "quotation.report"

    const val ARG_ID = "id"
    const val ROUTE_HOME = "quotation/home"
    const val ROUTE_LIST = "quotation/list"
    const val ROUTE_NEW = "quotation/new"
    const val ROUTE_EDIT = "quotation/edit/{id}"
    const val ROUTE_VIEW = "quotation/view/{id}"
    const val ROUTE_SETTINGS = "quotation/settings"
    const val ROUTE_REPORT_REGISTER = "quotation/report/register"
    const val ROUTE_REPORT_CONVERSION = "quotation/report/conversion"
    const val ROUTE_REPORT_EXPIRING = "quotation/report/expiring"
    const val ROUTE_CREATE_INVOICE = "quotation/create-invoice/{id}"

    fun edit(id: Long) = "quotation/edit/$id"
    fun view(id: Long) = "quotation/view/$id"
    fun createInvoice(id: Long) = "quotation/create-invoice/$id"

    val all: List<QuotationItem> = listOf(
        QuotationItem("quotation_list", "Quotation List", listOf(PERM_VIEW), ROUTE_LIST),
        QuotationItem("quotation_new", "New Quotation", listOf(PERM_CREATE), ROUTE_NEW),
        QuotationItem("quotation_report_register", "Quotation Register", listOf(PERM_REPORT), ROUTE_REPORT_REGISTER),
        QuotationItem("quotation_report_conversion", "Conversion Summary", listOf(PERM_REPORT), ROUTE_REPORT_CONVERSION),
        QuotationItem("quotation_report_expiring", "Expiring Soon", listOf(PERM_REPORT), ROUTE_REPORT_EXPIRING),
        QuotationItem("quotation_settings", "Quotation Settings", listOf(PERM_EDIT), ROUTE_SETTINGS),
    )

    /** The web's `quotation` menuPermissions key. */
    val PARENT_PERMISSIONS: List<String> get() = MenuPermissions.map["quotation"].orEmpty()

    fun visible(permissions: List<Permission>?): List<QuotationItem> =
        all.filter { Permissions.hasAny(permissions, it.anyOf) }

    /** Stored statuses (web QUOTATION_STATUS). "Expired" is never stored: rows carry is_expired. */
    val STATUS: Map<Int, String> = mapOf(
        1 to "Draft", 2 to "Sent", 3 to "Accepted", 4 to "Rejected",
        5 to "Converted", 6 to "Superseded", 7 to "Partly Invoiced",
    )

    fun statusLabel(code: Int): String = STATUS[code] ?: "Draft"

    /** Editable statuses: Draft, Sent, Accepted. */
    fun isEditable(status: Int) = status in 1..3
}
