package com.example.cashbookbd.ui.hotel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.repository.HotelBookingDetail
import com.example.cashbookbd.data.repository.HotelBookingRow
import com.example.cashbookbd.data.repository.HotelFolio
import com.example.cashbookbd.data.repository.HotelFolioRepository
import com.example.cashbookbd.ui.components.AppDialogFrame
import com.example.cashbookbd.ui.components.AppLoader
import com.example.cashbookbd.ui.components.LinkButton
import com.example.cashbookbd.ui.components.PrimaryButton
import com.example.cashbookbd.ui.components.Text
import com.example.cashbookbd.ui.theme.AppFontWeight
import com.example.cashbookbd.ui.theme.appColors

/**
 * One booking, read in full, from the bookings list — opened by pressing the
 * booking number (web BookingDetailsDialog.tsx, BookingsScreen.tsx:838-848).
 *
 * READ-ONLY, and two reads, as on the web: the booking from `bookings/edit/{id}`
 * (rooms, beds, sittings, payer's name) and the money from the bill
 * (`bookings/folio/{id}`). The bill is behind its own permission, so a clerk who
 * may see bookings but not bills gets the booking without the money section.
 *
 * @param onOpenBill null where the row offers no bill (cancelled, expired, no-show).
 */
@Composable
internal fun HotelBookingDetailsDialog(
    row: HotelBookingRow,
    onOpenBill: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val repository = remember { HotelFolioRepository.get(context.applicationContext) }
    var detail by remember(row.id) { mutableStateOf<HotelBookingDetail?>(null) }
    var folio by remember(row.id) { mutableStateOf<HotelFolio?>(null) }
    var loading by remember(row.id) { mutableStateOf(true) }
    var failed by remember(row.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(row.id) {
        loading = true
        failed = null
        when (val r = repository.fetchBookingForEdit(row.id)) {
            is Resource.Success -> detail = r.data
            is Resource.Error -> failed = r.message.ifBlank { "The booking could not be read." }
            Resource.Loading -> Unit
        }
        // The bill failing (no permission, or no bill yet) does not take the booking down with it.
        folio = (repository.fetchFolio(row.id) as? Resource.Success)?.data
        loading = false
    }

    val d = detail
    val booking = d?.booking
    val walkIn = (booking?.bookingType ?: row.bookingType) == "walk_in"
    val stayKind = booking?.stayKind ?: row.stayKind
    val status = booking?.status ?: row.status
    // A hall is folded into `rooms` as well, and said in full under Halls — so it is not listed twice.
    val hallIds = d?.sittings.orEmpty().map { it.resourceId }.toSet()
    val roomRows = d?.rooms.orEmpty().filter { it.roomId !in hallIds }
    val muted = MaterialTheme.appColors.textMuted

    AppDialogFrame(
        title = row.bookingNo.ifBlank { "Booking #${row.id}" },
        onDismiss = onDismiss,
        confirmButton = {
            if (onOpenBill != null) {
                PrimaryButton(
                    text = "Open bill",
                    onClick = {
                        onDismiss()
                        onOpenBill()
                    },
                    compact = true,
                )
            } else {
                LinkButton(text = "Close", onClick = onDismiss)
            }
        },
        dismissButton = if (onOpenBill != null) {
            { LinkButton(text = "Close", onClick = onDismiss) }
        } else {
            null
        },
        content = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HotelStatusChip(status = status, guestsCount = row.guestsCount)
                    if (stayKind.isNotBlank() && stayKind != "paid") {
                        Text(
                            text = if (stayKind == "house_use") "House use" else "Complimentary",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = AppFontWeight.SemiBold,
                            color = MaterialTheme.appColors.warning,
                        )
                    }
                }
                Text(
                    text = buildString {
                        append(typeLabel(booking?.bookingType ?: row.bookingType))
                        val bookedOn = d?.bookingDate?.ifBlank { null } ?: row.bookingDate.ifBlank { null }
                        if (bookedOn != null) append(" · Booked on ").append(hotelDate(bookedOn))
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = muted,
                )

                failed?.let {
                    Text(text = it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.danger)
                }

                DetailSection("Guest") {
                    DetailRow("Name", booking?.bookerName ?: row.bookerName)
                    DetailRow("Mobile", booking?.bookerMobile ?: row.bookerMobile)
                    DetailRow("Bill paid by", d?.billedToPartyName.orEmpty())
                    DetailRow("Bill in the name of", booking?.billName.orEmpty())
                    DetailRow("Payment terms", capitalise(d?.paymentTerms.orEmpty()))
                }

                DetailSection(if (walkIn) "Sale" else "Stay") {
                    if (walkIn) {
                        DetailRow("Date", hotelDate(booking?.checkInDate ?: row.checkInDate))
                    } else {
                        DetailRow("Arrival", hotelDate(booking?.checkInDate ?: row.checkInDate))
                        DetailRow("Departure", hotelDate(booking?.checkOutDate ?: row.checkOutDate))
                        DetailRow("Nights", (booking?.nights ?: row.nights).toString())
                        val adults = d?.statedAdults ?: row.statedAdults
                        val children = d?.statedChildren ?: row.statedChildren
                        DetailRow(
                            "Guests (stated)",
                            "$adults ${if (adults == 1) "adult" else "adults"}" +
                                if (children > 0) ", $children children" else "",
                        )
                        val named = d?.guestsCount ?: row.guestsCount
                        if (named > 0) DetailRow("Named at the desk", named.toString())
                    }
                    val holdUntil = d?.holdUntil?.ifBlank { null } ?: row.holdUntil.ifBlank { null }
                    if (status == "hold" && holdUntil != null) DetailRow("Held until", hotelDate(holdUntil))
                    val why = d?.stayKindReason?.ifBlank { null } ?: row.stayKindReason
                    if (stayKind.isNotBlank() && stayKind != "paid") DetailRow("Why not charged", why)
                }

                if (loading && d == null) {
                    AppLoader()
                }

                if (roomRows.isNotEmpty()) {
                    DetailSection("Rooms") {
                        roomRows.forEach { room ->
                            DetailLine(
                                left = room.displayName.ifBlank { "#${room.roomId}" },
                                middle = buildString {
                                    append(
                                        if (room.letAs == "seat") "${room.beds} ${if (room.beds == 1) "bed" else "beds"}" else "Whole room"
                                    )
                                    append(" · ")
                                    if (room.nights > 0) {
                                        append(room.nights).append(" (").append(hotelDate(room.firstNight))
                                        if (room.nights > 1) append(" → ").append(hotelDate(room.lastNight))
                                        append(")")
                                    } else {
                                        append("—")
                                    }
                                },
                                right = hotelMoney(room.rentTotal),
                            )
                        }
                    }
                }

                // One line per sitting: a wedding is the evening of one day and the morning of the next.
                if (d != null && d.sittings.isNotEmpty()) {
                    DetailSection("Halls") {
                        d.sittings.forEach { s ->
                            DetailLine(
                                left = s.hall.ifBlank { "—" },
                                middle = "${s.sitting.ifBlank { "—" }} · ${hotelDate(s.date)}",
                                right = hotelMoney(s.rent),
                            )
                        }
                    }
                }

                // Money: only where the bill could be read.
                folio?.let { f ->
                    DetailSection("Bill") {
                        DetailRow("Billed", hotelMoney(f.totals.rounded))
                        DetailRow("Discount", hotelMoney(f.totals.discount))
                        DetailRow("Paid", hotelMoney(f.paid))
                        // Negative is money in hand — an advance with nothing billed yet — not a debt.
                        DetailRow(
                            if (f.balance < 0) "In hand" else "Due",
                            hotelMoney(Math.abs(f.balance)),
                            valueColor = if (f.balance > 0) MaterialTheme.appColors.danger else null,
                        )
                        if (f.unbilledNights > 0) {
                            Text(
                                text = if (f.unbilledNights == 1) {
                                    "1 night is held but not billed yet."
                                } else {
                                    "${f.unbilledNights} nights are held but not billed yet."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.appColors.warning,
                            )
                        }
                        if (f.payments.isEmpty()) {
                            Text("No money taken yet.", style = MaterialTheme.typography.labelSmall, color = muted)
                        } else {
                            HorizontalDivider(color = MaterialTheme.appColors.divider)
                            f.payments.forEach { p ->
                                DetailLine(
                                    left = p.paymentNo.ifBlank { "—" },
                                    middle = "${hotelDate(p.paymentDate)} · ${purposeLabel(p.purpose)} · ${capitalise(p.method)}",
                                    right = hotelMoney(p.amount),
                                )
                            }
                        }
                    }
                }

                val notes = booking?.notes.orEmpty()
                if (notes.isNotBlank()) {
                    DetailSection("Notes") {
                        Text(notes, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
    )
}

@Composable
private fun DetailSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = AppFontWeight.SemiBold,
            color = MaterialTheme.appColors.textMuted,
        )
        content()
    }
}

/** One label and its answer. A blank answer is left out rather than drawn as a dash. */
@Composable
private fun DetailRow(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color? = null) {
    if (value.isBlank()) return
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.appColors.textMuted, modifier = Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = AppFontWeight.SemiBold,
            color = valueColor ?: MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun DetailLine(left: String, middle: String, right: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            Text(left, style = MaterialTheme.typography.bodySmall, fontWeight = AppFontWeight.SemiBold)
            Text(middle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.appColors.textMuted)
        }
        Text(right, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End)
    }
}

private fun typeLabel(type: String): String = when (type) {
    "individual" -> "Individual"
    "group" -> "Group"
    "corporate" -> "Corporate"
    "walk_in" -> "Walk-in (no room)"
    else -> capitalise(type)
}

private fun purposeLabel(purpose: String): String = when (purpose) {
    "advance" -> "Advance"
    "settlement" -> "Settlement"
    "refund" -> "Refund"
    else -> capitalise(purpose)
}

private fun capitalise(text: String): String =
    if (text.isBlank()) "" else text.replaceFirstChar { it.uppercase() }.replace('_', ' ')
