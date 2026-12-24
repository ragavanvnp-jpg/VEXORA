package com.vexora.app.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.vexora.app.core.model.AuthMode
import com.vexora.app.core.model.BusinessType
import com.vexora.app.core.model.InventoryItem
import com.vexora.app.core.model.Session
import com.vexora.app.core.model.Tenant
import com.vexora.app.core.model.UserProfile
import com.vexora.app.core.model.UserRole

/**
 * Room offline cache. Every row is scoped by tenantId so one company's
 * cached data can never surface inside another company's session.
 * Passwords are never stored locally - Firebase Authentication owns them.
 */

@Entity(tableName = "tenants")
data class TenantEntity(
    @PrimaryKey val id: String,
    val name: String,
    val businessType: String,
    val email: String,
    val phone: String,
    val country: String,
    val state: String = "",
    val district: String = "",
    val city: String,
    val ownerUid: String,
    val createdAtMillis: Long,
    val hasTaxNumber: Boolean = false,
    val taxId: String = "",
    /** -1 = pre-v1.4.0 row; resolve from country dataset when tax is on. */
    val defaultTaxRate: Double = -1.0,
    val loyaltyEnabled: Boolean = false,
    val loyaltyPointsPer100: Double = 1.0,
    val loyaltyPointValue: Double = 1.0
) {
    fun toDomain() = Tenant(
        id, name, BusinessType.fromName(businessType), email, phone,
        country, state, district, city, ownerUid, createdAtMillis,
        hasTaxNumber = hasTaxNumber, taxId = taxId,
        defaultTaxRate = when {
            !hasTaxNumber -> 0.0
            defaultTaxRate >= 0.0 -> defaultTaxRate
            else -> com.vexora.app.core.model.TaxLogic.defaultRate(country)
        },
        loyaltyEnabled = loyaltyEnabled,
        loyaltyPointsPer100 = loyaltyPointsPer100,
        loyaltyPointValue = loyaltyPointValue
    )

    companion object {
        fun from(t: Tenant) = TenantEntity(
            t.id, t.name, t.businessType.name, t.email, t.phone,
            t.country, t.state, t.district, t.city, t.ownerUid, t.createdAtMillis,
            t.hasTaxNumber, t.taxId, t.defaultTaxRate,
            t.loyaltyEnabled, t.loyaltyPointsPer100, t.loyaltyPointValue
        )
    }
}

@Entity(
    tableName = "users",
    indices = [Index(value = ["tenantId"]), Index(value = ["tenantId", "uid"], unique = true)]
)
data class UserEntity(
    @PrimaryKey val uid: String,
    val tenantId: String,
    val name: String,
    val email: String,
    val role: String,
    val active: Boolean
) {
    fun toDomain() = UserProfile(uid, tenantId, name, email, UserRole.fromName(role), active)

    companion object {
        fun from(u: UserProfile) =
            UserEntity(u.uid, u.tenantId, u.name, u.email, u.role.name, u.active)
    }
}

@Entity(
    tableName = "inventory_items",
    indices = [Index(value = ["tenantId"]), Index(value = ["tenantId", "name"])]
)
data class InventoryItemEntity(
    @PrimaryKey val id: String,
    val tenantId: String,
    val name: String,
    val sku: String,
    val category: String,
    val unit: String,
    val quantity: Double,
    val costPrice: Double,
    val salePrice: Double,
    val lowStockAlert: Double,
    /** -1 = not set; company default applies. */
    val taxRate: Double = -1.0,
    val expiryDateMillis: Long = 0L,
    val barcode: String = "",
    val wholesalePrice: Double = 0.0,
    val favourite: Boolean = false,
    val notes: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val createdByUid: String
) {
    fun toDomain() = InventoryItem(
        id, tenantId, name, sku, category, unit, quantity, costPrice,
        salePrice, lowStockAlert, taxRate, expiryDateMillis,
        barcode = barcode, wholesalePrice = wholesalePrice, favourite = favourite,
        notes = notes,
        createdAtMillis, updatedAtMillis, createdByUid
    )

    companion object {
        fun from(item: InventoryItem) = InventoryItemEntity(
            item.id, item.tenantId, item.name, item.sku, item.category, item.unit,
            item.quantity, item.costPrice, item.salePrice, item.lowStockAlert,
            item.taxRate, item.expiryDateMillis, item.barcode,
            item.wholesalePrice, item.favourite, item.notes,
            item.createdAtMillis, item.updatedAtMillis, item.createdByUid
        )
    }
}

@Entity(tableName = "session")
data class SessionEntity(
    @PrimaryKey val id: Int = 1,
    val tenantId: String,
    val uid: String,
    val mode: String
)

@Dao
interface VexoraDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTenant(tenant: TenantEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: SessionEntity)

    @Query("SELECT * FROM tenants WHERE id = :tenantId")
    suspend fun tenant(tenantId: String): TenantEntity?

    @Query("SELECT * FROM users WHERE uid = :uid AND tenantId = :tenantId")
    suspend fun user(uid: String, tenantId: String): UserEntity?

    @Query("SELECT * FROM session WHERE id = 1")
    suspend fun session(): SessionEntity?

    @Query("DELETE FROM session")
    suspend fun clearSession()

    @Query("SELECT * FROM users WHERE tenantId = :tenantId ORDER BY name")
    suspend fun usersOfTenant(tenantId: String): List<UserEntity>

    // Inventory (preview/local mode; cloud mode reads Firestore instead).
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInventoryItem(item: InventoryItemEntity)

    @Query("SELECT * FROM inventory_items WHERE tenantId = :tenantId ORDER BY name COLLATE NOCASE")
    fun inventoryItemsFlow(tenantId: String): kotlinx.coroutines.flow.Flow<List<InventoryItemEntity>>

    @Query("SELECT * FROM inventory_items WHERE id = :id AND tenantId = :tenantId")
    suspend fun inventoryItem(id: String, tenantId: String): InventoryItemEntity?

    @Query("DELETE FROM inventory_items WHERE id = :id AND tenantId = :tenantId")
    suspend fun deleteInventoryItem(id: String, tenantId: String)

    // Business modules v1.2.0 (preview/local mode).
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomer(customer: CustomerEntity)

    @Query("SELECT * FROM customers WHERE tenantId = :tenantId ORDER BY name COLLATE NOCASE")
    fun customersFlow(tenantId: String): kotlinx.coroutines.flow.Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE id = :id AND tenantId = :tenantId")
    suspend fun customer(id: String, tenantId: String): CustomerEntity?

    @Query("DELETE FROM customers WHERE id = :id AND tenantId = :tenantId")
    suspend fun deleteCustomer(id: String, tenantId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayment(payment: PaymentEntity)

    @Query("SELECT * FROM payments WHERE tenantId = :tenantId ORDER BY createdAtMillis DESC")
    fun paymentsFlow(tenantId: String): kotlinx.coroutines.flow.Flow<List<PaymentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSale(sale: SaleEntity)

    @Query("SELECT * FROM sales WHERE tenantId = :tenantId ORDER BY createdAtMillis DESC")
    fun salesFlow(tenantId: String): kotlinx.coroutines.flow.Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales WHERE id = :id AND tenantId = :tenantId")
    suspend fun sale(id: String, tenantId: String): SaleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInvite(invite: InviteEntity)

    @Query("SELECT * FROM invites WHERE tenantId = :tenantId ORDER BY createdAtMillis DESC")
    fun invitesFlow(tenantId: String): kotlinx.coroutines.flow.Flow<List<InviteEntity>>

    @Query("DELETE FROM invites WHERE id = :id AND tenantId = :tenantId")
    suspend fun deleteInvite(id: String, tenantId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCounter(counter: CounterEntity)

    @Query("SELECT * FROM counters WHERE tenantId = :tenantId")
    suspend fun counter(tenantId: String): CounterEntity?

    @Query("SELECT * FROM users WHERE tenantId = :tenantId ORDER BY name")
    fun usersFlow(tenantId: String): kotlinx.coroutines.flow.Flow<List<UserEntity>>

    @Query("DELETE FROM users WHERE uid = :uid AND tenantId = :tenantId")
    suspend fun deleteUser(uid: String, tenantId: String)

    // Purchases & suppliers + returns v1.6.0 (preview/local mode).
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSupplier(supplier: SupplierEntity)

    @Query("SELECT * FROM suppliers WHERE tenantId = :tenantId ORDER BY name COLLATE NOCASE")
    fun suppliersFlow(tenantId: String): kotlinx.coroutines.flow.Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers WHERE id = :id AND tenantId = :tenantId")
    suspend fun supplier(id: String, tenantId: String): SupplierEntity?

    @Query("DELETE FROM suppliers WHERE id = :id AND tenantId = :tenantId")
    suspend fun deleteSupplier(id: String, tenantId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSupplierPayment(payment: SupplierPaymentEntity)

    @Query("SELECT * FROM supplier_payments WHERE tenantId = :tenantId ORDER BY createdAtMillis DESC")
    fun supplierPaymentsFlow(tenantId: String): kotlinx.coroutines.flow.Flow<List<SupplierPaymentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPurchase(purchase: PurchaseEntity)

    @Query("SELECT * FROM purchases WHERE tenantId = :tenantId ORDER BY createdAtMillis DESC")
    fun purchasesFlow(tenantId: String): kotlinx.coroutines.flow.Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases WHERE id = :id AND tenantId = :tenantId")
    suspend fun purchase(id: String, tenantId: String): PurchaseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReturn(saleReturn: ReturnEntity)

    @Query("SELECT * FROM returns WHERE tenantId = :tenantId ORDER BY createdAtMillis DESC")
    fun returnsFlow(tenantId: String): kotlinx.coroutines.flow.Flow<List<ReturnEntity>>

    // v1.7.0 expenses + held bills.
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(expense: ExpenseEntity)

    @Query("SELECT * FROM expenses WHERE tenantId = :tenantId ORDER BY expenseDateMillis DESC")
    fun expensesFlow(tenantId: String): kotlinx.coroutines.flow.Flow<List<ExpenseEntity>>

    @Query("DELETE FROM expenses WHERE id = :id AND tenantId = :tenantId")
    suspend fun deleteExpense(id: String, tenantId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHeldBill(bill: HeldBillEntity)

    @Query("SELECT * FROM held_bills WHERE tenantId = :tenantId ORDER BY createdAtMillis DESC")
    fun heldBillsFlow(tenantId: String): kotlinx.coroutines.flow.Flow<List<HeldBillEntity>>

    @Query("DELETE FROM held_bills WHERE id = :id AND tenantId = :tenantId")
    suspend fun deleteHeldBill(id: String, tenantId: String)

    @Query("DELETE FROM tenants WHERE id = :tenantId")
    suspend fun deleteTenantRow(tenantId: String)
}

/** v1 -> v2: adds the inventory_items table; existing session/tenant data is kept. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `inventory_items` (" +
                "`id` TEXT NOT NULL, `tenantId` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`sku` TEXT NOT NULL, `category` TEXT NOT NULL, `unit` TEXT NOT NULL, " +
                "`quantity` REAL NOT NULL, `costPrice` REAL NOT NULL, " +
                "`salePrice` REAL NOT NULL, `lowStockAlert` REAL NOT NULL, " +
                "`notes` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, " +
                "`updatedAtMillis` INTEGER NOT NULL, `createdByUid` TEXT NOT NULL, " +
                "PRIMARY KEY(`id`))"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_inventory_items_tenantId` " +
                "ON `inventory_items` (`tenantId`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_inventory_items_tenantId_name` " +
                "ON `inventory_items` (`tenantId`, `name`)"
        )
    }
}

/** v2 -> v3: adds state/district columns to tenants; existing data is kept. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `tenants` ADD COLUMN `state` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `tenants` ADD COLUMN `district` TEXT NOT NULL DEFAULT ''")
    }
}

@Database(
    entities = [
        TenantEntity::class, UserEntity::class, SessionEntity::class,
        InventoryItemEntity::class, CustomerEntity::class, PaymentEntity::class,
        SaleEntity::class, InviteEntity::class, CounterEntity::class,
        SupplierEntity::class, SupplierPaymentEntity::class,
        PurchaseEntity::class, ReturnEntity::class,
        ExpenseEntity::class, HeldBillEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class VexoraDatabase : RoomDatabase() {
    abstract fun dao(): VexoraDao

    companion object {
        @Volatile private var instance: VexoraDatabase? = null

        fun get(context: Context): VexoraDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    VexoraDatabase::class.java,
                    "vexora.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .build().also { instance = it }
            }
    }
}

/** Persists a session (tenant + profile + mode) into the Room cache. */
suspend fun VexoraDao.saveSession(session: Session) {
    upsertTenant(TenantEntity.from(session.tenant))
    upsertUser(UserEntity.from(session.profile))
    upsertSession(SessionEntity(tenantId = session.tenant.id, uid = session.profile.uid, mode = session.mode.name))
}

suspend fun VexoraDao.restoreSession(): Session? {
    val row = session() ?: return null
    val tenant = tenant(row.tenantId)?.toDomain() ?: return null
    val profile = user(row.uid, row.tenantId)?.toDomain() ?: return null
    val mode = runCatching { AuthMode.valueOf(row.mode) }.getOrDefault(AuthMode.PREVIEW_LOCAL)
    return Session(tenant, profile, mode)
}

// ---------- v1.2.0 business modules (preview/local storage) ----------

@Entity(tableName = "customers", indices = [Index(value = ["tenantId"]), Index(value = ["tenantId", "name"])])
data class CustomerEntity(
    @PrimaryKey val id: String, val tenantId: String, val name: String,
    val phone: String, val email: String, val address: String, val city: String,
    val state: String = "", val taxId: String = "",
    val openingBalance: Double, val balance: Double, val notes: String,
    val loyaltyPoints: Double = 0.0,
    val createdAtMillis: Long, val updatedAtMillis: Long, val createdByUid: String
) {
    fun toDomain() = com.vexora.app.core.model.Customer(
        id, tenantId, name, phone, email, address, city, state, taxId,
        openingBalance, balance, notes, loyaltyPoints = loyaltyPoints,
        createdAtMillis = createdAtMillis, updatedAtMillis = updatedAtMillis,
        createdByUid = createdByUid
    )
    companion object {
        fun from(c: com.vexora.app.core.model.Customer) = CustomerEntity(
            c.id, c.tenantId, c.name, c.phone, c.email, c.address, c.city, c.state, c.taxId,
            c.openingBalance, c.balance, c.notes, c.loyaltyPoints,
            c.createdAtMillis, c.updatedAtMillis, c.createdByUid
        )
    }
}

@Entity(tableName = "payments", indices = [Index(value = ["tenantId"]), Index(value = ["tenantId", "customerId"])])
data class PaymentEntity(
    @PrimaryKey val id: String, val tenantId: String, val customerId: String,
    val customerName: String, val amount: Double, val method: String, val note: String,
    val createdAtMillis: Long, val createdByUid: String
) {
    fun toDomain() = com.vexora.app.core.model.CustomerPayment(
        id, tenantId, customerId, customerName, amount, method, note, createdAtMillis, createdByUid
    )
    companion object {
        fun from(p: com.vexora.app.core.model.CustomerPayment) = PaymentEntity(
            p.id, p.tenantId, p.customerId, p.customerName, p.amount, p.method, p.note,
            p.createdAtMillis, p.createdByUid
        )
    }
}

@Entity(tableName = "sales", indices = [Index(value = ["tenantId"]), Index(value = ["tenantId", "createdAtMillis"])])
data class SaleEntity(
    @PrimaryKey val id: String, val tenantId: String, val invoiceNumber: String,
    val customerId: String, val customerName: String, val linesJson: String,
    val subtotal: Double, val discount: Double, val taxPercent: Double, val taxAmount: Double,
    val taxApplied: Boolean = true, val taxName: String = "",
    val companyTaxId: String = "", val customerTaxId: String = "",
    val cgstAmount: Double = 0.0, val sgstAmount: Double = 0.0, val igstAmount: Double = 0.0,
    val total: Double, val paidAmount: Double, val dueAmount: Double, val paymentMethod: String,
    val paymentsJson: String = "", val priceType: String = "Retail",
    val loyaltyEarned: Double = 0.0, val loyaltyRedeemed: Double = 0.0,
    val status: String, val createdAtMillis: Long, val createdByUid: String,
    val createdByName: String, val voidedAtMillis: Long, val voidedByUid: String
) {
    companion object
}

@Entity(tableName = "invites", indices = [Index(value = ["tenantId"])])
data class InviteEntity(
    @PrimaryKey val id: String, val tenantId: String, val name: String, val email: String,
    val role: String, val status: String, val invitedByUid: String, val invitedByName: String,
    val companyName: String, val createdAtMillis: Long
) {
    fun toDomain() = com.vexora.app.core.model.StaffInvite(
        id, tenantId, name, email, UserRole.fromName(role),
        runCatching { com.vexora.app.core.model.InviteStatus.valueOf(status) }
            .getOrDefault(com.vexora.app.core.model.InviteStatus.PENDING),
        invitedByUid, invitedByName, companyName, createdAtMillis
    )
    companion object {
        fun from(i: com.vexora.app.core.model.StaffInvite) = InviteEntity(
            i.id, i.tenantId, i.name, i.email, i.role.name, i.status.name,
            i.invitedByUid, i.invitedByName, i.companyName, i.createdAtMillis
        )
    }
}

@Entity(tableName = "counters")
data class CounterEntity(
    @PrimaryKey val tenantId: String, val invoiceSeq: Long,
    val purchaseSeq: Long = 0L, val returnSeq: Long = 0L
)

/** v3 -> v4: customers, payments, sales, invites, counters. Existing data kept. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `customers` (`id` TEXT NOT NULL, `tenantId` TEXT NOT NULL, `name` TEXT NOT NULL, `phone` TEXT NOT NULL, `email` TEXT NOT NULL, `address` TEXT NOT NULL, `city` TEXT NOT NULL, `openingBalance` REAL NOT NULL, `balance` REAL NOT NULL, `notes` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, `updatedAtMillis` INTEGER NOT NULL, `createdByUid` TEXT NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_customers_tenantId` ON `customers` (`tenantId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_customers_tenantId_name` ON `customers` (`tenantId`, `name`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `payments` (`id` TEXT NOT NULL, `tenantId` TEXT NOT NULL, `customerId` TEXT NOT NULL, `customerName` TEXT NOT NULL, `amount` REAL NOT NULL, `method` TEXT NOT NULL, `note` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, `createdByUid` TEXT NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_tenantId` ON `payments` (`tenantId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_tenantId_customerId` ON `payments` (`tenantId`, `customerId`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `sales` (`id` TEXT NOT NULL, `tenantId` TEXT NOT NULL, `invoiceNumber` TEXT NOT NULL, `customerId` TEXT NOT NULL, `customerName` TEXT NOT NULL, `linesJson` TEXT NOT NULL, `subtotal` REAL NOT NULL, `discount` REAL NOT NULL, `taxPercent` REAL NOT NULL, `taxAmount` REAL NOT NULL, `total` REAL NOT NULL, `paidAmount` REAL NOT NULL, `dueAmount` REAL NOT NULL, `paymentMethod` TEXT NOT NULL, `status` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, `createdByUid` TEXT NOT NULL, `createdByName` TEXT NOT NULL, `voidedAtMillis` INTEGER NOT NULL, `voidedByUid` TEXT NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_tenantId` ON `sales` (`tenantId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_sales_tenantId_createdAtMillis` ON `sales` (`tenantId`, `createdAtMillis`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `invites` (`id` TEXT NOT NULL, `tenantId` TEXT NOT NULL, `name` TEXT NOT NULL, `email` TEXT NOT NULL, `role` TEXT NOT NULL, `status` TEXT NOT NULL, `invitedByUid` TEXT NOT NULL, `invitedByName` TEXT NOT NULL, `companyName` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_invites_tenantId` ON `invites` (`tenantId`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `counters` (`tenantId` TEXT NOT NULL, `invoiceSeq` INTEGER NOT NULL, PRIMARY KEY(`tenantId`))")
    }
}

/** v4 -> v5: tax-ready fields (v1.4.0). Existing rows keep plain/no-tax defaults. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `tenants` ADD COLUMN `hasTaxNumber` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `tenants` ADD COLUMN `taxId` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `tenants` ADD COLUMN `defaultTaxRate` REAL NOT NULL DEFAULT -1")
        db.execSQL("ALTER TABLE `inventory_items` ADD COLUMN `taxRate` REAL NOT NULL DEFAULT -1")
        db.execSQL("ALTER TABLE `customers` ADD COLUMN `state` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `customers` ADD COLUMN `taxId` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `sales` ADD COLUMN `taxApplied` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `sales` ADD COLUMN `taxName` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `sales` ADD COLUMN `companyTaxId` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `sales` ADD COLUMN `customerTaxId` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `sales` ADD COLUMN `cgstAmount` REAL NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `sales` ADD COLUMN `sgstAmount` REAL NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `sales` ADD COLUMN `igstAmount` REAL NOT NULL DEFAULT 0")
    }
}

// ---------- v1.6.0 purchases, suppliers, returns (preview/local storage) ----------

@Entity(tableName = "suppliers", indices = [Index(value = ["tenantId"]), Index(value = ["tenantId", "name"])])
data class SupplierEntity(
    @PrimaryKey val id: String, val tenantId: String, val name: String,
    val phone: String, val email: String, val address: String, val taxId: String,
    val openingBalance: Double, val balance: Double, val notes: String,
    val createdAtMillis: Long, val updatedAtMillis: Long, val createdByUid: String
) {
    fun toDomain() = com.vexora.app.core.model.Supplier(
        id, tenantId, name, phone, email, address, taxId,
        openingBalance, balance, notes, createdAtMillis, updatedAtMillis, createdByUid
    )
    companion object {
        fun from(s: com.vexora.app.core.model.Supplier) = SupplierEntity(
            s.id, s.tenantId, s.name, s.phone, s.email, s.address, s.taxId,
            s.openingBalance, s.balance, s.notes, s.createdAtMillis, s.updatedAtMillis, s.createdByUid
        )
    }
}

@Entity(tableName = "supplier_payments", indices = [Index(value = ["tenantId"]), Index(value = ["tenantId", "supplierId"])])
data class SupplierPaymentEntity(
    @PrimaryKey val id: String, val tenantId: String, val supplierId: String,
    val supplierName: String, val amount: Double, val method: String, val note: String,
    val createdAtMillis: Long, val createdByUid: String
) {
    fun toDomain() = com.vexora.app.core.model.SupplierPayment(
        id, tenantId, supplierId, supplierName, amount, method, note, createdAtMillis, createdByUid
    )
    companion object {
        fun from(p: com.vexora.app.core.model.SupplierPayment) = SupplierPaymentEntity(
            p.id, p.tenantId, p.supplierId, p.supplierName, p.amount, p.method, p.note,
            p.createdAtMillis, p.createdByUid
        )
    }
}

@Entity(tableName = "purchases", indices = [Index(value = ["tenantId"]), Index(value = ["tenantId", "createdAtMillis"])])
data class PurchaseEntity(
    @PrimaryKey val id: String, val tenantId: String, val purchaseNumber: String,
    val supplierId: String, val supplierName: String, val linesJson: String,
    val subtotal: Double, val discount: Double, val taxAmount: Double,
    val taxApplied: Boolean = true, val taxName: String = "",
    val companyTaxId: String = "", val supplierTaxId: String = "",
    val cgstAmount: Double = 0.0, val sgstAmount: Double = 0.0, val igstAmount: Double = 0.0,
    val total: Double, val paidAmount: Double, val dueAmount: Double, val paymentMethod: String,
    val status: String, val createdAtMillis: Long, val createdByUid: String,
    val createdByName: String, val voidedAtMillis: Long, val voidedByUid: String
) {
    companion object
}

@Entity(tableName = "returns", indices = [Index(value = ["tenantId"]), Index(value = ["tenantId", "saleId"])])
data class ReturnEntity(
    @PrimaryKey val id: String, val tenantId: String, val returnNumber: String,
    val saleId: String, val invoiceNumber: String,
    val customerId: String, val customerName: String,
    val type: String, val reason: String, val condition: String,
    val linesJson: String, val replacementLinesJson: String,
    val returnValue: Double, val replacementValue: Double,
    val differenceAmount: Double, val dueReduction: Double, val cashRefund: Double,
    val createdAtMillis: Long, val createdByUid: String, val createdByName: String
) {
    companion object
}

/** v5 -> v6: suppliers, supplier payments, purchases, returns, expiry, counters. */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `inventory_items` ADD COLUMN `expiryDateMillis` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `counters` ADD COLUMN `purchaseSeq` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `counters` ADD COLUMN `returnSeq` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("CREATE TABLE IF NOT EXISTS `suppliers` (`id` TEXT NOT NULL, `tenantId` TEXT NOT NULL, `name` TEXT NOT NULL, `phone` TEXT NOT NULL, `email` TEXT NOT NULL, `address` TEXT NOT NULL, `taxId` TEXT NOT NULL, `openingBalance` REAL NOT NULL, `balance` REAL NOT NULL, `notes` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, `updatedAtMillis` INTEGER NOT NULL, `createdByUid` TEXT NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_suppliers_tenantId` ON `suppliers` (`tenantId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_suppliers_tenantId_name` ON `suppliers` (`tenantId`, `name`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `supplier_payments` (`id` TEXT NOT NULL, `tenantId` TEXT NOT NULL, `supplierId` TEXT NOT NULL, `supplierName` TEXT NOT NULL, `amount` REAL NOT NULL, `method` TEXT NOT NULL, `note` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, `createdByUid` TEXT NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_payments_tenantId` ON `supplier_payments` (`tenantId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_supplier_payments_tenantId_supplierId` ON `supplier_payments` (`tenantId`, `supplierId`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `purchases` (`id` TEXT NOT NULL, `tenantId` TEXT NOT NULL, `purchaseNumber` TEXT NOT NULL, `supplierId` TEXT NOT NULL, `supplierName` TEXT NOT NULL, `linesJson` TEXT NOT NULL, `subtotal` REAL NOT NULL, `discount` REAL NOT NULL, `taxAmount` REAL NOT NULL, `taxApplied` INTEGER NOT NULL DEFAULT 1, `taxName` TEXT NOT NULL DEFAULT '', `companyTaxId` TEXT NOT NULL DEFAULT '', `supplierTaxId` TEXT NOT NULL DEFAULT '', `cgstAmount` REAL NOT NULL DEFAULT 0, `sgstAmount` REAL NOT NULL DEFAULT 0, `igstAmount` REAL NOT NULL DEFAULT 0, `total` REAL NOT NULL, `paidAmount` REAL NOT NULL, `dueAmount` REAL NOT NULL, `paymentMethod` TEXT NOT NULL, `status` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, `createdByUid` TEXT NOT NULL, `createdByName` TEXT NOT NULL, `voidedAtMillis` INTEGER NOT NULL, `voidedByUid` TEXT NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchases_tenantId` ON `purchases` (`tenantId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchases_tenantId_createdAtMillis` ON `purchases` (`tenantId`, `createdAtMillis`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `returns` (`id` TEXT NOT NULL, `tenantId` TEXT NOT NULL, `returnNumber` TEXT NOT NULL, `saleId` TEXT NOT NULL, `invoiceNumber` TEXT NOT NULL, `customerId` TEXT NOT NULL, `customerName` TEXT NOT NULL, `type` TEXT NOT NULL, `reason` TEXT NOT NULL, `condition` TEXT NOT NULL, `linesJson` TEXT NOT NULL, `replacementLinesJson` TEXT NOT NULL, `returnValue` REAL NOT NULL, `replacementValue` REAL NOT NULL, `differenceAmount` REAL NOT NULL, `dueReduction` REAL NOT NULL, `cashRefund` REAL NOT NULL, `createdAtMillis` INTEGER NOT NULL, `createdByUid` TEXT NOT NULL, `createdByName` TEXT NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_returns_tenantId` ON `returns` (`tenantId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_returns_tenantId_saleId` ON `returns` (`tenantId`, `saleId`)")
    }
}

// ---------- v1.7.0 expenses + held bills ----------

@Entity(tableName = "expenses", indices = [Index(value = ["tenantId"]), Index(value = ["tenantId", "expenseDateMillis"])])
data class ExpenseEntity(
    @PrimaryKey val id: String, val tenantId: String, val category: String,
    val amount: Double, val method: String, val note: String,
    val expenseDateMillis: Long, val createdAtMillis: Long,
    val createdByUid: String, val createdByName: String
) {
    fun toDomain() = com.vexora.app.core.model.Expense(
        id, tenantId, category, amount, method, note, expenseDateMillis,
        createdAtMillis, createdByUid, createdByName
    )
    companion object {
        fun from(e: com.vexora.app.core.model.Expense) = ExpenseEntity(
            e.id, e.tenantId, e.category, e.amount, e.method, e.note,
            e.expenseDateMillis, e.createdAtMillis, e.createdByUid, e.createdByName
        )
    }
}

@Entity(tableName = "held_bills", indices = [Index(value = ["tenantId"])])
data class HeldBillEntity(
    @PrimaryKey val id: String, val tenantId: String, val label: String,
    val customerId: String, val customerName: String, val linesJson: String,
    val discount: Double, val taxApplied: Boolean, val priceType: String,
    val createdAtMillis: Long, val createdByName: String
) {
    companion object
}

/** v6 -> v7: barcode/wholesale/favourite, loyalty, split payment, expenses, held bills. */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `inventory_items` ADD COLUMN `barcode` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `inventory_items` ADD COLUMN `wholesalePrice` REAL NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `inventory_items` ADD COLUMN `favourite` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `tenants` ADD COLUMN `loyaltyEnabled` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `tenants` ADD COLUMN `loyaltyPointsPer100` REAL NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `tenants` ADD COLUMN `loyaltyPointValue` REAL NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `customers` ADD COLUMN `loyaltyPoints` REAL NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `sales` ADD COLUMN `paymentsJson` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `sales` ADD COLUMN `priceType` TEXT NOT NULL DEFAULT 'Retail'")
        db.execSQL("ALTER TABLE `sales` ADD COLUMN `loyaltyEarned` REAL NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `sales` ADD COLUMN `loyaltyRedeemed` REAL NOT NULL DEFAULT 0")
        db.execSQL("CREATE TABLE IF NOT EXISTS `expenses` (`id` TEXT NOT NULL, `tenantId` TEXT NOT NULL, `category` TEXT NOT NULL, `amount` REAL NOT NULL, `method` TEXT NOT NULL, `note` TEXT NOT NULL, `expenseDateMillis` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL, `createdByUid` TEXT NOT NULL, `createdByName` TEXT NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_tenantId` ON `expenses` (`tenantId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_tenantId_expenseDateMillis` ON `expenses` (`tenantId`, `expenseDateMillis`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `held_bills` (`id` TEXT NOT NULL, `tenantId` TEXT NOT NULL, `label` TEXT NOT NULL, `customerId` TEXT NOT NULL, `customerName` TEXT NOT NULL, `linesJson` TEXT NOT NULL, `discount` REAL NOT NULL, `taxApplied` INTEGER NOT NULL, `priceType` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, `createdByName` TEXT NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_held_bills_tenantId` ON `held_bills` (`tenantId`)")
    }
}
