package com.example.cashbookbd.data.repository

import android.content.Context
import com.example.cashbookbd.core.Resource
import com.example.cashbookbd.data.remote.ReportApiService
import com.example.cashbookbd.di.ServiceLocator
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.io.IOException

// ---------------------------------------------------------------------------
//  What the setup screens read and write
// ---------------------------------------------------------------------------

/** A kind of bookable thing (`resources/types`): room, hall, community centre… */
data class HotelResourceType(
    val id: Long,
    val code: String,
    val name: String,
    /** night for a room, slot for a hall — the fact that decides half the form. */
    val rateUnit: String,
) {
    val isRoom: Boolean get() = code == "room"
    /** Let by the sitting, measured in chairs — never in beds. */
    val isHall: Boolean get() = rateUnit == "slot"
}

/** One entry of a `…/ddl` answer, with the extras the room form reads off it. */
data class HotelDdlOption(
    val value: Long,
    val label: String,
    val label2: String = "",
    /** Facilities only: room / hall / both. */
    val appliesTo: String = "",
    /** Room types only: what picking one fills the form in with. */
    val capacity: Int? = null,
    val defaultSeatCount: Int? = null,
    val defaultSaleMode: String? = null,
    val defaultWholeRent: String? = null,
    val defaultSeatRent: String? = null,
)

/**
 * One line of what a room type is made up with — a soap, a towel, per room or per guest.
 * [productId]/[productName] carry the EXPENSE ITEM (asset_items, kind expense; API
 * item_id / item_name, AmenityKitController.php:146-149). 0 = a line still on an old
 * shop product, which cannot be saved back (web AmenityKitsTab.tsx:173-183).
 */
data class HotelAmenityKitItem(
    val id: Long,
    val productId: Long,
    val productName: String,
    val unitName: String,
    val quantity: Double,
    /** room / guest — counted once per room, or once per person in it. */
    val basis: String,
    val notes: String,
)

/** The standard one room type is issued against — §4.3. Issues nothing itself. */
data class HotelAmenityKit(
    val id: Long,
    val roomTypeId: Long,
    val roomTypeName: String,
    val name: String,
    val notes: String,
    val status: Boolean,
    val items: List<HotelAmenityKitItem>,
)

/** A room type, and whether it has a kit yet. */
data class HotelAmenityRoomType(val id: Long, val name: String, val capacity: Int, val hasKit: Boolean)

data class HotelAmenityKitsView(
    val kits: List<HotelAmenityKit>,
    val roomTypes: List<HotelAmenityRoomType>,
    val note: String,
)

/** One product still owed against the kits, for the range asked. */
data class HotelAmenityDueRow(
    val productId: Long,
    val productName: String,
    val unitName: String,
    val basis: String,
    val expected: Double,
    val issued: Double,
    val due: Double,
)

/** A product already covered by what has gone out — named, not hidden. */
data class HotelAmenityDueSettled(
    val productId: Long,
    val productName: String,
    val unitName: String,
    val expected: Double,
    val issued: Double,
)

data class HotelAmenityDue(
    val from: String,
    val to: String,
    val roomNights: Int,
    val rows: List<HotelAmenityDueRow>,
    val settled: List<HotelAmenityDueSettled>,
    val note: String,
)

// ---- The store of expense items (`hotel-setup/item-stock/*`) --------------
// Assets → Items of kind Expense (meat, soap, shampoo), bought on the Asset
// Purchase screen. Everything here is QUANTITY; nothing posts.

/** One expense item, with what is on hand on the entry's date (`item-stock/items`). */
data class HotelStockItem(
    val id: Long,
    val name: String,
    val code: String,
    val headName: String,
    val unitName: String,
    val onHand: Double,
)

/** One entry of the store: an issue, an opening or a count adjustment (`item-stock/moves`). */
data class HotelStockMove(
    val id: Long,
    /** issue / opening / adjust. */
    val kind: String,
    val moveNo: String,
    val moveDate: String,
    val buildingName: String,
    val bookingNo: String,
    val receivedBy: String,
    val itemCount: Int,
    val totalQty: Double,
)

data class HotelStockMovesPage(val rows: List<HotelStockMove>, val currentPage: Int, val lastPage: Int)

/** One line of an entry (`item-stock/moves/{id}`): issue stored negative; adjust carries the count. */
data class HotelStockMoveLine(
    val id: Long,
    val itemId: Long,
    val itemName: String,
    val headName: String,
    val unitName: String,
    val quantity: Double,
    val counted: Double?,
)

/** One line being saved: quantity for issue / opening, the count for an adjustment. */
data class HotelStockLineDraft(val itemId: Long, val quantity: Double)

/** One item of the Stock Balance (`item-stock/balance`). */
data class HotelStockBalanceRow(
    val itemId: Long,
    val itemName: String,
    val unitName: String,
    val headName: String,
    val opening: Double,
    val bought: Double,
    val adjusted: Double,
    val issued: Double,
    val closing: Double,
    /** Closing at the average price paid — information, never a Balance Sheet figure. */
    val value: Double,
)

data class HotelStockBalance(
    val from: String,
    val to: String,
    val rows: List<HotelStockBalanceRow>,
    val heads: List<HotelDdlOption>,
    val totalValue: Double,
    val note: String,
)

data class HotelStockLedgerRow(
    val date: String,
    val ref: String,
    /** purchase / issue / opening / adjust. */
    val kind: String,
    val note: String,
    val qtyIn: Double,
    val qtyOut: Double,
    val balance: Double,
)

/** One item's ledger (`item-stock/ledger/{itemId}`). */
data class HotelStockLedger(
    val itemName: String,
    val headName: String,
    val unitName: String,
    val from: String,
    val to: String,
    val opening: Double,
    val closing: Double,
    val rows: List<HotelStockLedgerRow>,
)

/** One row of the rooms list (`hotel-setup/resources`). Seats are not listed — they are reached through their room. */
data class HotelResourceRow(
    val id: Long,
    val code: String,
    val name: String,
    val displayName: String,
    /** The type's code: room / hall / community_centre / … */
    val kind: String,
    val typeName: String,
    val buildingName: String,
    val floorName: String,
    val roomTypeName: String,
    val saleMode: String,
    val capacity: Int,
    val rent: Double?,
    val seatsCount: Int,
    val activeSeatsCount: Int,
    val status: Int,
    val facilities: List<String>,
    val description: String,
)

data class HotelResourcePage(
    val rows: List<HotelResourceRow>,
    val currentPage: Int,
    val lastPage: Int,
    val total: Int,
)

/** One bed of a room, as the seat editor reads and writes it. */
data class HotelSeatRow(
    val id: Long,
    val code: String,
    val name: String,
    val rent: Double?,
    val status: Int,
) {
    val label: String get() = if (name.isNotBlank()) "$code · $name" else "Seat $code"
}

/** One room with its beds and its ticks (`resources/edit/{id}`) — what the form loads. */
data class HotelResourceDetail(
    val id: Long,
    val resourceTypeId: Long?,
    val buildingId: Long?,
    val floorId: Long?,
    val roomTypeId: Long?,
    val code: String,
    val name: String,
    val displayName: String,
    val saleMode: String,
    val capacity: Int,
    val rent: String,
    val status: Int,
    val sortOrder: Int,
    val description: String,
    val facilityIds: List<Long>,
    val seats: List<HotelSeatRow>,
) {
    val activeSeatCount: Int get() = seats.count { it.status == 1 }
}

/** What the room form sends. Text where the box is text: the server parses. */
data class HotelRoomDraft(
    val resourceTypeId: Long,
    val buildingId: Long,
    val floorId: Long?,
    val roomTypeId: Long?,
    val code: String,
    val name: String,
    val saleMode: String,
    val capacity: Int,
    val rent: String,
    val seatCount: Int?,
    val seatRent: String?,
    val description: String,
    /** Sent even when empty — an empty list is the answer "none of them". */
    val facilityIds: List<Long>,
    val status: Int,
    val sortOrder: Int = 0,
)

/** One room on the property drawing. */
data class LayoutRoom(
    val id: Long,
    val code: String,
    val name: String,
    val displayName: String,
    val kind: String,
    val roomTypeId: Long?,
    val roomType: String,
    val roomTypeCode: String,
    val saleMode: String,
    val capacity: Int,
    val rent: Double?,
    val status: Int,
    val description: String,
    val facilities: List<String>,
    /** Null on a room; a hall carries the property's sittings (maybe none). */
    val sittings: List<String>?,
    val beds: Int,
    val activeBeds: Int,
    val seatRentMin: Double?,
    val seatRentMax: Double?,
) {
    val isHall: Boolean get() = kind == "hall" || kind == "community_centre"
    val isActive: Boolean get() = status == 1
}

data class HotelLayoutFloor(
    val id: Long,
    val name: String,
    val floorNo: Int?,
    val status: Int,
    val rooms: List<LayoutRoom>,
)

data class LayoutBuilding(
    val id: Long,
    val name: String,
    val code: String,
    val status: Int,
    /** Ground-first, as the server sends them; the drawing reverses. */
    val floors: List<HotelLayoutFloor>,
    val unfloored: List<LayoutRoom>,
    val roomsCount: Int,
    val bedsCount: Int,
    val hallsCount: Int,
    val seatsCount: Int,
    val rentMin: Double?,
    val rentMax: Double?,
    val seatRentMin: Double?,
    val seatRentMax: Double?,
)

/** When the property's day turns over — branch metas, surfaced beside the rooms. */
data class HotelTimes(
    val checkIn: String,
    val checkOut: String,
    val holdHours: Int,
    val holdMaxHours: Int,
)

data class HotelLayout(
    val buildings: List<LayoutBuilding>,
    val times: HotelTimes?,
)

/** One row of the service-charge history. */
data class HotelTaxRateRow(
    val id: Long,
    val taxType: String,
    val rate: Double,
    val effectiveFrom: String,
    val effectiveTo: String,
    val notes: String,
    val isShipped: Boolean,
    val inForce: Boolean,
) {
    /** Only a rate of this property's own that has not started yet may go. */
    val removable: Boolean get() = !isShipped && !inForce && effectiveTo.isBlank()
}

data class HotelTaxRates(
    val rows: List<HotelTaxRateRow>,
    /** What a bill made today would carry — worked out by the bill's own lookup. */
    val currentServiceCharge: Double,
    val on: String,
    val note: String,
)

/** A sitting the property sells (`bookings/halls` → slots). */
data class HallSlot(val id: Long, val code: String, val name: String, val label: String)

/** One cell of the hall grid: a sitting and what it is doing on that date. */
data class HallSitting(
    val slotId: Long,
    val slot: String,
    val label: String,
    /** free / closed / held / booked / checked_in. */
    val state: String,
    val blockedReason: String,
    val takenBy: String,
) {
    val isFree: Boolean get() = state == "free"
}

data class HallRow(
    val id: Long,
    val code: String,
    val name: String,
    val capacity: Int,
    /** The price of ONE sitting, never of a night. Null = no rate, not for sale. */
    val rent: Double?,
    val building: String,
    val date: String,
    val sittings: List<HallSitting>,
) {
    val displayName: String get() = name.ifBlank { code }
}

data class HallAvailability(
    val date: String,
    val slots: List<HallSlot>,
    val halls: List<HallRow>,
    val freeCount: Int,
)

/** One sitting being taken: a hall, a date and a part of that day. */
data class HallSittingPick(val resourceId: Long, val date: String, val slotId: Long)

// ---------------------------------------------------------------------------

/**
 * The hotel setup's own reads and writes: rooms and their beds, the property
 * drawing, the service charge, and the hall grid.
 *
 * Separate from [HotelRepository] because that one is the desk's — bookings,
 * arrivals — and this one is the back office's. The buildings, floors, room
 * types, facilities and sittings still ride the shared AppList/CrudForms
 * engines; what lands here is what those engines cannot draw: a form whose
 * fields depend on each other, a drawing, a grid.
 *
 * Every refusal is a SENTENCE from the server and is handed on verbatim —
 * "this building already has a room numbered 301" is the answer, not a fault.
 */
class HotelSetupRepository(
    private val api: ReportApiService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    // ---- Dropdowns --------------------------------------------------------

    /** The kinds a resource may be. The seat is not offered: a bed is made by splitting a room. */
    suspend fun fetchResourceTypes(): Resource<List<HotelResourceType>> = guard {
        when (val read = read(api.get("hotel-setup/resources/types", emptyMap()), SETUP_DENIED)) {
            is Read.Failed -> read.error
            is Read.Ok -> Resource.Success(
                read.payload.rows().mapNotNull { o ->
                    HotelResourceType(
                        id = o.long("id") ?: return@mapNotNull null,
                        code = o.text("code"),
                        name = o.text("name"),
                        rateUnit = o.text("rate_unit"),
                    )
                }
            )
        }
    }

    suspend fun fetchBuildingDdl(branchId: Long? = null): Resource<List<HotelDdlOption>> =
        fetchDdl("hotel-setup/buildings/ddl", buildMap { branchId?.let { put("branch_id", it.toString()) } })

    // ---- Amenity kits — §4.3 ------------------------------------------

    /** The property's kits, and the room types still without one. */
    suspend fun fetchAmenityKits(): Resource<HotelAmenityKitsView> = guard {
        when (val read = read(api.get("hotel-setup/amenity-kits", emptyMap()), SETUP_DENIED)) {
            is Read.Failed -> read.error
            is Read.Ok -> {
                val payload = read.payload?.takeIf { it.isJsonObject }?.asJsonObject
                    ?: return@guard Resource.Error("The amenity kits could not be read.")
                Resource.Success(
                    HotelAmenityKitsView(
                        kits = payload.get("rows").rows().map { it.toAmenityKit() },
                        roomTypes = payload.get("room_types").rows().mapNotNull { o ->
                            val id = o.long("id") ?: return@mapNotNull null
                            HotelAmenityRoomType(
                                id = id,
                                name = o.text("name"),
                                capacity = o.int("capacity") ?: 0,
                                hasKit = o.flag("has_kit"),
                            )
                        },
                        note = read.payload.takeIf { it.isJsonObject }?.asJsonObject?.text("note").orEmpty(),
                    )
                )
            }
        }
    }

    /** Writes a kit, list and all — the item list REPLACES what was there. */
    suspend fun saveAmenityKit(
        roomTypeId: Long,
        name: String,
        notes: String,
        status: Boolean,
        items: List<HotelAmenityKitItem>,
    ): Resource<HotelAmenityKit> = guard {
        val body = JsonObject().apply {
            addProperty("room_type_id", roomTypeId)
            addProperty("name", name.trim())
            notes.trim().takeIf { it.isNotEmpty() }?.let { addProperty("notes", it) }
            addProperty("status", status)
            add(
                "items",
                JsonArray().apply {
                    items.forEach { item ->
                        add(
                            JsonObject().apply {
                                addProperty("item_id", item.productId)
                                addProperty("quantity", item.quantity)
                                addProperty("basis", item.basis)
                                item.notes.trim().takeIf { it.isNotEmpty() }?.let { addProperty("notes", it) }
                            }
                        )
                    }
                },
            )
        }
        when (val read = read(api.postObjectRaw("hotel-setup/amenity-kits/store", body), SETUP_DENIED)) {
            is Read.Failed -> read.error
            is Read.Ok -> {
                val payload = read.payload?.takeIf { it.isJsonObject }?.asJsonObject
                    ?: return@guard Resource.Error("The kit could not be read back.")
                Resource.Success(payload.toAmenityKit())
            }
        }
    }

    suspend fun deleteAmenityKit(id: Long): Resource<String> =
        postForMessage("hotel-setup/amenity-kits/delete/$id", JsonObject(), "Kit removed")

    /**
     * What the rooms are still owed for [from]..[to] — the numbers behind
     * "Load from amenity kits" on the issue form. Issues nothing itself.
     */
    suspend fun fetchAmenityDue(from: String, to: String, buildingId: Long?): Resource<HotelAmenityDue> = guard {
        val params = buildMap {
            put("from", from)
            put("to", to)
            buildingId?.let { put("building_id", it.toString()) }
        }
        when (val read = read(api.get("hotel-setup/amenity-kits/due", params), "You do not have permission to see what is due.")) {
            is Read.Failed -> read.error
            is Read.Ok -> {
                val payload = read.payload?.takeIf { it.isJsonObject }?.asJsonObject
                    ?: return@guard Resource.Error("Could not read what is due.")
                Resource.Success(
                    HotelAmenityDue(
                        from = payload.text("from"),
                        to = payload.text("to"),
                        roomNights = payload.obj("coverage")?.int("room_nights") ?: 0,
                        rows = payload.get("rows").rows().mapNotNull { o ->
                            // The kits now hold expense items (item_id / item_name,
                            // AmenityKitController.php:363-380); product_* is the old shape.
                            val productId = o.long("item_id") ?: o.long("product_id") ?: return@mapNotNull null
                            HotelAmenityDueRow(
                                productId = productId,
                                productName = o.text("item_name").ifBlank { o.text("product_name") },
                                unitName = o.text("unit_name"),
                                basis = o.text("basis"),
                                expected = o.text("expected").toDoubleOrNull() ?: 0.0,
                                issued = o.text("issued").toDoubleOrNull() ?: 0.0,
                                due = o.text("due").toDoubleOrNull() ?: 0.0,
                            )
                        },
                        settled = payload.get("settled").rows().mapNotNull { o ->
                            val productId = o.long("item_id") ?: o.long("product_id") ?: return@mapNotNull null
                            HotelAmenityDueSettled(
                                productId = productId,
                                productName = o.text("item_name").ifBlank { o.text("product_name") },
                                unitName = o.text("unit_name"),
                                expected = o.text("expected").toDoubleOrNull() ?: 0.0,
                                issued = o.text("issued").toDoubleOrNull() ?: 0.0,
                            )
                        },
                        note = payload.text("note"),
                    )
                )
            }
        }
    }

    // ---- The store of expense items (web AmenityIssue.tsx / AmenityIssueForm.tsx) ----

    /** The items, with what is on hand on [asOf] (web AmenityIssueForm.tsx:120-133). */
    suspend fun fetchStockItems(asOf: String): Resource<List<HotelStockItem>> = guard {
        when (val read = read(api.get("hotel-setup/item-stock/items", mapOf("as_of" to asOf)), STOCK_DENIED)) {
            is Read.Failed -> read.error
            is Read.Ok -> Resource.Success(
                read.payload.rows().mapNotNull { o ->
                    HotelStockItem(
                        id = o.long("id") ?: return@mapNotNull null,
                        name = o.text("name"),
                        code = o.text("code"),
                        headName = o.text("head_name"),
                        unitName = o.text("unit_name"),
                        onHand = o.text("on_hand").toDoubleOrNull() ?: 0.0,
                    )
                }
            )
        }
    }

    /** The entries, ten a page (web AmenityIssue.tsx:133-155). */
    suspend fun fetchStockMoves(
        page: Int,
        kind: String?,
        from: String,
        to: String,
        search: String,
    ): Resource<HotelStockMovesPage> = guard {
        val params = buildMap {
            put("page", page.toString())
            put("per_page", "10")
            kind?.takeIf { it.isNotBlank() }?.let { put("kind", it) }
            put("from", from)
            put("to", to)
            search.trim().takeIf { it.isNotEmpty() }?.let { put("search", it) }
        }
        when (val read = read(api.get("hotel-setup/item-stock/moves", params), STOCK_DENIED)) {
            is Read.Failed -> read.error
            is Read.Ok -> {
                val p = read.payload?.takeIf { it.isJsonObject }?.asJsonObject
                Resource.Success(
                    HotelStockMovesPage(
                        rows = p?.get("data").rows().mapNotNull { o ->
                            HotelStockMove(
                                id = o.long("id") ?: return@mapNotNull null,
                                kind = o.text("kind"),
                                moveNo = o.text("move_no"),
                                moveDate = o.text("move_date").take(10),
                                buildingName = o.text("building_name"),
                                bookingNo = o.text("booking_no"),
                                receivedBy = o.text("received_by"),
                                itemCount = o.int("item_count") ?: 0,
                                totalQty = o.text("total_qty").toDoubleOrNull() ?: 0.0,
                            )
                        },
                        currentPage = p?.int("current_page") ?: page,
                        lastPage = p?.int("last_page") ?: 1,
                    )
                )
            }
        }
    }

    /** One entry's lines (web AmenityIssue.tsx:166-179). */
    suspend fun fetchStockMoveLines(id: Long): Resource<List<HotelStockMoveLine>> = guard {
        when (val read = read(api.get("hotel-setup/item-stock/moves/$id", emptyMap()), STOCK_DENIED)) {
            is Read.Failed -> read.error
            is Read.Ok -> {
                val p = read.payload?.takeIf { it.isJsonObject }?.asJsonObject
                Resource.Success(
                    p?.get("lines").rows().mapNotNull { o ->
                        HotelStockMoveLine(
                            id = o.long("id") ?: return@mapNotNull null,
                            itemId = o.long("item_id") ?: 0L,
                            itemName = o.text("item_name"),
                            headName = o.text("head_name"),
                            unitName = o.text("unit_name"),
                            quantity = o.text("quantity").toDoubleOrNull() ?: 0.0,
                            counted = o.text("counted").toDoubleOrNull(),
                        )
                    }
                )
            }
        }
    }

    /**
     * Saves an issue, an opening or a count adjustment (web AmenityIssueForm.tsx:272-325).
     * An adjustment sends what the count found (`counted`); the others `quantity`.
     * The server's sentence comes back, including which items went below nought.
     */
    suspend fun storeStockMove(
        kind: String,
        moveDate: String,
        buildingId: Long?,
        bookingId: Long?,
        receivedBy: String,
        note: String,
        lines: List<HotelStockLineDraft>,
    ): Resource<String> = guard {
        val isIssue = kind == "issue"
        val body = JsonObject().apply {
            addProperty("kind", kind)
            addProperty("move_date", moveDate)
            if (isIssue) {
                buildingId?.let { addProperty("hotel_building_id", it) }
                bookingId?.let { addProperty("hotel_booking_id", it) }
                receivedBy.trim().takeIf { it.isNotEmpty() }?.let { addProperty("received_by", it) }
            }
            note.trim().takeIf { it.isNotEmpty() }?.let { addProperty("note", it) }
            add(
                "lines",
                JsonArray().apply {
                    lines.forEach { line ->
                        add(
                            JsonObject().apply {
                                addProperty("item_id", line.itemId)
                                addProperty(if (kind == "adjust") "counted" else "quantity", line.quantity)
                            }
                        )
                    }
                },
            )
        }
        postForMessage("hotel-setup/item-stock/store", body, "Saved")
    }

    /** Removes one entry (web AmenityIssue.tsx:181-195). */
    suspend fun deleteStockMove(id: Long): Resource<String> = guard {
        postForMessage("hotel-setup/item-stock/delete/$id", JsonObject(), "Deleted")
    }

    /** The Stock Balance over a range, optionally for one head (web AmenityIssue.tsx:377-396). */
    suspend fun fetchStockBalance(from: String, to: String, headId: Long?): Resource<HotelStockBalance> = guard {
        val params = buildMap {
            put("from", from)
            put("to", to)
            headId?.let { put("head_id", it.toString()) }
        }
        when (val read = read(api.get("hotel-setup/item-stock/balance", params), STOCK_DENIED)) {
            is Read.Failed -> read.error
            is Read.Ok -> {
                val p = read.payload?.takeIf { it.isJsonObject }?.asJsonObject
                    ?: return@guard Resource.Error("The stock could not be read.")
                Resource.Success(
                    HotelStockBalance(
                        from = p.text("from"),
                        to = p.text("to"),
                        rows = p.get("rows").rows().mapNotNull { o ->
                            HotelStockBalanceRow(
                                itemId = o.long("item_id") ?: return@mapNotNull null,
                                itemName = o.text("item_name"),
                                unitName = o.text("unit_name"),
                                headName = o.text("head_name"),
                                opening = o.text("opening").toDoubleOrNull() ?: 0.0,
                                bought = o.text("bought").toDoubleOrNull() ?: 0.0,
                                adjusted = o.text("adjusted").toDoubleOrNull() ?: 0.0,
                                issued = o.text("issued").toDoubleOrNull() ?: 0.0,
                                closing = o.text("closing").toDoubleOrNull() ?: 0.0,
                                value = o.text("value").toDoubleOrNull() ?: 0.0,
                            )
                        },
                        heads = p.get("heads").rows().mapNotNull { h ->
                            HotelDdlOption(value = h.long("id") ?: return@mapNotNull null, label = h.text("name"))
                        },
                        totalValue = p.text("total_value").toDoubleOrNull() ?: 0.0,
                        note = p.text("note"),
                    )
                )
            }
        }
    }

    /** One item's ledger over the same range (web AmenityIssue.tsx:402-411). */
    suspend fun fetchStockLedger(itemId: Long, from: String, to: String): Resource<HotelStockLedger> = guard {
        val params = mapOf("from" to from, "to" to to)
        when (val read = read(api.get("hotel-setup/item-stock/ledger/$itemId", params), STOCK_DENIED)) {
            is Read.Failed -> read.error
            is Read.Ok -> {
                val p = read.payload?.takeIf { it.isJsonObject }?.asJsonObject
                    ?: return@guard Resource.Error("The ledger could not be read.")
                val item = p.obj("item")
                Resource.Success(
                    HotelStockLedger(
                        itemName = item?.text("name").orEmpty(),
                        headName = item?.text("head_name").orEmpty(),
                        unitName = item?.text("unit_name").orEmpty(),
                        from = p.text("from"),
                        to = p.text("to"),
                        opening = p.text("opening").toDoubleOrNull() ?: 0.0,
                        closing = p.text("closing").toDoubleOrNull() ?: 0.0,
                        rows = p.get("rows").rows().map { o ->
                            HotelStockLedgerRow(
                                date = o.text("date").take(10),
                                ref = o.text("ref"),
                                kind = o.text("kind"),
                                note = o.text("note"),
                                qtyIn = o.text("in").toDoubleOrNull() ?: 0.0,
                                qtyOut = o.text("out").toDoubleOrNull() ?: 0.0,
                                balance = o.text("balance").toDoubleOrNull() ?: 0.0,
                            )
                        },
                    )
                )
            }
        }
    }

    private fun JsonObject.toAmenityKit(): HotelAmenityKit = HotelAmenityKit(
        id = long("id") ?: 0L,
        roomTypeId = long("room_type_id") ?: 0L,
        roomTypeName = text("room_type_name"),
        name = text("name"),
        notes = text("notes"),
        status = flag("status") || text("status") == "1",
        items = get("items").rows().mapNotNull { o ->
            val id = o.long("id") ?: return@mapNotNull null
            HotelAmenityKitItem(
                id = id,
                productId = o.long("item_id") ?: 0L,
                productName = o.text("item_name"),
                unitName = o.text("unit_name"),
                quantity = o.text("quantity").toDoubleOrNull() ?: 0.0,
                basis = o.text("basis"),
                notes = o.text("notes"),
            )
        },
    )

    /** The floors of ONE building — a floor from another block must never be offered. */
    suspend fun fetchFloorDdl(buildingId: Long): Resource<List<HotelDdlOption>> =
        fetchDdl("hotel-setup/floors/ddl", mapOf("building_id" to buildingId.toString()))

    /** Room types, with the defaults picking one fills the form in with. */
    suspend fun fetchRoomTypeDdl(branchId: Long? = null): Resource<List<HotelDdlOption>> =
        fetchDdl("hotel-setup/room-types/ddl", buildMap { branchId?.let { put("branch_id", it.toString()) } })

    /**
     * The whole tick list, with each row's applies_to, so the form can switch
     * between a bedroom's list and a hall's the moment the Kind changes — no
     * second round trip, no blank list while it answers.
     */
    suspend fun fetchFacilityDdl(): Resource<List<HotelDdlOption>> =
        fetchDdl("hotel-setup/facilities/ddl", emptyMap())

    private suspend fun fetchDdl(path: String, params: Map<String, String>): Resource<List<HotelDdlOption>> = guard {
        when (val read = read(api.get(path, params), SETUP_DENIED)) {
            is Read.Failed -> read.error
            is Read.Ok -> Resource.Success(
                read.payload.rows().mapNotNull { o ->
                    HotelDdlOption(
                        value = o.long("value") ?: o.long("id") ?: return@mapNotNull null,
                        label = o.text("label").ifBlank { o.text("name") },
                        label2 = o.text("label_2"),
                        appliesTo = o.text("applies_to"),
                        capacity = o.int("capacity"),
                        defaultSeatCount = o.int("default_seat_count"),
                        defaultSaleMode = o.text("default_sale_mode").ifBlank { null },
                        defaultWholeRent = o.text("default_whole_rent").ifBlank { null },
                        defaultSeatRent = o.text("default_seat_rent").ifBlank { null },
                    )
                }
            )
        }
    }

    /** Copies the standard twenty-two into this company. Adds what is missing, touches nothing that is there. */
    suspend fun seedStandardFacilities(): Resource<String> = guard {
        postForMessage("hotel-setup/facilities/standard", JsonObject(), "Facilities added.")
    }

    // ---- Rooms ------------------------------------------------------------

    suspend fun fetchResources(
        search: String,
        buildingId: Long?,
        page: Int,
        perPage: Int = 20,
    ): Resource<HotelResourcePage> = guard {
        val params = buildMap {
            put("page", page.toString())
            put("per_page", perPage.toString())
            search.trim().takeIf { it.isNotEmpty() }?.let { put("q", it) }
            buildingId?.let { put("building_id", it.toString()) }
        }
        when (val read = read(api.get("hotel-setup/resources", params), SETUP_DENIED)) {
            is Read.Failed -> read.error
            is Read.Ok -> {
                val paginator = read.payload?.takeIf { it.isJsonObject }?.asJsonObject
                val rows = paginator?.get("data").rows().mapNotNull { it.toResourceRow() }
                Resource.Success(
                    HotelResourcePage(
                        rows = rows,
                        currentPage = paginator?.int("current_page") ?: page,
                        lastPage = paginator?.int("last_page") ?: 1,
                        total = paginator?.int("total") ?: rows.size,
                    )
                )
            }
        }
    }

    suspend fun fetchResource(id: Long): Resource<HotelResourceDetail> = guard {
        when (val read = read(api.get("hotel-setup/resources/edit/$id", emptyMap()), SETUP_DENIED)) {
            is Read.Failed -> read.error
            is Read.Ok -> {
                val o = read.payload?.takeIf { it.isJsonObject }?.asJsonObject
                    ?: return@guard Resource.Error("The room could not be read.")
                Resource.Success(
                    HotelResourceDetail(
                        id = o.long("id") ?: id,
                        resourceTypeId = o.long("resource_type_id"),
                        buildingId = o.long("building_id"),
                        floorId = o.long("floor_id"),
                        roomTypeId = o.long("room_type_id"),
                        code = o.text("code"),
                        name = o.text("name"),
                        displayName = o.text("display_name").ifBlank { o.text("code") },
                        saleMode = o.text("sale_mode").ifBlank { "whole" },
                        capacity = o.int("capacity") ?: 1,
                        rent = o.text("rent"),
                        status = o.int("status") ?: 1,
                        sortOrder = o.int("sort_order") ?: 0,
                        description = o.text("description"),
                        facilityIds = o.get("facility_ids").rows().mapNotNull { it.long("id") }
                            .ifEmpty {
                                o.get("facility_ids")?.takeIf { it.isJsonArray }?.asJsonArray
                                    ?.mapNotNull { it.takeIf { e -> e.isJsonPrimitive }?.asString?.toDoubleOrNull()?.toLong() }
                                    ?: o.get("facilities").rows().mapNotNull { it.long("id") }
                            },
                        seats = o.get("seats").rows().mapNotNull { it.toSeat() },
                    )
                )
            }
        }
    }

    /** Store or update one room; its beds are written with it, in one transaction. */
    suspend fun saveResource(id: Long?, draft: HotelRoomDraft): Resource<String> = guard {
        val path = if (id == null) "hotel-setup/resources/store" else "hotel-setup/resources/update/$id"
        postForMessage(path, draft.toJson(), "Saved successfully")
    }

    /**
     * A run of rooms — a whole floor at once. Same form, with the number swapped
     * for where the run starts and how long it is. A clash refuses the WHOLE run
     * and creates nothing, and the sentence names the numbers.
     */
    suspend fun bulkStoreResources(draft: HotelRoomDraft, startCode: String, count: Int): Resource<String> = guard {
        val body = draft.toJson().apply {
            remove("code")
            remove("name")
            addProperty("start_code", startCode.trim())
            addProperty("count", count)
        }
        postForMessage("hotel-setup/resources/bulk-store", body, "Rooms created.")
    }

    suspend fun deleteResource(id: Long): Resource<String> = guard {
        postForMessage("hotel-setup/resources/delete/$id", JsonObject(), "Deleted successfully")
    }

    suspend fun fetchSeats(roomId: Long): Resource<List<HotelSeatRow>> = guard {
        when (val read = read(api.get("hotel-setup/resources/$roomId/seats", emptyMap()), SETUP_DENIED)) {
            is Read.Failed -> read.error
            is Read.Ok -> Resource.Success(read.payload.rows().mapNotNull { it.toSeat() })
        }
    }

    /**
     * One bed, on its own. This is where a particular bed's rent is set — the
     * room form's seat rent is only what a NEW bed starts at, and never
     * overwrites what is set here.
     */
    suspend fun updateSeat(seatId: Long, name: String, rent: String, status: Int): Resource<String> = guard {
        val body = JsonObject().apply {
            addProperty("name", name.trim().ifBlank { null })
            rent.trim().toDoubleOrNull()?.let { addProperty("rent", it) } ?: addProperty("rent", null as String?)
            addProperty("status", status)
        }
        postForMessage("hotel-setup/resources/seats/update/$seatId", body, "Seat updated successfully")
    }

    // ---- The drawing ------------------------------------------------------

    /** The whole property in one answer. An empty property is a success with no buildings. */
    suspend fun fetchLayout(branchId: Long?): Resource<HotelLayout> = guard {
        val params = buildMap { branchId?.let { put("branch_id", it.toString()) } }
        when (val read = read(api.get("hotel-setup/layout", params), SETUP_DENIED)) {
            is Read.Failed -> read.error
            is Read.Ok -> {
                val o = read.payload?.takeIf { it.isJsonObject }?.asJsonObject
                val times = o?.obj("times")?.let {
                    HotelTimes(
                        checkIn = it.text("check_in"),
                        checkOut = it.text("check_out"),
                        holdHours = it.int("hold_hours") ?: 0,
                        holdMaxHours = it.int("hold_max_hours") ?: 0,
                    )
                }
                Resource.Success(
                    HotelLayout(
                        buildings = o?.get("buildings").rows().mapNotNull { it.toBuilding() },
                        times = times,
                    )
                )
            }
        }
    }

    // ---- Service charge ---------------------------------------------------

    suspend fun fetchTaxRates(): Resource<HotelTaxRates> = guard {
        when (val read = read(api.get("hotel-setup/tax-rates", emptyMap()), CHARGE_DENIED)) {
            is Read.Failed -> read.error
            is Read.Ok -> {
                val o = read.payload?.takeIf { it.isJsonObject }?.asJsonObject
                    ?: return@guard Resource.Error("The rates could not be read.")
                val current = o.obj("current")
                Resource.Success(
                    HotelTaxRates(
                        rows = o.get("rows").rows().mapNotNull { r ->
                            HotelTaxRateRow(
                                id = r.long("id") ?: return@mapNotNull null,
                                taxType = r.text("tax_type"),
                                rate = r.text("rate").toDoubleOrNull() ?: 0.0,
                                effectiveFrom = r.text("effective_from").take(10),
                                effectiveTo = r.text("effective_to").take(10),
                                notes = r.text("notes"),
                                isShipped = r.flag("is_shipped"),
                                inForce = r.flag("in_force"),
                            )
                        },
                        currentServiceCharge = current?.text("service_charge")?.toDoubleOrNull() ?: 0.0,
                        on = current?.text("on").orEmpty(),
                        note = o.text("note"),
                    )
                )
            }
        }
    }

    /** Writes a NEW row from the day given and closes the old one — never edits a figure in place. */
    suspend fun storeTaxRate(serviceChargeRate: String, effectiveFrom: String, notes: String): Resource<String> = guard {
        val body = JsonObject().apply {
            addProperty("service_charge_rate", serviceChargeRate.trim())
            addProperty("effective_from", effectiveFrom)
            notes.trim().takeIf { it.isNotEmpty() }?.let { addProperty("notes", it) }
        }
        postForMessage("hotel-setup/tax-rates/store", body, "Saved")
    }

    suspend fun deleteTaxRate(id: Long): Resource<String> = guard {
        postForMessage("hotel-setup/tax-rates/delete/$id", JsonObject(), "Removed")
    }

    // ---- Halls ------------------------------------------------------------

    /**
     * What is free in the halls on ONE date, sitting by sitting. Advisory, like
     * every availability read: two clerks may both be told the evening is free.
     */
    suspend fun fetchHalls(branchId: Long?, date: String, dateTo: String? = null): Resource<HallAvailability> = guard {
        // With [dateTo]: a run of days, as the booking form reads the sittings
        // inside a stay (web BookingFormScreen.tsx:761-766, date_from/date_to).
        val params = buildMap {
            if (dateTo == null) {
                put("date", date)
            } else {
                put("date_from", date)
                put("date_to", dateTo)
            }
            branchId?.let { put("branch_id", it.toString()) }
        }
        when (val read = read(api.get("hotel-setup/bookings/halls", params), BOOKING_DENIED)) {
            is Read.Failed -> read.error
            is Read.Ok -> {
                val o = read.payload?.takeIf { it.isJsonObject }?.asJsonObject
                    ?: return@guard Resource.Error("The halls could not be read.")
                Resource.Success(
                    HallAvailability(
                        date = o.text("date").take(10),
                        slots = o.get("slots").rows().mapNotNull { s ->
                            HallSlot(
                                id = s.long("id") ?: return@mapNotNull null,
                                code = s.text("code"),
                                name = s.text("name"),
                                label = s.text("label").ifBlank { s.text("name") },
                            )
                        },
                        halls = o.get("halls").rows().mapNotNull { h ->
                            HallRow(
                                id = h.long("id") ?: return@mapNotNull null,
                                code = h.text("code"),
                                name = h.text("name"),
                                capacity = h.int("capacity") ?: 0,
                                rent = h.text("rent").toDoubleOrNull(),
                                building = h.text("building"),
                                date = h.text("date").take(10),
                                sittings = h.get("sittings").rows().mapNotNull { c ->
                                    HallSitting(
                                        slotId = c.long("slot_id") ?: return@mapNotNull null,
                                        slot = c.text("slot"),
                                        label = c.text("label"),
                                        state = c.text("state"),
                                        blockedReason = c.text("blocked_reason"),
                                        takenBy = c.text("taken_by"),
                                    )
                                },
                            )
                        },
                        freeCount = o.int("free_count") ?: 0,
                    )
                )
            }
        }
    }

    /**
     * Takes the sittings (`bookings/store`). Its own call rather than
     * [HotelRepository.storeBooking]: `sittings` travels as an array of
     * objects, and there are NO check-in/check-out dates — a hall-only booking
     * has no stay of nights, and the server reads its dates off the sittings.
     */
    suspend fun storeHallBooking(
        branchId: Long?,
        sittings: List<HallSittingPick>,
        bookerName: String,
        bookerMobile: String,
        notes: String,
    ): Resource<String> = guard {
        val body = JsonObject().apply {
            branchId?.let { addProperty("branch_id", it) }
            add(
                "sittings",
                JsonArray().apply {
                    sittings.forEach { s ->
                        add(
                            JsonObject().apply {
                                addProperty("resource_id", s.resourceId)
                                addProperty("date", s.date)
                                addProperty("slot_id", s.slotId)
                            }
                        )
                    }
                },
            )
            addProperty("booker_name", bookerName.trim())
            bookerMobile.trim().takeIf { it.isNotEmpty() }?.let { addProperty("booker_mobile", it) }
            notes.trim().takeIf { it.isNotEmpty() }?.let { addProperty("notes", it) }
        }
        postForMessage("hotel-setup/bookings/store", body, "Booking saved.")
    }

    // ---- The envelope -----------------------------------------------------

    private sealed interface Read {
        data class Ok(val payload: JsonElement?, val message: String) : Read
        data class Failed(val error: Resource.Error) : Read
    }

    /**
     * foundData / notFound, unpicked. The payload sits at data.data (data when
     * single-wrapped); a refusal is HTTP 200 with success:false and a sentence
     * in `message`, which is what is shown.
     */
    private fun read(response: Response<JsonElement>, denied: String): Read {
        if (response.code() == 401) {
            return Read.Failed(Resource.Error(SESSION_EXPIRED, isUnauthorized = true))
        }
        if (response.code() == 403) return Read.Failed(Resource.Error(denied))
        val body = (
            response.body() ?: response.errorBody()?.let {
                runCatching { JsonParser.parseString(it.string()) }.getOrNull()
            }
            )?.takeIf { it.isJsonObject }?.asJsonObject
            ?: return Read.Failed(Resource.Error("Server error (${response.code()}). Please try again later."))
        val success = body.get("success")?.takeUnless { it.isJsonNull }?.asBoolean
        val message = body.text("message")
        if (success == false) {
            return Read.Failed(Resource.Error(message.ifBlank { "The request was refused." }))
        }
        if (!response.isSuccessful && response.code() != 201) {
            return Read.Failed(
                Resource.Error(message.ifBlank { "Server error (${response.code()}). Please try again later." })
            )
        }
        val data = body.get("data")
        val payload = data?.takeIf { it.isJsonObject }?.asJsonObject
            ?.let { d -> if (d.has("data")) d.get("data") else d }
            ?: data
        return Read.Ok(payload, message)
    }

    private suspend fun postForMessage(path: String, body: JsonObject, fallback: String): Resource<String> =
        when (val read = read(api.postObjectRaw(path, body), "You do not have permission for that.")) {
            is Read.Failed -> read.error
            is Read.Ok -> Resource.Success(read.message.ifBlank { fallback })
        }

    private suspend fun <T> guard(block: suspend () -> Resource<T>): Resource<T> = withContext(ioDispatcher) {
        try {
            block()
        } catch (e: IOException) {
            Resource.Error("No internet connection. Please check your network and try again.")
        } catch (e: Exception) {
            Resource.Error("Something went wrong. Please try again.")
        }
    }

    // ---- Parsing ----------------------------------------------------------

    private fun HotelRoomDraft.toJson(): JsonObject = JsonObject().apply {
        addProperty("resource_type_id", resourceTypeId)
        addProperty("building_id", buildingId)
        floorId?.let { addProperty("floor_id", it) }
        roomTypeId?.let { addProperty("room_type_id", it) }
        addProperty("code", code.trim())
        name.trim().takeIf { it.isNotEmpty() }?.let { addProperty("name", it) }
        addProperty("sale_mode", saleMode)
        addProperty("capacity", capacity)
        rent.trim().toDoubleOrNull()?.let { addProperty("rent", it) }
        seatCount?.let { addProperty("seat_count", it) }
        seatRent?.trim()?.toDoubleOrNull()?.let { addProperty("seat_rent", it) }
        description.trim().takeIf { it.isNotEmpty() }?.let { addProperty("description", it) }
        // Always sent: absent means "not talking about facilities" and keeps
        // whatever is stored; empty means "none of them" and clears the list.
        add("facility_ids", JsonArray().apply { facilityIds.forEach { add(it) } })
        addProperty("sort_order", sortOrder)
        addProperty("status", status)
    }

    private fun JsonObject.toResourceRow(): HotelResourceRow? {
        val id = long("id") ?: return null
        return HotelResourceRow(
            id = id,
            code = text("code"),
            name = text("name"),
            displayName = text("display_name").ifBlank { text("code") },
            kind = obj("type")?.text("code").orEmpty(),
            typeName = obj("type")?.text("name").orEmpty(),
            buildingName = obj("building")?.text("name").orEmpty(),
            floorName = obj("floor")?.text("name").orEmpty(),
            roomTypeName = obj("room_type")?.text("name").orEmpty(),
            saleMode = text("sale_mode"),
            capacity = int("capacity") ?: 0,
            rent = text("rent").toDoubleOrNull(),
            seatsCount = int("seats_count") ?: 0,
            activeSeatsCount = int("active_seats_count") ?: 0,
            status = int("status") ?: 1,
            facilities = get("facilities").rows().map { it.text("name") }.filter { it.isNotBlank() },
            description = text("description"),
        )
    }

    private fun JsonObject.toSeat(): HotelSeatRow? {
        val id = long("id") ?: return null
        return HotelSeatRow(
            id = id,
            code = text("code"),
            name = text("name"),
            rent = text("rent").toDoubleOrNull(),
            status = int("status") ?: 1,
        )
    }

    private fun JsonObject.toBuilding(): LayoutBuilding? {
        val id = long("id") ?: return null
        return LayoutBuilding(
            id = id,
            name = text("name"),
            code = text("code"),
            status = int("status") ?: 1,
            floors = get("floors").rows().mapNotNull { f ->
                HotelLayoutFloor(
                    id = f.long("id") ?: return@mapNotNull null,
                    name = f.text("name"),
                    floorNo = f.int("floor_no"),
                    status = f.int("status") ?: 1,
                    rooms = f.get("rooms").rows().mapNotNull { it.toLayoutRoom() },
                )
            },
            unfloored = get("unfloored").rows().mapNotNull { it.toLayoutRoom() },
            roomsCount = int("rooms_count") ?: 0,
            bedsCount = int("beds_count") ?: 0,
            hallsCount = int("halls_count") ?: 0,
            seatsCount = int("seats_count") ?: 0,
            rentMin = text("rent_min").toDoubleOrNull(),
            rentMax = text("rent_max").toDoubleOrNull(),
            seatRentMin = text("seat_rent_min").toDoubleOrNull(),
            seatRentMax = text("seat_rent_max").toDoubleOrNull(),
        )
    }

    private fun JsonObject.toLayoutRoom(): LayoutRoom? {
        val id = long("id") ?: return null
        return LayoutRoom(
            id = id,
            code = text("code"),
            name = text("name"),
            displayName = text("display_name").ifBlank { text("code") },
            kind = text("kind"),
            roomTypeId = long("room_type_id"),
            roomType = text("room_type"),
            roomTypeCode = text("room_type_code"),
            saleMode = text("sale_mode"),
            capacity = int("capacity") ?: 0,
            rent = text("rent").toDoubleOrNull(),
            status = int("status") ?: 1,
            description = text("description"),
            facilities = get("facilities")?.takeIf { it.isJsonArray }?.asJsonArray
                ?.mapNotNull { it.takeIf { e -> e.isJsonPrimitive }?.asString }.orEmpty(),
            sittings = get("sittings")?.takeIf { it.isJsonArray }?.asJsonArray
                ?.mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject?.text("name") },
            beds = int("beds") ?: 0,
            activeBeds = int("active_beds") ?: 0,
            seatRentMin = text("seat_rent_min").toDoubleOrNull(),
            seatRentMax = text("seat_rent_max").toDoubleOrNull(),
        )
    }

    /** The objects of a JSON array — or nothing, for anything that is not one. */
    private fun JsonElement?.rows(): List<JsonObject> =
        this?.takeIf { it.isJsonArray }?.asJsonArray
            ?.mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject }.orEmpty()

    private fun JsonObject.obj(key: String): JsonObject? =
        get(key)?.takeIf { it.isJsonObject }?.asJsonObject

    private fun JsonObject.text(key: String): String =
        get(key)?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonPrimitive }?.asString.orEmpty()

    private fun JsonObject.long(key: String): Long? =
        get(key)?.takeUnless { it.isJsonNull }?.takeIf { it.isJsonPrimitive }?.asString?.toDoubleOrNull()?.toLong()

    private fun JsonObject.int(key: String): Int? = long(key)?.toInt()

    /** A JSON boolean that may arrive as true/false, 1/0 or "1"/"0". */
    private fun JsonObject.flag(key: String): Boolean =
        text(key).let { it == "1" || it.equals("true", ignoreCase = true) }

    companion object {
        private const val SESSION_EXPIRED = "Your session has expired. Please log in again."
        private const val SETUP_DENIED = "You do not have permission to set up rooms."
        private const val CHARGE_DENIED = "You do not have permission to set the service charge."
        private const val BOOKING_DENIED = "You do not have permission to see bookings."
        private const val STOCK_DENIED = "You do not have permission to see the store."

        @Volatile
        private var instance: HotelSetupRepository? = null

        fun get(context: Context): HotelSetupRepository =
            instance ?: synchronized(this) {
                instance ?: HotelSetupRepository(
                    ServiceLocator.provideReportApiService(context.applicationContext),
                ).also { instance = it }
            }
    }
}
