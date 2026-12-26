package com.example.cashbookbd.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.cashbookbd.R

/** The first number in [phone], digits only: a customer's mobile box may hold two, or Bangla digits. */
internal fun phoneDigits(phone: String): String =
    phone.split(',', '/', ';').map { part -> part.filter { it.isDigit() }.map { it.digitToInt() }.joinToString("") }
        .firstOrNull { it.isNotEmpty() }.orEmpty()

/** The number as wa.me takes it: with the country code, 01... and 1... being Bangladeshi mobiles. */
internal fun whatsAppNumber(phone: String): String {
    val digits = phoneDigits(phone)
    return when {
        digits.startsWith("00") -> digits.drop(2)
        digits.startsWith("0") -> "88$digits"
        digits.length == 10 && digits.startsWith("1") -> "880$digits"
        else -> digits
    }
}

/** Opens the dialler with the number filled in; the user places the call. */
fun dialPhone(context: Context, phone: String) =
    context.openOrSay(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${phoneDigits(phone)}")))

/** Opens the WhatsApp chat with [message] typed in; the user sends it. */
fun openWhatsApp(context: Context, phone: String, message: String = "") {
    val text = if (message.isBlank()) "" else "?text=" + Uri.encode(message)
    context.openOrSay(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${whatsAppNumber(phone)}$text")))
}

/** Starts [intent], or says that no app here can open it. */
internal fun Context.openOrSay(intent: Intent) {
    runCatching { startActivity(intent) }
        .onFailure { Toast.makeText(this, R.string.common_no_app_for_this, Toast.LENGTH_LONG).show() }
}
