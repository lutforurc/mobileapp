package com.example.cashbookbd.inventory

import com.example.cashbookbd.session.Permission
import com.example.cashbookbd.session.Permissions

/** One entry of the Branch Transfer menu. */
data class BranchTransferItem(
    val key: String,
    val title: String,
    val anyOf: List<String>,
)

/**
 * The web's "Branch Transfer" sidebar group: the three movement forms, the
 * challan register, and the three transfer reports — everything about stock
 * crossing a branch line, in one place instead of scattered between Invoice
 * and Reports (where the web itself kept them until 2026-08-02).
 */
object BranchTransferMenu {

    // The movement forms keep the keys InventoryMovementScreen dispatches on.
    const val BRANCH_ISSUE_KEY = "branchIssue"
    const val BRANCH_RECEIVE_KEY = "branchReceive"
    const val MATERIAL_ISSUE_KEY = "materialIssue"
    const val MATERIAL_ISSUE_LIST_KEY = "materialIssueList"
    const val TRANSFER_LIST_KEY = "transferList"
    const val RECEIVE_LIST_KEY = "receiveList"
    const val PRODUCT_OUT_KEY = "productOut"
    const val PRODUCT_OUT_REASONS_KEY = "productOutReasons"
    const val PRODUCT_OUT_REGISTER_KEY = "productOutRegister"
    const val PRODUCT_IN_KEY = "productIn"
    const val PRODUCT_IN_REASONS_KEY = "productInReasons"
    const val PRODUCT_IN_REGISTER_KEY = "productInRegister"

    val all: List<BranchTransferItem> = listOf(
        // The web's four tab groups (BT_*_TABS), tabs in its order.
        BranchTransferItem(
            BRANCH_ISSUE_KEY, "Branch Issue",
            listOf("branch.transfer.create", "inventory.transfer.create", "product.transfer.create"),
        ),
        BranchTransferItem(
            BRANCH_RECEIVE_KEY, "Branch Receive",
            listOf("branch.received.create", "inventory.received.create", "product.received.create"),
        ),
        // The register split in two on the web: "which challans went" and
        // "which came in" are each a page of their own.
        BranchTransferItem(TRANSFER_LIST_KEY, "Transfer List", listOf("branch.issue.create")),
        BranchTransferItem(
            RECEIVE_LIST_KEY, "Receive List",
            listOf("branch.received.create", "inventory.received.create", "product.received.create"),
        ),
        // The three reports ride the generic report engine by their config keys.
        // "Issue Report" / "Receive Report", as the web renamed them (08-18):
        // these are the product-wise stock reports, kept apart from the voucher
        // list above, which answers "which challans" rather than "how much of
        // each product".
        BranchTransferItem(
            "branchTransferReport", "Issue Report",
            listOf("branch.transfer.create"),
        ),
        BranchTransferItem(
            "branchReceiveReport", "Receive Report",
            listOf("branch.received.report.view"),
        ),
        BranchTransferItem(
            "branchStockReport", "Branch Stock",
            listOf("branch.stock.view"),
        ),
        BranchTransferItem(
            MATERIAL_ISSUE_KEY, "Material Issue",
            listOf("material.issue.create", "inventory.issue.create", "purchase.create"),
        ),
        // The web's tabs beside Material Issue (fee766da / dec6cb64): the
        // issued challans (an AppList) and the two reports (generic engine).
        BranchTransferItem(MATERIAL_ISSUE_LIST_KEY, "Issue List", listOf("asset.issue.view")),
        BranchTransferItem("materialIssueProductWise", "Product-wise Report", listOf("material.issue.create")),
        BranchTransferItem("materialIssueSummary", "Summary Report", listOf("material.issue.create")),
        // Product Out / Product In (web 2026-09-24 … 10-21), in the web's order
        // and under its labels, each on its own permission.
        BranchTransferItem(PRODUCT_OUT_KEY, "Product Out", listOf("product.out.create")),
        BranchTransferItem(PRODUCT_OUT_REGISTER_KEY, "Write-off Register", listOf("product.out.report.view")),
        BranchTransferItem(PRODUCT_OUT_REASONS_KEY, "Out Reasons", listOf("product.out.reason.manage")),
        BranchTransferItem(PRODUCT_IN_KEY, "Product In", listOf("product.in.create")),
        BranchTransferItem(PRODUCT_IN_REGISTER_KEY, "Stock In Register", listOf("product.in.report.view")),
        BranchTransferItem(PRODUCT_IN_REASONS_KEY, "In Reasons", listOf("product.in.reason.manage")),
    )

    private val byKey: Map<String, BranchTransferItem> = all.associateBy { it.key }

    fun byKey(key: String?): BranchTransferItem? = key?.let { byKey[it] }

    /**
     * The web gates the group on the transfer/receive permissions alone —
     * someone with only product.stock.view keeps Branch Stock reachable
     * through nothing (as on the web, where the section hides).
     */
    private val PARENT_PERMISSIONS = listOf(
        "branch.transfer.create", "inventory.transfer.create", "product.transfer.create",
        "branch.issue.create",
        "branch.received.create", "inventory.received.create", "product.received.create",
        // Product Out / Product In hang off this group: any one of their
        // screens is enough to open the group they live in.
        "product.out.create", "product.out.report.view", "product.out.approve", "product.out.reason.manage",
        "product.in.create", "product.in.report.view", "product.in.approve", "product.in.reason.manage",
    )

    // The web rule: a menu opens exactly when one of its entries does.
    fun hasParentAccess(permissions: List<Permission>?): Boolean =
        visible(permissions).isNotEmpty()

    /** Entries the user is allowed to open, in registry order. */
    fun visible(permissions: List<Permission>?): List<BranchTransferItem> =
        all.filter { Permissions.hasAny(permissions, it.anyOf) }
}
