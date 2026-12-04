package com.example.cashbookbd.hotel

import com.example.cashbookbd.session.Permission
import com.example.cashbookbd.session.Permissions

/** One entry of the Hotel menu (the web sidebar's Hotel group). */
data class HotelItem(
    val key: String,
    val title: String,
    val anyOf: List<String>,
    /** false renders the entry greyed with "not available yet", as elsewhere. */
    val supported: Boolean = true,
)

/**
 * The web's Hotel group, in its order: the screens opened daily first, the
 * sitting-done-once setup last.
 *
 * Gated on permission alone, never on a business type. The web makes the same
 * choice for the same reason: the Real Estate check reads `business_type_id == 9`
 * and that id is auto-increment, so "Hotel / Motel" is 9 in one tenant's
 * database and 11 in another's. The hotel permissions are granted to nobody
 * when they are created, which draws the same line and cannot drift.
 */
object HotelMenu {

    const val DASHBOARD_KEY = "hotelDashboard"
    const val BOOKINGS_KEY = "hotelBookings"
    const val HALL_BOOKINGS_KEY = "hotelHallBookings"
    const val CALENDAR_KEY = "hotelCalendar"
    const val HOUSEKEEPING_KEY = "hotelHousekeeping"
    const val REPORTS_KEY = "hotelReports"
    const val SETUP_KEY = "hotelSetup"
    const val AMENITY_ISSUE_KEY = "hotelAmenityIssue"
    const val ASSET_PURCHASE_KEY = "hotelAssetPurchase"
    const val PAYMENT_ENTRY_KEY = "hotelPaymentEntry"
    const val RECEIVED_ENTRY_KEY = "hotelReceivedEntry"
    const val SETTLED_BOOKINGS_KEY = "hotelSettledBookings"
    const val BOOKING_DUE_KEY = "hotelBookingDue"

    /** The web's Bookings page tab "Settled Booking List" (HOTEL_BOOKING_TABS). */
    const val ROUTE_SETTLED_BOOKINGS = "hotel/bookings/settled"
    /** The web's own Booking-wise Due entry: Hotel Reports pinned to its Due tab. */
    const val ROUTE_BOOKING_DUE = "hotel/booking-due"

    const val ROUTE_ASSET_PURCHASE = "hotel/assets/purchase"
    const val ROUTE_PAYMENT_ENTRY = "hotel/payment-entry"
    const val ROUTE_RECEIVED_ENTRY = "hotel/received-entry"

    /** The setup screen's tabs, each on its own permission. */
    private val SETUP_ANY = listOf(
        "hotel.building.view",
        "hotel.floor.view",
        "hotel.room.type.view",
        "hotel.charge.type.view",
        "hotel.resource.view",
    )

    val all: List<HotelItem> = listOf(
        // No Dashboard row: as on the web, the hotel dashboard IS the main
        // Dashboard for a lodging branch (DashboardScreen), not a Hotel entry.
        // Bookings first: setup is a sitting done once, this is the screen
        // somebody opens every day.
        HotelItem(BOOKINGS_KEY, "Bookings", listOf("hotel.booking.view")),
        // Checked out with nothing owed — a tab beside Bookings on the web.
        HotelItem(SETTLED_BOOKINGS_KEY, "Settled Booking List", listOf("hotel.booking.view")),
        // Hall Booking (HALL_BOOKINGS_KEY) has no row: the web comments its
        // sidebar entry out. The screen stays wired at ROUTE_HALL_BOOKING.
        // What next week looks like — the question the bookings list cannot
        // answer.
        HotelItem(CALENDAR_KEY, "Calendar", listOf("hotel.booking.view")),
        // Opened every morning by somebody who does nothing else in here.
        HotelItem(HOUSEKEEPING_KEY, "Housekeeping", listOf("hotel.housekeeping.view")),
        // Either permission opens it — the storekeeper's, or the one that
        // sets the kits themselves. See AmenityKitController::due().
        HotelItem(AMENITY_ISSUE_KEY, "Amenity Issue", listOf("material.issue.create", "hotel.resource.view", "hotel.housekeeping.view")),
        // Payment / Received Entry moved to Transaction → Journal & Others (web).
        HotelItem(REPORTS_KEY, "Reports", listOf("hotel.report.view")),
        // Ended stays that still owe — the list to work down.
        HotelItem(BOOKING_DUE_KEY, "Booking-wise Due", listOf("hotel.booking.due.view")),
        HotelItem(SETUP_KEY, "Rooms & Seats Setup", SETUP_ANY),
    )

    /**
     * Any one of the five opens the menu — the setup screen's tabs are one
     * screen, and a role given only the room types still has to reach it.
     * The web's `hotel` menuPermissions key, verbatim, widened by the entries'
     * own permissions so a housekeeper reaches their board.
     */
    val PARENT_PERMISSIONS: List<String> = listOf(
        "hotel.building.view",
        "hotel.floor.view",
        "hotel.room.type.view",
        "hotel.resource.view",
        "hotel.booking.view",
    )

    // The web rule: a menu opens exactly when one of its entries does.
    fun hasParentAccess(permissions: List<Permission>?): Boolean =
        visible(permissions).isNotEmpty()

    fun visible(permissions: List<Permission>?): List<HotelItem> =
        all.filter { Permissions.hasAny(permissions, it.anyOf) }

    // ---- Routes of the setup screens that are drawn by hand -----------------
    // The buildings, floors, room types, facilities, sittings and charges ride
    // the shared list engine and are reached through Routes.appListView; these
    // are the screens that engine cannot draw — a form whose fields depend on
    // each other, a drawing, a grid — and the navigation graph wires them by
    // these names.
    const val ROUTE_AMENITY_KITS = "hotel/setup/amenity-kits"
    const val ROUTE_AMENITY_ISSUE = "hotel/amenity-issue"
    const val ROUTE_ROOMS = "hotel/setup/rooms"
    const val ROUTE_ROOM_ID_ARG = "id"
    /** Optional id: absent means "a new room". */
    const val ROUTE_ROOM_FORM = "hotel/setup/rooms/form?id={id}"
    fun roomForm(id: Long?): String = "hotel/setup/rooms/form" + (id?.let { "?id=$it" } ?: "")
    const val ROUTE_LAYOUT = "hotel/setup/layout"
    const val ROUTE_TAX_RATES = "hotel/setup/tax-rates"
    const val ROUTE_HALL_BOOKING = "hotel/hall-bookings"

    // ------------------------------------------------------------------
    //  Routes of the money-side screens — the folio, its papers, check-out,
    //  cancellation, the edit after the fact, the walk-in sale.
    //
    //  Kept here rather than beside the other hotel routes in Routes because
    //  AppNavigation is wired by another hand this week; the composable()
    //  entries read these constants and builders. Booking ids travel as Long
    //  nav args; the receipt's paymentId is optional (LongType, default 0 =
    //  none) and the paper screen takes it as null.
    // ------------------------------------------------------------------

    const val BOOKING_ID_ARG = "bookingId"
    const val PAYMENT_ID_ARG = "paymentId"

    const val ROUTE_FOLIO = "hotel/bookings/{bookingId}/folio"
    const val ROUTE_BILL_PAPER = "hotel/bookings/{bookingId}/paper?paymentId={paymentId}"
    const val ROUTE_CHECKOUT = "hotel/bookings/{bookingId}/checkout"
    const val ROUTE_CANCEL = "hotel/bookings/{bookingId}/cancel"
    const val ROUTE_NO_SHOW = "hotel/bookings/{bookingId}/no-show"
    const val ROUTE_REGISTRATION_CARD = "hotel/bookings/{bookingId}/registration-card"
    const val ROUTE_MOVE_ROOM = "hotel/bookings/{bookingId}/move"
    const val ROUTE_GUEST_PROFILE = "hotel/guest-profile?nid={nid}&mobile={mobile}"
    const val ROUTE_EDIT = "hotel/bookings/{bookingId}/edit"
    const val ROUTE_WALK_IN = "hotel/bookings/walk-in"

    fun folio(bookingId: Long): String = "hotel/bookings/$bookingId/folio"

    /** The bill, or — with a [paymentId] — one money receipt. */
    fun billPaper(bookingId: Long, paymentId: Long? = null): String =
        "hotel/bookings/$bookingId/paper" + (paymentId?.let { "?paymentId=$it" } ?: "")

    fun checkOut(bookingId: Long): String = "hotel/bookings/$bookingId/checkout"
    fun cancel(bookingId: Long): String = "hotel/bookings/$bookingId/cancel"
    fun noShow(bookingId: Long): String = "hotel/bookings/$bookingId/no-show"
    fun registrationCard(bookingId: Long): String = "hotel/bookings/$bookingId/registration-card"
    fun moveRoom(bookingId: Long): String = "hotel/bookings/$bookingId/move"

    /** Either key alone is enough; both travel when both are known. */
    fun guestProfile(nationalId: String, mobile: String): String {
        val encode = { v: String -> java.net.URLEncoder.encode(v, "UTF-8") }
        return "hotel/guest-profile?nid=${encode(nationalId)}&mobile=${encode(mobile)}"
    }
    fun edit(bookingId: Long): String = "hotel/bookings/$bookingId/edit"
}
