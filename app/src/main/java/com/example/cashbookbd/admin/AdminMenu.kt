package com.example.cashbookbd.admin

import com.example.cashbookbd.session.MenuPermissions
import com.example.cashbookbd.session.Permission
import com.example.cashbookbd.session.Permissions

/**
 * One entry in the Admin menu, mirroring the web sidebar's "Admin" group.
 * [supported] is false for entries with no mobile equivalent yet (the lists,
 * role CRUD, orders, uploads) — they appear but open a "coming soon" screen.
 */
data class AdminItem(
    val key: String,
    val title: String,
    val anyOf: List<String>,
    val supported: Boolean,
    /** Shown only to the platform's own administrator (the web's `platformAdmin`). */
    val platformOnly: Boolean = false,
    /** Super Admin / Administrator only, by role (settings `is_administrator`), whatever the permissions (web b0a0548b). */
    val administratorOnly: Boolean = false,
)

/** The Admin menu registry and its permission rules. */
object AdminMenu {

    /** Routes to the dedicated Highlight Rules screen (see AdminHomeScreen). */
    const val HIGHLIGHT_RULES_KEY = "highlightRules"

    /** Routes to the dedicated User List screen (list + edit + temp password). */
    const val USER_LIST_KEY = "userList"

    /** Routes to the dedicated Role & Permission screen (role picker + toggles). */
    const val ROLES_KEY = "roles"

    /** Routes to the Add Role form. */
    const val ADD_ROLES_KEY = "addRoles"

    /** Routes to the Business Types screen (form + list, switch, no delete). */
    const val BUSINESS_TYPES_KEY = "businessTypes"

    /** Routes to the App Versions screen (the version check's list). */
    const val APP_VERSIONS_KEY = "appVersions"

    private val USER_VIEW = listOf("all.user.view")

    val all: List<AdminItem> = listOf(
        // Each item is gated on its OWN web-sidebar permission, not a broad
        // branch.view / all.user.view (which was leaking items into the menu).
        // Within one web tab group the order here is the web's tab order: an
        // arranged (flat) Admin menu keeps a group's tabs in registry order.
        AdminItem("companyList", "Company Settings", listOf("company.view"), supported = true),
        AdminItem("branchList", "Branch Settings", listOf("branch.view"), supported = true),
        // Product Tracking moved to its own drawer section (with its two
        // reports), mirroring the web's product_tracking sidebar group.
        AdminItem("softwareInfo", "Software Information", listOf("software.information"), supported = true),
        AdminItem("userList", "User List", USER_VIEW, supported = true),
        AdminItem("companyUser", "Company User", listOf("company.user"), supported = true, administratorOnly = true),
        AdminItem("onlineUsers", "Online Users", listOf("online.users"), supported = true, administratorOnly = true),
        // Its own permission, not borrowed from online.users: seeing who is
        // working right now and reading back over someone's hours are different
        // questions to be allowed to ask.
        AdminItem("loginHistory", "Login History", listOf("user.login.log"), supported = true, administratorOnly = true),
        AdminItem(
            "resellers", "Resellers",
            listOf("reseller.view"), supported = true,
        ),
        // Platform broadcasts; the server additionally restricts to company 1.
        AdminItem(
            "adminNotifications", "Admin Notifications",
            listOf("admin.notifications.view"), supported = true,
        ),
        // Platform screens (the server additionally restricts to platform admin).
        AdminItem(
            "inAppMessages", "In-App Messages",
            listOf("admin.in.app.messages.view"), supported = true,
        ),
        // The trades a branch may say it is in (web 51b6c5d8) — a switch and
        // no bin: branches store the id, so a freed one would be inherited.
        AdminItem(
            BUSINESS_TYPES_KEY, "Business Types",
            listOf("business.create"), supported = true,
        ),
        AdminItem(
            "inventorySystems", "Inventory Systems",
            listOf("inventory.systems.view"), supported = true,
        ),
        // The walkthrough-link list this app's tutorial buttons read from.
        AdminItem(
            "tutorialVideos", "Tutorial Videos",
            listOf("tutorial.videos.manage"), supported = true,
        ),
        // The platform's master website templates (server: platform.admin).
        AdminItem(
            "websiteTemplates", "Website Templates",
            listOf("website.templates.manage"), supported = true, platformOnly = true,
        ),
        // The mobile app's release list: optional / mandatory updates. Lives on
        // my.cashbookbd.com only (server: platform.admin).
        AdminItem(
            APP_VERSIONS_KEY, "App Versions",
            listOf("app.version.manage"), supported = true, platformOnly = true,
        ),
        AdminItem("smsLogs", "SMS Logs", listOf("sms.logs"), supported = true),
        AdminItem("smsTemplates", "SMS Templates", listOf("sms.templates"), supported = true),
        AdminItem("roles", "Roles", listOf("roles.view"), supported = true),
        AdminItem("addRoles", "Add Roles", listOf("roles.create"), supported = true),
        // Global Spatie permissions; the server restricts writes to company 1.
        AdminItem("addPermission", "Add Permission", listOf("permission.create"), supported = true),
        AdminItem("dayClose", "Day Close", listOf("dayclose.create"), supported = true),
        AdminItem("addGroupReport", "Add Group Report", listOf("group.report.setup"), supported = true),
        AdminItem(HIGHLIGHT_RULES_KEY, "Highlight Rules", listOf("highlight.rules"), supported = true),
        AdminItem("arrangeMenu", "Arrange Menu", listOf("menu.arrangement"), supported = true),
        AdminItem("orders", "Orders", listOf("order.view"), supported = true),
        AdminItem("orderWithTransaction", "Order With Transaction", listOf("order.transaction.view"), supported = true),
        AdminItem("averagePrice", "Average Price", listOf("order.avg.price"), supported = true),
        // The two delivery reports: what is still owed, and one order's
        // deliveries. Both read endpoints the app already calls.
        AdminItem("orderUndelivery", "Pending Deliveries", listOf("order.view"), supported = true),
        AdminItem("orderDeliveryHistory", "Delivery History", listOf("order.transaction.view"), supported = true),
        AdminItem("approvalCenter", "Approval Center", listOf("approval.center"), supported = true),
        AdminItem("voucherApproval", "Voucher Approval", listOf("voucher.approval"), supported = true),
        AdminItem("approvalRemove", "Approval Remove", listOf("remove.approval"), supported = true),
        AdminItem("changeVoucherType", "Change Voucher Type", listOf("change.vourcher.type"), supported = true),
        AdminItem("voucherUpload", "Voucher Upload", listOf("voucher.photo.upload"), supported = true),
        AdminItem("bulkUpload", "Bulk Upload", listOf("bulk.photo.upload"), supported = true),
    )

    private val byKey: Map<String, AdminItem> = all.associateBy { it.key }

    fun byKey(key: String?): AdminItem? = key?.let { byKey[it] }

    /** True when the user can see the Admin parent section at all. */
    // The web rule: a menu opens exactly when one of its entries does.
    fun hasParentAccess(permissions: List<Permission>?): Boolean =
        visible(permissions).isNotEmpty()

    /** Admin entries the user is allowed to open, in registry order. */
    fun visible(
        permissions: List<Permission>?,
        isPlatformAdmin: Boolean = false,
        isAdministrator: Boolean = false,
    ): List<AdminItem> =
        all.filter {
            // No permission listed = hidden: every web Admin tab names its own key.
            Permissions.hasAny(permissions, it.anyOf) &&
                (!it.platformOnly || isPlatformAdmin) &&
                (!it.administratorOnly || isAdministrator)
        }
}
