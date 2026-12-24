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
    VIEW_DASHBOARD
}

object RolePermissions {
    private val map: Map<UserRole, Set<Permission>> = mapOf(
        UserRole.OWNER_ADMIN to Permission.entries.toSet(),
        UserRole.ADMIN to Permission.entries.toSet() - Permission.MANAGE_COMPANY,
        UserRole.MANAGER to setOf(
            Permission.VIEW_REPORTS, Permission.MANAGE_INVENTORY,
            Permission.CREATE_SALES, Permission.VIEW_SALES, Permission.VIEW_DASHBOARD
        ),
        UserRole.STAFF to setOf(
            Permission.MANAGE_INVENTORY, Permission.CREATE_SALES,
            Permission.VIEW_SALES, Permission.VIEW_DASHBOARD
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
    val city: String,
    val ownerUid: String,
    val createdAtMillis: Long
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
    val city: String,
    val businessType: BusinessType,
    val adminName: String,
    val adminEmail: String,
    val adminPassword: String
)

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
