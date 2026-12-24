package com.example.cashbookbd.ui.transaction

import com.example.cashbookbd.data.repository.CashVoucherLine
import com.example.cashbookbd.data.repository.TxnSelection
import com.example.cashbookbd.transaction.TxnField
import com.example.cashbookbd.ui.reports.model.SelectorOption

data class TransactionFormUiState(
    val title: String = "Transaction",
    val isSupported: Boolean = true,
    val fields: List<TxnField> = emptyList(),
    val remarksLabel: String = "Remarks",
    val amountLabel: String = "Amount (Tk.)",

    /** Chosen account per field key. */
    val selections: Map<String, TxnSelection> = emptyMap(),
    val amount: String = "",
    val remarks: String = "",
    /** Tiles Bank Received (web 62951346): previous balance, discount, instrument no. */
    val isTiles: Boolean = false,
    val previousBalance: Double = 0.0,
    val discount: String = "",
    val instrumentNo: String = "",
    val showManualVoucherNo: Boolean = false,
    val manualVoucherNo: String = "",
    /** Employee Loan: optional monthly installment; blank = the whole balance. */
    val showInstallment: Boolean = false,
    val installment: String = "",

    /** Bank-account dropdown options (only when a BANK field is present). */
    val bankAccounts: List<SelectorOption> = emptyList(),
    val isBankLoading: Boolean = false,
    val bankError: String? = null,

    /**
     * Product tracking (bank forms): the party-scoped product options and the
     * picked one. Empty options hide the dropdown — the form never breaks when
     * the branch doesn't track products.
     */
    val trackedProducts: List<SelectorOption> = emptyList(),
    val trackedProduct: SelectorOption? = null,

    /**
     * Bank forms on a Trading branch: the voucher-level "Select Order
     * (Optional)" box (web useOrderFieldEnabled) and the order picked.
     */
    val showOrder: Boolean = false,
    val order: com.example.cashbookbd.ui.invoice.model.OrderOption? = null,

    /**
     * Bank forms only: the web's multi-row batch — "Add New" collects rows
     * here and Save posts them as one voucher. Other forms leave it empty.
     */
    val isBankBatch: Boolean = false,
    val batchTotalLabel: String = "Total",
    val lines: List<CashVoucherLine> = emptyList(),

    /**
     * Opened from a report's Edit: the voucher being rewritten. Save becomes
     * Update; [editLoading] covers the lookup.
     */
    val editingVrNo: String? = null,
    val editLoading: Boolean = false,

    val isSubmitting: Boolean = false,
    /** Transient result banner; [isError] chooses success vs error styling. */
    val message: String? = null,
    val isError: Boolean = false,
    /**
     * The voucher the last save wrote (read from the save's answer), for the
     * "View voucher" popup; null until a save, and cleared when the next save
     * or an edit starts.
     */
    val savedVoucherNo: String? = null,

    val sessionExpired: Boolean = false,
) {
    val canSubmit: Boolean
        get() = when {
            !isSupported || isSubmitting || editLoading -> false
            // Bank: the bank account plus at least one added row — like the
            // web, which saves only what was added to the table.
            // A row still in the entry fields (typed, or taken out by Edit)
            // must be added first, or Save would silently drop it.
            isBankBatch -> selections["bank"] != null && lines.isNotEmpty() && !canAddLine
            else -> fields.all { selections[it.key] != null } &&
                (amount.toDoubleOrNull() ?: 0.0) > 0.0 && !installmentTooBig
        }

    /** The installment may not exceed the loan (the API refuses it too). */
    val installmentTooBig: Boolean
        get() = showInstallment && (installment.toDoubleOrNull() ?: 0.0) > (amount.toDoubleOrNull() ?: 0.0)

    /** Add New's own rule: an account and a positive amount for the row. */
    val canAddLine: Boolean
        get() = selections["account"] != null && (amount.toDoubleOrNull() ?: 0.0) > 0.0

    val linesTotal: Double get() = lines.sumOf { it.amount }

    /** While an order is chosen, the account is the order's party (web isAccountLockedByOrder). */
    val accountLockedByOrder: Boolean
        get() = showOrder && order != null && selections["account"] != null
}
