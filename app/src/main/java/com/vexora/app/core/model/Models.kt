package com.vexora.app.core.model

/**
 * VEXORA core domain model.
 *
 * Multi-tenancy rule: every business record belongs to exactly one tenant
 * (company) and carries that tenant's [Tenant.id]. Nothing is ever read or
 * written across tenants. Firestore mirrors this with
 * `tenants/{tenantId}/...` paths and security rules that check membership.
 */

enum class BusinessType(val label: String, val description: String) {
    RETAIL("Retail Store", "Shops, counters and point of sale"),
    WHOLESALE("Wholesale", "Bulk sales, dealers and distribution"),
    INVENTORY("Inventory / Warehouse", "Stock, godowns and transfers"),
    RESTAURANT("Restaurant / Cafe", "Tables, kitchen and billing"),
    SERVICES("Services", "Jobs, appointments and invoicing"),
    MANUFACTURING("Manufacturing", "Production, raw material and dispatch"),
    PHARMACY("Pharmacy / Clinic", "Medicine stock and expiry tracking"),
    SALON("Salon / Spa", "Bookings, packages and staff"),
    OTHER("Other Business", "A flexible workspace for any trade");

    companion object {
        fun fromName(name: String?): BusinessType =
            entries.firstOrNull { it.name == name } ?: OTHER
    }
}

/** Role-based access. Higher roles include the permissions below them. */
enum class UserRole(val label: String, val level: Int) {
    OWNER_ADMIN("Owner / Admin", 100),
    ADMIN("Admin", 80),
    MANAGER("Manager", 60),
    STAFF("Staff", 40),
    VIEWER("Viewer", 20);

    companion object {
        fun fromName(name: String?): UserRole =
            entries.firstOrNull { it.name == name } ?: VIEWER
    }
}

enum class Permission {
    MANAGE_COMPANY,      // company profile, billing, delete tenant
    MANAGE_USERS,        // invite / remove users, change roles
    MANAGE_SETTINGS,
    VIEW_REPORTS,
    MANAGE_INVENTORY,
    CREATE_SALES,
    VIEW_SALES,
    MANAGE_PURCHASES,    // suppliers, purchases (stock in), supplier payments
    VIEW_DASHBOARD
}

object RolePermissions {
    private val map: Map<UserRole, Set<Permission>> = mapOf(
        UserRole.OWNER_ADMIN to Permission.entries.toSet(),
        UserRole.ADMIN to Permission.entries.toSet() - Permission.MANAGE_COMPANY,
        UserRole.MANAGER to setOf(
            Permission.VIEW_REPORTS, Permission.MANAGE_INVENTORY,
            Permission.CREATE_SALES, Permission.VIEW_SALES,
            Permission.MANAGE_PURCHASES, Permission.VIEW_DASHBOARD
        ),
        UserRole.STAFF to setOf(
            Permission.MANAGE_INVENTORY, Permission.CREATE_SALES,
            Permission.VIEW_SALES, Permission.MANAGE_PURCHASES,
            Permission.VIEW_DASHBOARD
        ),
        UserRole.VIEWER to setOf(Permission.VIEW_DASHBOARD, Permission.VIEW_SALES)
    )

    fun permissionsFor(role: UserRole): Set<Permission> = map[role].orEmpty()
    fun has(role: UserRole, permission: Permission): Boolean =
        permission in permissionsFor(role)

    /** Only an owner/admin may grant a role, and never above their own level. */
    fun canGrant(actor: UserRole, target: UserRole): Boolean =
        has(actor, Permission.MANAGE_USERS) && target.level <= actor.level
}

data class Tenant(
    val id: String,
    val name: String,
    val businessType: BusinessType,
    val email: String,
    val phone: String,
    val country: String,
    val state: String = "",
    val district: String = "",
    val city: String,
    val ownerUid: String,
    val createdAtMillis: Long,
    /** Many small businesses have no tax number: then bills are plain, no tax. */
    val hasTaxNumber: Boolean = false,
    /** Tax registration number: TRN (UAE), GSTIN (India), else Tax ID. */
    val taxId: String = "",
    /** Default tax % for new items; auto-set from the country dataset. */
    val defaultTaxRate: Double = 0.0,
    /** Loyalty points (v1.7.0): off by default. */
    val loyaltyEnabled: Boolean = false,
    /** Points earned per 100 spent. */
    val loyaltyPointsPer100: Double = 1.0,
    /** Money value of 1 point when redeeming. */
    val loyaltyPointValue: Double = 1.0
)

data class UserProfile(
    val uid: String,
    val tenantId: String,
    val name: String,
    val email: String,
    val role: UserRole,
    val active: Boolean = true
)

enum class AuthMode { FIREBASE, PREVIEW_LOCAL }

data class Session(
    val tenant: Tenant,
    val profile: UserProfile,
    val mode: AuthMode
) {
    val isPreview: Boolean get() = mode == AuthMode.PREVIEW_LOCAL
}

/** Everything collected by the 3-step company registration flow. */
data class RegistrationDraft(
    val companyName: String,
    val businessEmail: String,
    val phone: String,
    val country: String,
    val state: String = "",
    val district: String = "",
    val city: String,
    val businessType: BusinessType,
    val adminName: String,
    val adminEmail: String,
    val adminPassword: String,
    /** "I have a Tax Number (TRN/GSTIN)" toggle; off = plain bills, no tax. */
    val hasTaxNumber: Boolean = false,
    /** Optional tax registration number (TRN/GSTIN/Tax ID). */
    val taxId: String = ""
)

/**
 * One inventory item. Stored at `tenants/{tenantId}/inventory/{id}` in
 * Firestore, or in the tenant-scoped Room table in preview mode.
 * Quantities/prices are Double so weighed/measured stock (kg, litre)
 * works as well as counted stock (pcs, box).
 */
data class InventoryItem(
    val id: String,
    val tenantId: String,
    val name: String,
    val sku: String = "",
    val category: String = "General",
    val unit: String = "pcs",
    val quantity: Double = 0.0,
    val costPrice: Double = 0.0,
    val salePrice: Double = 0.0,
    val lowStockAlert: Double = 0.0,
    /** Tax % for this item; -1 = not set yet, use the company default. */
    val taxRate: Double = -1.0,
    /** Optional expiry date (epoch millis, start of day); 0 = none. */
    val expiryDateMillis: Long = 0L,
    /** Barcode / EAN / UPC for scan-to-bill (v1.7.0). */
    val barcode: String = "",
    /** Wholesale price; 0 = use sale price. */
    val wholesalePrice: Double = 0.0,
    /** Favourite = quick item in POS. */
    val favourite: Boolean = false,
    val notes: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val createdByUid: String = ""
) {
    /** Item tax % with the company default applied when not set on the item. */
    fun effectiveTaxRate(companyDefaultRate: Double): Double =
        if (taxRate >= 0.0) taxRate else companyDefaultRate.coerceAtLeast(0.0)

    val isLowStock: Boolean get() = InventoryLogic.isLowStock(quantity, lowStockAlert)

    /** Days until expiry (negative = expired); null when no expiry date. */
    fun daysToExpiry(nowMillis: Long): Long? =
        if (expiryDateMillis <= 0) null
        else Math.floorDiv(expiryDateMillis - nowMillis, 86_400_000L)

    fun isExpired(nowMillis: Long): Boolean =
        expiryDateMillis > 0 && expiryDateMillis < nowMillis

    /** Expired already or expiring within 30 days. */
    fun isExpiringSoon(nowMillis: Long): Boolean =
        expiryDateMillis > 0 && expiryDateMillis <= nowMillis + 30L * 86_400_000L
    val stockValue: Double get() = InventoryLogic.stockValue(quantity, costPrice)
}

/** Pure inventory rules - unit-tested, no Android/Firebase dependencies. */
object InventoryLogic {
    val UNITS = listOf("pcs", "kg", "litre", "box", "pack", "metre", "set", "dozen", "bag", "bottle")

    /** Low stock only when an alert level is set and quantity is at/below it. */
    fun isLowStock(quantity: Double, lowStockAlert: Double): Boolean =
        lowStockAlert > 0.0 && quantity <= lowStockAlert

    fun stockValue(quantity: Double, costPrice: Double): Double =
        if (quantity > 0 && costPrice > 0) quantity * costPrice else 0.0

    fun totalStockValue(items: List<InventoryItem>): Double = items.sumOf { it.stockValue }

    fun lowStockCount(items: List<InventoryItem>): Int = items.count { it.isLowStock }

    fun categories(items: List<InventoryItem>): List<String> =
        items.map { it.category.trim() }.filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }.sortedBy { it.lowercase() }

    /** Search across name/SKU/category, plus an optional exact category filter. */
    fun filter(items: List<InventoryItem>, query: String, category: String?): List<InventoryItem> {
        val q = query.trim().lowercase()
        return items.filter { item ->
            (category.isNullOrBlank() || item.category.equals(category, ignoreCase = true)) &&
                (q.isEmpty() || item.name.lowercase().contains(q) ||
                    item.sku.lowercase().contains(q) ||
                    item.barcode.lowercase().contains(q) ||
                    item.category.lowercase().contains(q))
        }.sortedBy { it.name.lowercase() }
    }

    /** Parses a non-negative number; null when blank/invalid/negative. */
    fun parseNonNegative(text: String): Double? {
        val value = text.trim().replace(",", "").toDoubleOrNull() ?: return null
        return if (value >= 0.0) value else null
    }

    /** Field errors for the add/edit form; empty map means valid. Blank numbers count as 0. */
    fun validateForm(
        name: String,
        quantity: String,
        costPrice: String,
        salePrice: String,
        lowStockAlert: String,
        taxRate: String = ""
    ): Map<String, String> {
        val errors = mutableMapOf<String, String>()
        if (name.isBlank()) errors["name"] = "Item name is required."
        fun number(field: String, text: String, label: String) {
            if (text.isNotBlank() && parseNonNegative(text) == null) {
                errors[field] = "$label must be a number of 0 or more."
            }
        }
        number("quantity", quantity, "Quantity")
        number("costPrice", costPrice, "Cost price")
        number("salePrice", salePrice, "Sale price")
        number("lowStockAlert", lowStockAlert, "Low-stock alert")
        number("taxRate", taxRate, "Tax rate")
        val parsedTax = parseNonNegative(taxRate)
        if (parsedTax != null && parsedTax > 100.0) {
            errors["taxRate"] = "Tax rate cannot be more than 100%."
        }
        return errors
    }

    /** New quantity after an adjustment; never below zero. */
    fun adjustedQuantity(current: Double, delta: Double): Double =
        (current + delta).coerceAtLeast(0.0)

    /** "12", "2.5" - trims trailing zeros for display. */
    fun formatQuantity(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString()
        else String.format(java.util.Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')

    /** Grouped money with 2 decimals, no currency symbol (multi-country). */
    fun formatMoney(value: Double): String =
        String.format(java.util.Locale.US, "%,.2f", value)
}

object Validators {
    private val emailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun isValidEmail(value: String): Boolean = emailRegex.matches(value.trim())

    fun passwordProblem(password: String): String? = when {
        password.length < 8 -> "Password must be at least 8 characters."
        password.none { it.isDigit() } -> "Password must contain a number."
        password.none { it.isLetter() } -> "Password must contain a letter."
        else -> null
    }

    fun isValidPhone(value: String): Boolean {
        val digits = value.count { it.isDigit() }
        return digits in 7..15
    }
}
