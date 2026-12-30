package com.example.cashbookbd.halkhata

import com.example.cashbookbd.session.MenuPermissions
import com.example.cashbookbd.session.Permission
import com.example.cashbookbd.session.Permissions

/** One entry of the Halkhata menu (the web sidebar's `halkhata` group). */
data class HalkhataItem(val key: String, val title: String, val anyOf: List<String>, val route: String)

/**
 * Digital Halkhata (web 2026-12-28): its own main menu, right after LPG
 * Business. A halkhata is an event with a collection window; parties owing at
 * least its minimum due are invited by SMS or WhatsApp, and the report shows
 * what each paid inside the window. Keys are the web sidebar's own entry ids.
 *
 * The drawer also needs the branch's `halkhata_module` switch, as the web
 * sidebar checks it; every api/halkhata route refuses without it.
 */
object HalkhataMenu {

    const val PERM_VIEW = "halkhata.view"
    const val PERM_MANAGE = "halkhata.manage"
    const val PERM_SEND = "halkhata.send"

    const val ARG_ID = "id"
    const val ROUTE_HOME = "halkhata/home"
    const val ROUTE_LIST = "halkhata/list"
    const val ROUTE_NEW = "halkhata/new"
    const val ROUTE_EDIT = "halkhata/edit/{id}"
    const val ROUTE_INVITE = "halkhata/invite/{id}"
    const val ROUTE_REPORT = "halkhata/report/{id}"

    fun edit(id: Long) = "halkhata/edit/$id"
    fun invite(id: Long) = "halkhata/invite/$id"
    fun report(id: Long) = "halkhata/report/$id"

    val all: List<HalkhataItem> = listOf(
        HalkhataItem("halkhata_list", "Halkhata List", listOf(PERM_VIEW), ROUTE_LIST),
        HalkhataItem("halkhata_new", "New Halkhata", listOf(PERM_MANAGE), ROUTE_NEW),
    )

    /** The web's `halkhata` menuPermissions key. */
    val PARENT_PERMISSIONS: List<String> get() = MenuPermissions.map["halkhata"].orEmpty()

    fun visible(permissions: List<Permission>?): List<HalkhataItem> =
        all.filter { Permissions.hasAny(permissions, it.anyOf) }

    /** The text every new halkhata starts with (web DEFAULT_MESSAGE). The server adds the branch name to every SMS. */
    const val DEFAULT_MESSAGE =
        "প্রিয় {{party_name}}, শুভ নববর্ষ! {{event_date}} তারিখে আমাদের হালখাতায় আপনাকে আমন্ত্রণ।[[ স্থান: {{venue}}।]] আপনার বকেয়া {{due}} টাকা।"

    /** The server takes at most 50 parties a request; a bigger choice goes in turns (web BATCH). */
    const val BATCH = 50

    private val OPTIONAL = Regex("""\[\[(.*?)]]""", RegexOption.DOT_MATCHES_ALL)
    private val PLACEHOLDER = Regex("""\{\{\s*(\w+)\s*}}""")

    /** The same fill the server does: {{x}} replaced, a [[...]] part dropped when a placeholder in it is empty (web renderMessage). */
    fun renderMessage(body: String, data: Map<String, String>): String =
        body
            .replace(OPTIONAL) { m ->
                val part = m.groupValues[1]
                if (PLACEHOLDER.findAll(part).all { !data[it.groupValues[1]].isNullOrEmpty() }) part else ""
            }
            .replace(PLACEHOLDER) { m -> data[m.groupValues[1]].takeUnless { it.isNullOrEmpty() } ?: m.value }
            .replace(Regex("[ \t]{2,}"), " ")
            .trim()

    /** SMS parts the provider bills: Bangla (Unicode) is 70 a part, 67 when split; plain text 160 / 153 (web smsParts). */
    fun smsParts(text: String): Int {
        val unicode = text.any { it.code > 0x7F }
        val (one, many) = if (unicode) 70 to 67 else 160 to 153
        return if (text.length <= one) 1 else (text.length + many - 1) / many
    }
}
