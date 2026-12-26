package com.example.cashbookbd.ui.invoice

import com.example.cashbookbd.core.AmountFormat
import com.example.cashbookbd.data.repository.StockShortageWarning
import com.example.cashbookbd.data.repository.TradingExtras
import com.example.cashbookbd.data.repository.TxnSelection
import com.example.cashbookbd.ui.invoice.model.InstallmentInput
import com.example.cashbookbd.ui.invoice.model.InvoiceLine
import com.example.cashbookbd.ui.invoice.model.InvoiceProduct
import com.example.cashbookbd.ui.invoice.model.OrderOption
import com.example.cashbookbd.ui.reports.model.SelectorOption
import com.example.cashbookbd.ui.reports.model.SimpleDate

/** The fixed weight-variance directions (web `SelectWeightVariance`). */
val VARIANCE_TYPES: List<SelectorOption> = listOf(
    SelectorOption(id = "", label = "Not Applicable"),
    SelectorOption(id = "+", label = "(+) Increase"),
    SelectorOption(id = "-", label = "(-) Decrease"),
)

data class InvoiceFormUiState(
    val title: String = "Invoice",
    val isSupported: Boolean = true,
    val partyLabel: String = "Select Party",
    val amountLabel: String = "Amount",
    val autoFillPrice: Boolean = false,
    val showInvoiceNo: Boolean = false,
    val showInvoiceDate: Boolean = false,
    val isReturn: Boolean = false,
    /** Electronics-inventory branch (id 2): adds a per-line serial field. */
    val isElectronics: Boolean = false,
    /** Trading-inventory branch (id 4): adds vehicle/order pickers and per-line warehouse/bag/variance. */
    val isTrading: Boolean = false,
    /** Installment plan — Electronics sales only, never a purchase. */
    val showInstallment: Boolean = false,
    /** Sales-order picker — Trading sales only; a Trading purchase links a purchase order alone. */
    val showSalesOrderPicker: Boolean = false,
    /** Every variant takes a vehicle number except Electronics sales (web). */
    val showVehicleNumber: Boolean = false,
    /** Electronics sales only: service charge / TDS / transportation inputs. */
    val showExtraCharges: Boolean = false,
    /** Cash (17) party locks the auto-computed amount (Electronics sales stays editable). */
    val amountLocked: Boolean = false,

    val party: TxnSelection? = null,

    // Invoice-level extras (vehicle on every non-Electronics-sales variant;
    // the per-line warehouse options are loaded for every variant).
    val vehicleNumber: String = "",
    val warehouses: List<SelectorOption> = emptyList(),
    val purchaseOrder: OrderOption? = null,
    val salesOrder: OrderOption? = null,
    /** Set while the invoice is held to [salesOrder]: its products, rates and what is left. */
    val order: SalesOrderLock? = null,

    // Current (not-yet-added) product line entry.
    val selectedProduct: InvoiceProduct? = null,
    val qty: String = "",
    val price: String = "",
    val serialNo: String = "",
    // Trading per-line entry fields.
    val selectedWarehouse: SelectorOption? = null,
    val bag: String = "",
    val variance: String = "",
    val varianceType: SelectorOption = VARIANCE_TYPES.first(),

    val lines: List<InvoiceLine> = emptyList(),

    val amount: String = "",
    val discount: String = "",
    val notes: String = "",
    val invoiceNo: String = "",
    val invoiceDate: SimpleDate = SimpleDate.today(),
    /** Purchases post invoice_date only after the user actually picks one. */
    val invoiceDateTouched: Boolean = false,

    // Electronics sales extra charges (web serviceCharge/tdsAmount/transportationAmt).
    val serviceCharge: String = "",
    val tdsAmount: String = "",
    val transportationAmt: String = "",

    /**
     * Product tracking (Trading invoices): one product for the whole invoice.
     * Hidden for the cash customer, whose sale leaves nothing owing to track,
     * and when the branch tracks nothing (empty options).
     */
    val trackedProducts: List<SelectorOption> = emptyList(),
    val trackedProduct: SelectorOption? = null,

    // Installment plan (Electronics sales, non-Cash customer).
    val isInstallment: Boolean = false,
    val installmentAmount: String = "",
    val installmentsNo: String = "",
    val installmentStartDate: SimpleDate? = null,
    val isEarlyPayment: Boolean = false,
    val earlyDiscount: String = "",
    val earlyPaymentDate: SimpleDate? = null,

    /** Opened from a report's Edit: the invoice being rewritten (Save → Update). */
    val editingVrNo: String? = null,
    val editLoading: Boolean = false,

    val isSubmitting: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
    /**
     * The voucher the last save stored (or the update rewrote): non-null shows
     * "View voucher", until the next entry starts.
     */
    val savedVoucher: com.example.cashbookbd.ui.components.VoucherRef? = null,
    /**
     * Non-null shows the stock-shortage question: which products are short and
     * by how much, with Continue re-posting the held invoice (allow_negative)
     * unless the branch blocks such a sale outright.
     */
    val stockShortage: StockShortageWarning? = null,
    val sessionExpired: Boolean = false,

    /**
     * Branch Edit -> "Show Balance Summary in Sales & Purchase Invoice" (web
     * SalesBalanceSummary): the party's balance before this bill, with the sum.
     * Sales and Purchase only; returns have none.
     */
    val showBalanceSummary: Boolean = false,
    val previousBalance: Double = 0.0,

    /** Who wrote and approved the invoice loaded for edit (web VoucherAudit footer). */
    val audit: com.example.cashbookbd.data.repository.VoucherAuditInfo? = null,

    /**
     * Set when this visit belongs on another screen (Forms Setup's Partner: the
     * Company Scheme sale form). The screen navigates there in this one's place.
     */
    val redirectRoute: String? = null,
) {
    /** Current Invoice in the balance summary: the bill with Electronics sales' charges. */
    val billAmount: Double get() = total + extraChargesTotal

    /**
     * Web SalesBalanceSummary:
     * Sales:    Previous Balance + Current Invoice − Discount − Received Amount
     * Purchase: Previous Balance − Current Invoice + Discount + Payment Amount
     */
    fun balanceTotal(sales: Boolean): Double {
        val discountAmt = discount.toDoubleOrNull() ?: 0.0
        val paid = amount.toDoubleOrNull() ?: 0.0
        return if (sales) previousBalance + billAmount - discountAmt - paid
        else previousBalance - billAmount + discountAmt + paid
    }

    /** The server rounds sales and purchase totals, not returns. */
    val total: Double
        get() = lines.sumOf { it.amount }.let { if (isReturn) it else AmountFormat.branchMoney(it) }

    /** What [productId] already has on the invoice. */
    fun qtyOnInvoice(productId: String): Double = lines.filter { it.product.id == productId }.sumOf { it.qty }

    val canAddLine: Boolean
        get() = selectedProduct != null &&
            (qty.toDoubleOrNull() ?: 0.0) > 0.0 &&
            (price.toDoubleOrNull() ?: 0.0) > 0.0

    /** When installment is on, amount and count are required (web's rule). */
    private val installmentReady: Boolean
        get() = !isInstallment ||
            ((installmentAmount.toDoubleOrNull() ?: 0.0) > 0.0 &&
                (installmentsNo.toIntOrNull() ?: 0) > 0)

    /** Charges folded into the Electronics sales payable (0 elsewhere). */
    val extraChargesTotal: Double
        get() = if (!showExtraCharges) 0.0 else {
            (serviceCharge.toDoubleOrNull() ?: 0.0) +
                (tdsAmount.toDoubleOrNull() ?: 0.0) +
                (transportationAmt.toDoubleOrNull() ?: 0.0)
        }

    val canSubmit: Boolean
        get() = isSupported &&
            !isSubmitting &&
            !editLoading &&
            party != null &&
            lines.isNotEmpty() &&
            installmentReady

    /** The weight-variance input is only usable once a direction is chosen. */
    val varianceEnabled: Boolean get() = varianceType.id.isNotEmpty()

    /** The Trading invoice-level extras as the API payload expects them. */
    fun toTradingExtras(): TradingExtras = TradingExtras(
        vehicleNumber = vehicleNumber.trim(),
        salesOrderNumber = salesOrder?.id.orEmpty(),
        salesOrderText = salesOrder?.orderNumber.orEmpty(),
        purchaseOrderNumber = purchaseOrder?.id.orEmpty(),
        purchaseOrderText = purchaseOrder?.orderNumber.orEmpty(),
    )

    /** The current installment fields as the API payload's `installmentData`. */
    fun toInstallmentInput(): InstallmentInput = InstallmentInput(
        amount = installmentAmount.toDoubleOrNull() ?: 0.0,
        numberOfInstallments = installmentsNo.toIntOrNull() ?: 0,
        // Optional — the server defaults the start to next month when blank.
        startDate = installmentStartDate?.toApi().orEmpty(),
        isEarlyPayment = isEarlyPayment,
        earlyDiscount = earlyDiscount.toDoubleOrNull() ?: 0.0,
        earlyPaymentDate = earlyPaymentDate?.toApi().orEmpty(),
    )
}
