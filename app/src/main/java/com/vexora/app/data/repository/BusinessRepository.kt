package com.vexora.app.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.vexora.app.core.model.BusinessLogic
import com.vexora.app.core.model.Customer
import com.vexora.app.core.model.CustomerPayment
import com.vexora.app.core.model.Expense
import com.vexora.app.core.model.HeldBill
import com.vexora.app.core.model.PaymentSplit
import com.vexora.app.core.model.InviteStatus
import com.vexora.app.core.model.Sale
import com.vexora.app.core.model.SaleLine
import com.vexora.app.core.model.Purchase
import com.vexora.app.core.model.ReturnCondition
import com.vexora.app.core.model.ReturnReason
import com.vexora.app.core.model.ReturnType
import com.vexora.app.core.model.SaleReturn
import com.vexora.app.core.model.SaleStatus
import com.vexora.app.core.model.Supplier
import com.vexora.app.core.model.SupplierPayment
import com.vexora.app.core.model.Session
import com.vexora.app.core.model.StaffInvite
import com.vexora.app.core.model.TaxLogic
import com.vexora.app.core.model.Tenant
import com.vexora.app.core.model.UserProfile
import com.vexora.app.core.model.UserRole
import com.vexora.app.data.local.CounterEntity
import com.vexora.app.data.local.CustomerEntity
import com.vexora.app.data.local.ExpenseEntity
import com.vexora.app.data.local.HeldBillEntity
import com.vexora.app.data.local.PaymentEntity
import com.vexora.app.data.local.PurchaseEntity
import com.vexora.app.data.local.ReturnEntity
import com.vexora.app.data.local.SaleEntity
import com.vexora.app.data.local.SupplierEntity
import com.vexora.app.data.local.SupplierPaymentEntity
import com.vexora.app.data.local.TenantEntity
import com.vexora.app.data.local.UserEntity
import com.vexora.app.data.local.VexoraDatabase
import java.util.UUID
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

/**
 * Customers, sales/POS, payments, staff and settings data.
 * Cloud: Firestore tenants/{tenantId}/customers|sales|payments|invites|users,
 * every document carries tenantId (security rules enforce it).
 * Preview: tenant-scoped Room tables. Sales run in a transaction in both
 * modes: invoice counter + stock decrement + customer due move together.
 */
class BusinessRepository(context: Context) {

    private val appContext = context.applicationContext
    private val db = VexoraDatabase.get(appContext)
    private val dao = db.dao()

    private val firebaseConfigured: Boolean
        get() = FirebaseApp.getApps(appContext).isNotEmpty()

    private fun useCloud(session: Session) = !session.isPreview && firebaseConfigured
    private val firestore get() = FirebaseFirestore.getInstance()
    private fun tenantRef(tenantId: String) =
        firestore.collection("tenants").document(tenantId)
    private fun col(tenantId: String, name: String) = tenantRef(tenantId).collection(name)

    private fun newId(prefix: String) =
        prefix + UUID.randomUUID().toString().replace("-", "").take(20)

    // ---------------- Customers ----------------
    fun observeCustomers(session: Session): Flow<List<Customer>> {
        val tenantId = session.tenant.id
        if (!useCloud(session)) {
            return dao.customersFlow(tenantId).map { rows -> rows.map { it.toDomain() } }
        }
        return callbackFlow {
            val reg = col(tenantId, "customers").addSnapshotListener { snap, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                trySend(snap?.documents.orEmpty().mapNotNull { it.toCustomer(tenantId) }
                    .sortedBy { it.name.lowercase() })
            }
            awaitClose { reg.remove() }
        }
    }

    suspend fun saveCustomer(session: Session, customer: Customer): Customer {
        val now = System.currentTimeMillis()
        val isNew = customer.id.isBlank()
        val toSave = customer.copy(
            id = customer.id.ifBlank { newId("cust_") },
            tenantId = session.tenant.id,
            name = customer.name.trim(), phone = customer.phone.trim(),
            email = customer.email.trim(), address = customer.address.trim(),
            city = customer.city.trim(), state = customer.state.trim(),
            taxId = customer.taxId.trim(), notes = customer.notes.trim(),
            // New customer starts at opening balance; edits keep stored balance
            // (opening-balance edits adjust balance by the difference).
            balance = if (isNew) customer.openingBalance else customer.balance,
            createdAtMillis = if (customer.createdAtMillis > 0) customer.createdAtMillis else now,
            updatedAtMillis = now,
            createdByUid = customer.createdByUid.ifBlank { session.profile.uid }
        )
        if (useCloud(session)) {
            col(session.tenant.id, "customers").document(toSave.id)
                .set(toSave.toMap()).await()
        } else dao.upsertCustomer(CustomerEntity.from(toSave))
        return toSave
    }

    suspend fun deleteCustomer(session: Session, customerId: String) {
        if (useCloud(session)) {
            col(session.tenant.id, "customers").document(customerId).delete().await()
        } else dao.deleteCustomer(customerId, session.tenant.id)
    }

    // ---------------- Payments ----------------
    fun observePayments(session: Session): Flow<List<CustomerPayment>> {
        val tenantId = session.tenant.id
        if (!useCloud(session)) {
            return dao.paymentsFlow(tenantId).map { rows -> rows.map { it.toDomain() } }
        }
        return callbackFlow {
            val reg = col(tenantId, "payments").addSnapshotListener { snap, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                trySend(snap?.documents.orEmpty().mapNotNull { it.toPayment(tenantId) }
                    .sortedByDescending { it.createdAtMillis })
            }
            awaitClose { reg.remove() }
        }
    }

    /** Records a payment and reduces the customer's due, atomically. */
    suspend fun recordPayment(
        session: Session, customer: Customer, amount: Double, method: String, note: String
    ): CustomerPayment {
        require(amount > 0) { "Payment amount must be more than 0." }
        val now = System.currentTimeMillis()
        val payment = CustomerPayment(
            id = newId("pay_"), tenantId = session.tenant.id,
            customerId = customer.id, customerName = customer.name,
            amount = amount, method = method, note = note.trim(),
            createdAtMillis = now, createdByUid = session.profile.uid
        )
        val tenantId = session.tenant.id
        if (useCloud(session)) {
            val custRef = col(tenantId, "customers").document(customer.id)
            val payRef = col(tenantId, "payments").document(payment.id)
            firestore.runTransaction { tx ->
                val snap = tx.get(custRef)
                val balance = (snap.get("balance") as? Number)?.toDouble() ?: customer.balance
                tx.set(payRef, payment.toMap())
                tx.update(custRef, mapOf<String, Any>(
                    "balance" to balance - amount, "updatedAtMillis" to now,
                    "tenantId" to tenantId
                ))
                null
            }.await()
        } else {
            db.withTransaction {
                val row = dao.customer(customer.id, tenantId)
                    ?: throw IllegalStateException("Customer not found.")
                dao.upsertPayment(PaymentEntity.from(payment))
                dao.upsertCustomer(row.copy(balance = row.balance - amount, updatedAtMillis = now))
            }
        }
        return payment
    }

    // ---------------- Sales ----------------
    fun observeSales(session: Session): Flow<List<Sale>> {
        val tenantId = session.tenant.id
        if (!useCloud(session)) {
            return dao.salesFlow(tenantId).map { rows -> rows.map { it.toDomain() } }
        }
        return callbackFlow {
            val reg = col(tenantId, "sales").addSnapshotListener { snap, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                trySend(snap?.documents.orEmpty().mapNotNull { it.toSale(tenantId) }
                    .sortedByDescending { it.createdAtMillis })
            }
            awaitClose { reg.remove() }
        }
    }

    /**
     * Saves a sale: sequential invoice number, stock decrement and customer
     * due all in one transaction. Throws with a friendly message when stock
     * is insufficient.
     */
    suspend fun createSale(
        session: Session,
        customer: Customer?,
        lines: List<SaleLine>,
        discount: Double,
        taxApplied: Boolean,
        paidAmount: Double,
        paymentMethod: String,
        payments: List<PaymentSplit> = emptyList(),
        priceType: String = "Retail",
        loyaltyRedeemPoints: Double = 0.0
    ): Sale {
        val cleanPayments = payments.filter { it.amount > 0 }
        if (cleanPayments.isNotEmpty()) {
            BusinessLogic.validateSplit(cleanPayments, paidAmount)
                ?.let { throw IllegalStateException(it) }
        }
        // Loyalty redeem acts as extra discount (capped by balance/bill).
        val redeemValue = if (customer != null && session.tenant.loyaltyEnabled)
            BusinessLogic.loyaltyRedeemValue(
                loyaltyRedeemPoints, customer.loyaltyPoints,
                session.tenant.loyaltyPointValue, Double.MAX_VALUE
            ) else 0.0
        val effectiveDiscount = discount + redeemValue
        // No tax number on the company = plain bills, whatever the toggle says.
        val applyTax = taxApplied && session.tenant.hasTaxNumber
        val totals = BusinessLogic.saleTotals(lines, effectiveDiscount, applyTax)
        val split = TaxLogic.indiaSplit(
            totals.taxAmount, session.tenant.country,
            session.tenant.state, customer?.state.orEmpty()
        )
        val due = BusinessLogic.dueAmount(totals.total, paidAmount)
        val now = System.currentTimeMillis()
        val tenantId = session.tenant.id
        val base = Sale(
            id = newId("sale_"), tenantId = tenantId, invoiceNumber = "",
            customerId = customer?.id.orEmpty(),
            customerName = customer?.name ?: "Walk-in customer",
            lines = totals.lines, subtotal = totals.subtotal, discount = totals.discount,
            taxPercent = 0.0, taxAmount = totals.taxAmount,
            taxApplied = applyTax,
            taxName = if (applyTax) TaxLogic.taxName(session.tenant.country) else "",
            companyTaxId = if (applyTax) session.tenant.taxId else "",
            customerTaxId = if (applyTax) customer?.taxId.orEmpty() else "",
            cgstAmount = split.cgst, sgstAmount = split.sgst, igstAmount = split.igst,
            total = totals.total,
            paidAmount = paidAmount, dueAmount = due,
            paymentMethod = cleanPayments.maxByOrNull { it.amount }?.method ?: paymentMethod,
            payments = cleanPayments,
            priceType = priceType,
            loyaltyEarned = if (customer != null) BusinessLogic.loyaltyEarned(
                totals.total, session.tenant.loyaltyEnabled,
                session.tenant.loyaltyPointsPer100
            ) else 0.0,
            loyaltyRedeemed = if (redeemValue > 0 &&
                session.tenant.loyaltyPointValue > 0
            ) redeemValue / session.tenant.loyaltyPointValue else 0.0,
            createdAtMillis = now, createdByUid = session.profile.uid,
            createdByName = session.profile.name
        )
        if (useCloud(session)) {
            val counterRef = col(tenantId, "meta").document("counters")
            val saleRef = col(tenantId, "sales").document(base.id)
            val itemRefs = lines.map { it.itemId }.distinct()
                .associateWith { col(tenantId, "inventory").document(it) }
            val custRef = customer?.let { col(tenantId, "customers").document(it.id) }
            return firestore.runTransaction { tx ->
                val counterSnap = tx.get(counterRef)
                val seq = ((counterSnap.get("invoiceSeq") as? Number)?.toLong() ?: 0L) + 1
                val stock = itemRefs.mapValues { (_, ref) ->
                    (tx.get(ref).get("quantity") as? Number)?.toDouble() ?: 0.0
                }
                BusinessLogic.validateSale(lines, totals.total, paidAmount, customer != null, stock)
                    ?.let { throw IllegalStateException(it) }
                val custSnap = custRef?.let { tx.get(it) }
                val custBalance = custSnap?.let {
                    (it.get("balance") as? Number)?.toDouble() ?: customer!!.balance
                }
                val custPoints = custSnap?.let {
                    (it.get("loyaltyPoints") as? Number)?.toDouble()
                        ?: customer!!.loyaltyPoints
                }
                val sale = base.copy(invoiceNumber = BusinessLogic.invoiceNumber(seq))
                tx.set(counterRef, mapOf<String, Any>(
                    "tenantId" to tenantId, "invoiceSeq" to seq,
                    "purchaseSeq" to ((counterSnap.get("purchaseSeq") as? Number)?.toLong() ?: 0L),
                    "returnSeq" to ((counterSnap.get("returnSeq") as? Number)?.toLong() ?: 0L),
                    "updatedAtMillis" to now
                ))
                lines.groupBy { it.itemId }.forEach { (itemId, ls) ->
                    tx.update(itemRefs.getValue(itemId), mapOf<String, Any>(
                        "quantity" to (stock.getValue(itemId) - ls.sumOf { it.quantity }),
                        "updatedAtMillis" to now, "tenantId" to tenantId
                    ))
                }
                if (custRef != null && (due > 0 || sale.loyaltyEarned > 0 ||
                        sale.loyaltyRedeemed > 0)) {
                    tx.update(custRef, mapOf<String, Any>(
                        "balance" to (custBalance ?: 0.0) + due,
                        "loyaltyPoints" to ((custPoints ?: 0.0) +
                            sale.loyaltyEarned - sale.loyaltyRedeemed).coerceAtLeast(0.0),
                        "updatedAtMillis" to now, "tenantId" to tenantId
                    ))
                }
                tx.set(saleRef, sale.toMap())
                sale
            }.await()
        }
        return db.withTransaction {
            val seq = (dao.counter(tenantId)?.invoiceSeq ?: 0L) + 1
            val stock = lines.map { it.itemId }.distinct().associateWith { itemId ->
                dao.inventoryItem(itemId, tenantId)?.quantity ?: 0.0
            }
            BusinessLogic.validateSale(lines, totals.total, paidAmount, customer != null, stock)
                ?.let { throw IllegalStateException(it) }
            val sale = base.copy(invoiceNumber = BusinessLogic.invoiceNumber(seq))
            dao.upsertCounter((dao.counter(tenantId) ?: CounterEntity(tenantId, 0)).copy(invoiceSeq = seq))
            lines.groupBy { it.itemId }.forEach { (itemId, ls) ->
                val row = dao.inventoryItem(itemId, tenantId)!!
                dao.upsertInventoryItem(row.copy(
                    quantity = row.quantity - ls.sumOf { it.quantity },
                    updatedAtMillis = now
                ))
            }
            if (customer != null && (due > 0 || sale.loyaltyEarned > 0 ||
                    sale.loyaltyRedeemed > 0)) {
                val row = dao.customer(customer.id, tenantId)
                    ?: throw IllegalStateException("Customer not found.")
                dao.upsertCustomer(row.copy(
                    balance = row.balance + due,
                    loyaltyPoints = (row.loyaltyPoints + sale.loyaltyEarned -
                        sale.loyaltyRedeemed).coerceAtLeast(0.0),
                    updatedAtMillis = now
                ))
            }
            dao.upsertSale(SaleEntity.from(sale))
            sale
        }
    }

    /** Voids a sale: restores stock and reverses customer due, keeps the record. */
    suspend fun voidSale(session: Session, sale: Sale) {
        if (sale.isVoid) throw IllegalStateException("This sale is already void.")
        val now = System.currentTimeMillis()
        val tenantId = session.tenant.id
        if (useCloud(session)) {
            val saleRef = col(tenantId, "sales").document(sale.id)
            val itemRefs = sale.lines.map { it.itemId }.distinct()
                .associateWith { col(tenantId, "inventory").document(it) }
            val custRef = sale.customerId.takeIf { it.isNotBlank() }
                ?.let { col(tenantId, "customers").document(it) }
            firestore.runTransaction { tx ->
                val snap = tx.get(saleRef)
                if (snap.getString("status") == SaleStatus.VOID.name) {
                    throw IllegalStateException("This sale is already void.")
                }
                val stock = itemRefs.mapValues { (_, ref) ->
                    (tx.get(ref).get("quantity") as? Number)?.toDouble()
                }
                val custBalance = custRef?.let {
                    (tx.get(it).get("balance") as? Number)?.toDouble()
                }
                sale.lines.groupBy { it.itemId }.forEach { (itemId, ls) ->
                    val current = stock[itemId]
                    if (current != null) {
                        tx.update(itemRefs.getValue(itemId), mapOf<String, Any>(
                            "quantity" to current + ls.sumOf { it.quantity },
                            "updatedAtMillis" to now, "tenantId" to tenantId
                        ))
                    }
                }
                if (custRef != null && custBalance != null && sale.dueAmount > 0) {
                    tx.update(custRef, mapOf<String, Any>(
                        "balance" to custBalance - sale.dueAmount,
                        "updatedAtMillis" to now, "tenantId" to tenantId
                    ))
                }
                tx.update(saleRef, mapOf<String, Any>(
                    "status" to SaleStatus.VOID.name, "voidedAtMillis" to now,
                    "voidedByUid" to session.profile.uid, "tenantId" to tenantId
                ))
                null
            }.await()
        } else {
            db.withTransaction {
                val row = dao.sale(sale.id, tenantId)
                    ?: throw IllegalStateException("Sale not found.")
                if (row.status == SaleStatus.VOID.name) {
                    throw IllegalStateException("This sale is already void.")
                }
                sale.lines.groupBy { it.itemId }.forEach { (itemId, ls) ->
                    dao.inventoryItem(itemId, tenantId)?.let { item ->
                        dao.upsertInventoryItem(item.copy(
                            quantity = item.quantity + ls.sumOf { it.quantity },
                            updatedAtMillis = now
                        ))
                    }
                }
                if (sale.customerId.isNotBlank() && sale.dueAmount > 0) {
                    dao.customer(sale.customerId, tenantId)?.let { cust ->
                        dao.upsertCustomer(cust.copy(
                            balance = cust.balance - sale.dueAmount, updatedAtMillis = now
                        ))
                    }
                }
                dao.upsertSale(row.copy(
                    status = SaleStatus.VOID.name, voidedAtMillis = now,
                    voidedByUid = session.profile.uid
                ))
            }
        }
    }

    // ---------------- Suppliers (v1.6.0) ----------------
    fun observeSuppliers(session: Session): Flow<List<Supplier>> {
        val tenantId = session.tenant.id
        if (!useCloud(session)) {
            return dao.suppliersFlow(tenantId).map { rows -> rows.map { it.toDomain() } }
        }
        return callbackFlow {
            val reg = col(tenantId, "suppliers").addSnapshotListener { snap, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                trySend(snap?.documents.orEmpty().mapNotNull { it.toSupplier(tenantId) }
                    .sortedBy { it.name.lowercase() })
            }
            awaitClose { reg.remove() }
        }
    }

    suspend fun saveSupplier(session: Session, supplier: Supplier): Supplier {
        val now = System.currentTimeMillis()
        val isNew = supplier.id.isBlank()
        val toSave = supplier.copy(
            id = supplier.id.ifBlank { newId("sup_") },
            tenantId = session.tenant.id,
            name = supplier.name.trim(), phone = supplier.phone.trim(),
            email = supplier.email.trim(), address = supplier.address.trim(),
            taxId = supplier.taxId.trim(), notes = supplier.notes.trim(),
            balance = if (isNew) supplier.openingBalance else supplier.balance,
            createdAtMillis = if (supplier.createdAtMillis > 0) supplier.createdAtMillis else now,
            updatedAtMillis = now,
            createdByUid = supplier.createdByUid.ifBlank { session.profile.uid }
        )
        if (useCloud(session)) {
            col(session.tenant.id, "suppliers").document(toSave.id)
                .set(toSave.toMap()).await()
        } else dao.upsertSupplier(SupplierEntity.from(toSave))
        return toSave
    }

    suspend fun deleteSupplier(session: Session, supplierId: String) {
        if (useCloud(session)) {
            col(session.tenant.id, "suppliers").document(supplierId).delete().await()
        } else dao.deleteSupplier(supplierId, session.tenant.id)
    }

    fun observeSupplierPayments(session: Session): Flow<List<SupplierPayment>> {
        val tenantId = session.tenant.id
        if (!useCloud(session)) {
            return dao.supplierPaymentsFlow(tenantId).map { rows -> rows.map { it.toDomain() } }
        }
        return callbackFlow {
            val reg = col(tenantId, "supplierPayments").addSnapshotListener { snap, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                trySend(snap?.documents.orEmpty().mapNotNull { it.toSupplierPayment(tenantId) }
                    .sortedByDescending { it.createdAtMillis })
            }
            awaitClose { reg.remove() }
        }
    }

    /** Records a payment to a supplier and reduces the payable, atomically. */
    suspend fun recordSupplierPayment(
        session: Session, supplier: Supplier, amount: Double, method: String, note: String
    ): SupplierPayment {
        require(amount > 0) { "Payment amount must be more than 0." }
        val now = System.currentTimeMillis()
        val payment = SupplierPayment(
            id = newId("spay_"), tenantId = session.tenant.id,
            supplierId = supplier.id, supplierName = supplier.name,
            amount = amount, method = method, note = note.trim(),
            createdAtMillis = now, createdByUid = session.profile.uid
        )
        val tenantId = session.tenant.id
        if (useCloud(session)) {
            val supRef = col(tenantId, "suppliers").document(supplier.id)
            val payRef = col(tenantId, "supplierPayments").document(payment.id)
            firestore.runTransaction { tx ->
                val snap = tx.get(supRef)
                val balance = (snap.get("balance") as? Number)?.toDouble() ?: supplier.balance
                tx.set(payRef, payment.toMap())
                tx.update(supRef, mapOf<String, Any>(
                    "balance" to balance - amount, "updatedAtMillis" to now,
                    "tenantId" to tenantId
                ))
                null
            }.await()
        } else {
            db.withTransaction {
                val row = dao.supplier(supplier.id, tenantId)
                    ?: throw IllegalStateException("Supplier not found.")
                dao.upsertSupplierPayment(SupplierPaymentEntity.from(payment))
                dao.upsertSupplier(row.copy(balance = row.balance - amount, updatedAtMillis = now))
            }
        }
        return payment
    }

    // ---------------- Purchases (v1.6.0) ----------------
    fun observePurchases(session: Session): Flow<List<Purchase>> {
        val tenantId = session.tenant.id
        if (!useCloud(session)) {
            return dao.purchasesFlow(tenantId).map { rows -> rows.map { it.toDomain() } }
        }
        return callbackFlow {
            val reg = col(tenantId, "purchases").addSnapshotListener { snap, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                trySend(snap?.documents.orEmpty().mapNotNull { it.toPurchase(tenantId) }
                    .sortedByDescending { it.createdAtMillis })
            }
            awaitClose { reg.remove() }
        }
    }

    /**
     * Saves a purchase: PUR number, stock increase, item cost price update
     * to the latest purchase price and supplier payable all in one
     * transaction.
     */
    suspend fun createPurchase(
        session: Session,
        supplier: Supplier,
        lines: List<SaleLine>,
        discount: Double,
        taxApplied: Boolean,
        paidAmount: Double,
        paymentMethod: String
    ): Purchase {
        val applyTax = taxApplied && session.tenant.hasTaxNumber
        val totals = BusinessLogic.saleTotals(lines, discount, applyTax)
        BusinessLogic.validatePurchase(lines, totals.total, paidAmount, true)
            ?.let { throw IllegalStateException(it) }
        val split = TaxLogic.indiaSplit(
            totals.taxAmount, session.tenant.country, session.tenant.state, ""
        )
        val due = BusinessLogic.dueAmount(totals.total, paidAmount)
        val now = System.currentTimeMillis()
        val tenantId = session.tenant.id
        val base = Purchase(
            id = newId("pur_"), tenantId = tenantId, purchaseNumber = "",
            supplierId = supplier.id, supplierName = supplier.name,
            lines = totals.lines, subtotal = totals.subtotal, discount = totals.discount,
            taxAmount = totals.taxAmount, taxApplied = applyTax,
            taxName = if (applyTax) TaxLogic.taxName(session.tenant.country) else "",
            companyTaxId = if (applyTax) session.tenant.taxId else "",
            supplierTaxId = if (applyTax) supplier.taxId else "",
            cgstAmount = split.cgst, sgstAmount = split.sgst, igstAmount = split.igst,
            total = totals.total, paidAmount = paidAmount, dueAmount = due,
            paymentMethod = paymentMethod,
            createdAtMillis = now, createdByUid = session.profile.uid,
            createdByName = session.profile.name
        )
        // Latest cost price per item (last line wins for repeats).
        val costByItem = lines.associate { it.itemId to it.price }
        if (useCloud(session)) {
            val counterRef = col(tenantId, "meta").document("counters")
            val purRef = col(tenantId, "purchases").document(base.id)
            val itemRefs = lines.map { it.itemId }.distinct()
                .associateWith { col(tenantId, "inventory").document(it) }
            val supRef = col(tenantId, "suppliers").document(supplier.id)
            return firestore.runTransaction { tx ->
                val counterSnap = tx.get(counterRef)
                val seq = ((counterSnap.get("purchaseSeq") as? Number)?.toLong() ?: 0L) + 1
                val stock = itemRefs.mapValues { (_, ref) ->
                    (tx.get(ref).get("quantity") as? Number)?.toDouble() ?: 0.0
                }
                val supBalance =
                    (tx.get(supRef).get("balance") as? Number)?.toDouble() ?: supplier.balance
                val purchase = base.copy(purchaseNumber = BusinessLogic.purchaseNumber(seq))
                tx.set(counterRef, mapOf<String, Any>(
                    "tenantId" to tenantId,
                    "invoiceSeq" to ((counterSnap.get("invoiceSeq") as? Number)?.toLong() ?: 0L),
                    "purchaseSeq" to seq,
                    "returnSeq" to ((counterSnap.get("returnSeq") as? Number)?.toLong() ?: 0L),
                    "updatedAtMillis" to now
                ))
                lines.groupBy { it.itemId }.forEach { (itemId, ls) ->
                    tx.update(itemRefs.getValue(itemId), mapOf<String, Any>(
                        "quantity" to (stock.getValue(itemId) + ls.sumOf { it.quantity }),
                        "costPrice" to costByItem.getValue(itemId),
                        "updatedAtMillis" to now, "tenantId" to tenantId
                    ))
                }
                if (due > 0) {
                    tx.update(supRef, mapOf<String, Any>(
                        "balance" to supBalance + due,
                        "updatedAtMillis" to now, "tenantId" to tenantId
                    ))
                }
                tx.set(purRef, purchase.toMap())
                purchase
            }.await()
        }
        return db.withTransaction {
            val counter = dao.counter(tenantId) ?: CounterEntity(tenantId, 0)
            val seq = counter.purchaseSeq + 1
            val purchase = base.copy(purchaseNumber = BusinessLogic.purchaseNumber(seq))
            dao.upsertCounter(counter.copy(purchaseSeq = seq))
            lines.groupBy { it.itemId }.forEach { (itemId, ls) ->
                val row = dao.inventoryItem(itemId, tenantId)
                    ?: throw IllegalStateException("Item not found.")
                dao.upsertInventoryItem(row.copy(
                    quantity = row.quantity + ls.sumOf { it.quantity },
                    costPrice = costByItem.getValue(itemId),
                    updatedAtMillis = now
                ))
            }
            if (due > 0) {
                val row = dao.supplier(supplier.id, tenantId)
                    ?: throw IllegalStateException("Supplier not found.")
                dao.upsertSupplier(row.copy(balance = row.balance + due, updatedAtMillis = now))
            }
            dao.upsertPurchase(PurchaseEntity.from(purchase))
            purchase
        }
    }

    /**
     * Voids a purchase: removes its stock and reverses the supplier
     * payable. Blocked when stock is no longer available (already sold).
     */
    suspend fun voidPurchase(session: Session, purchase: Purchase) {
        if (purchase.isVoid) throw IllegalStateException("This purchase is already void.")
        val now = System.currentTimeMillis()
        val tenantId = session.tenant.id
        if (useCloud(session)) {
            val purRef = col(tenantId, "purchases").document(purchase.id)
            val itemRefs = purchase.lines.map { it.itemId }.distinct()
                .associateWith { col(tenantId, "inventory").document(it) }
            val supRef = col(tenantId, "suppliers").document(purchase.supplierId)
            firestore.runTransaction { tx ->
                val snap = tx.get(purRef)
                if (snap.getString("status") == SaleStatus.VOID.name) {
                    throw IllegalStateException("This purchase is already void.")
                }
                val stock = itemRefs.mapValues { (_, ref) ->
                    (tx.get(ref).get("quantity") as? Number)?.toDouble() ?: 0.0
                }
                val blocker = BusinessLogic.purchaseVoidBlocker(purchase, stock)
                if (blocker != null) {
                    throw IllegalStateException(
                        "Cannot void: stock of $blocker is already sold or used."
                    )
                }
                val supBalance = (tx.get(supRef).get("balance") as? Number)?.toDouble()
                purchase.lines.groupBy { it.itemId }.forEach { (itemId, ls) ->
                    tx.update(itemRefs.getValue(itemId), mapOf<String, Any>(
                        "quantity" to (stock.getValue(itemId) - ls.sumOf { it.quantity }),
                        "updatedAtMillis" to now, "tenantId" to tenantId
                    ))
                }
                if (supBalance != null && purchase.dueAmount > 0) {
                    tx.update(supRef, mapOf<String, Any>(
                        "balance" to supBalance - purchase.dueAmount,
                        "updatedAtMillis" to now, "tenantId" to tenantId
                    ))
                }
                tx.update(purRef, mapOf<String, Any>(
                    "status" to SaleStatus.VOID.name, "voidedAtMillis" to now,
                    "voidedByUid" to session.profile.uid, "tenantId" to tenantId
                ))
                null
            }.await()
        } else {
            db.withTransaction {
                val row = dao.purchase(purchase.id, tenantId)
                    ?: throw IllegalStateException("Purchase not found.")
                if (row.status == SaleStatus.VOID.name) {
                    throw IllegalStateException("This purchase is already void.")
                }
                val stock = purchase.lines.map { it.itemId }.distinct().associateWith {
                    dao.inventoryItem(it, tenantId)?.quantity ?: 0.0
                }
                val blocker = BusinessLogic.purchaseVoidBlocker(purchase, stock)
                if (blocker != null) {
                    throw IllegalStateException(
                        "Cannot void: stock of $blocker is already sold or used."
                    )
                }
                purchase.lines.groupBy { it.itemId }.forEach { (itemId, ls) ->
                    dao.inventoryItem(itemId, tenantId)?.let { item ->
                        dao.upsertInventoryItem(item.copy(
                            quantity = item.quantity - ls.sumOf { it.quantity },
                            updatedAtMillis = now
                        ))
                    }
                }
                if (purchase.dueAmount > 0) {
                    dao.supplier(purchase.supplierId, tenantId)?.let { sup ->
                        dao.upsertSupplier(sup.copy(
                            balance = sup.balance - purchase.dueAmount, updatedAtMillis = now
                        ))
                    }
                }
                dao.upsertPurchase(row.copy(
                    status = SaleStatus.VOID.name, voidedAtMillis = now,
                    voidedByUid = session.profile.uid
                ))
            }
        }
    }

    // ---------------- Sales returns / replacement (v1.6.0) ----------------
    fun observeReturns(session: Session): Flow<List<SaleReturn>> {
        val tenantId = session.tenant.id
        if (!useCloud(session)) {
            return dao.returnsFlow(tenantId).map { rows -> rows.map { it.toDomain() } }
        }
        return callbackFlow {
            val reg = col(tenantId, "returns").addSnapshotListener { snap, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                trySend(snap?.documents.orEmpty().mapNotNull { it.toSaleReturn(tenantId) }
                    .sortedByDescending { it.createdAtMillis })
            }
            awaitClose { reg.remove() }
        }
    }

    /**
     * Saves a return/replacement: RET number, stock deltas, customer due
     * adjustment (refund reduces due first, extra difference on a credit
     * customer adds to due) and the return record in one transaction.
     * Existing returns are re-read inside the transaction where possible
     * via [existingReturns] for the returnable-qty guard.
     */
    suspend fun createReturn(
        session: Session,
        sale: Sale,
        type: ReturnType,
        reason: ReturnReason,
        condition: ReturnCondition,
        returnedLines: List<SaleLine>,
        replacementLines: List<SaleLine>,
        existingReturns: List<SaleReturn>
    ): SaleReturn {
        val cleanReturned = returnedLines.filter { it.quantity > 0 }
        val cleanReplacement = replacementLines.filter { it.quantity > 0 }
        val math = BusinessLogic.returnMath(sale, type, condition, cleanReturned, cleanReplacement)
        val now = System.currentTimeMillis()
        val tenantId = session.tenant.id
        val base = SaleReturn(
            id = newId("ret_"), tenantId = tenantId, returnNumber = "",
            saleId = sale.id, invoiceNumber = sale.invoiceNumber,
            customerId = sale.customerId, customerName = sale.customerName,
            type = type, reason = reason, condition = condition,
            lines = cleanReturned,
            replacementLines = when (type) {
                ReturnType.REFUND -> emptyList()
                ReturnType.REPLACEMENT -> cleanReturned
                ReturnType.EXCHANGE -> cleanReplacement
            },
            returnValue = math.returnValue,
            replacementValue = math.replacementValue,
            differenceAmount = math.differenceAmount,
            dueReduction = math.dueReduction,
            cashRefund = math.cashRefund,
            createdAtMillis = now, createdByUid = session.profile.uid,
            createdByName = session.profile.name
        )
        // Customer balance change: refund reduces due; extra difference on
        // a known customer is added to their due (walk-in pays at counter).
        val balanceDelta = when {
            math.differenceAmount < 0 -> -math.dueReduction
            math.differenceAmount > 0 && sale.customerId.isNotBlank() -> math.differenceAmount
            else -> 0.0
        }
        if (useCloud(session)) {
            val counterRef = col(tenantId, "meta").document("counters")
            val retRef = col(tenantId, "returns").document(base.id)
            val itemRefs = math.stockDeltaByItem.keys
                .associateWith { col(tenantId, "inventory").document(it) }
            val custRef = sale.customerId.takeIf { it.isNotBlank() }
                ?.let { col(tenantId, "customers").document(it) }
            return firestore.runTransaction { tx ->
                val counterSnap = tx.get(counterRef)
                val seq = ((counterSnap.get("returnSeq") as? Number)?.toLong() ?: 0L) + 1
                val stock = itemRefs.mapValues { (_, ref) ->
                    (tx.get(ref).get("quantity") as? Number)?.toDouble() ?: 0.0
                }
                BusinessLogic.validateReturn(
                    sale, type, cleanReturned, cleanReplacement,
                    existingReturns, stock, condition
                )?.let { throw IllegalStateException(it) }
                val custBalance = custRef?.let {
                    (tx.get(it).get("balance") as? Number)?.toDouble()
                }
                val saleReturn = base.copy(returnNumber = BusinessLogic.returnNumber(seq))
                tx.set(counterRef, mapOf<String, Any>(
                    "tenantId" to tenantId,
                    "invoiceSeq" to ((counterSnap.get("invoiceSeq") as? Number)?.toLong() ?: 0L),
                    "purchaseSeq" to ((counterSnap.get("purchaseSeq") as? Number)?.toLong() ?: 0L),
                    "returnSeq" to seq, "updatedAtMillis" to now
                ))
                math.stockDeltaByItem.forEach { (itemId, delta) ->
                    if (delta != 0.0) {
                        tx.update(itemRefs.getValue(itemId), mapOf<String, Any>(
                            "quantity" to (stock.getValue(itemId) + delta),
                            "updatedAtMillis" to now, "tenantId" to tenantId
                        ))
                    }
                }
                if (custRef != null && custBalance != null && balanceDelta != 0.0) {
                    tx.update(custRef, mapOf<String, Any>(
                        "balance" to custBalance + balanceDelta,
                        "updatedAtMillis" to now, "tenantId" to tenantId
                    ))
                }
                tx.set(retRef, saleReturn.toMap())
                saleReturn
            }.await()
        }
        return db.withTransaction {
            val stock = math.stockDeltaByItem.keys.associateWith {
                dao.inventoryItem(it, tenantId)?.quantity ?: 0.0
            }
            BusinessLogic.validateReturn(
                sale, type, cleanReturned, cleanReplacement,
                existingReturns, stock, condition
            )?.let { throw IllegalStateException(it) }
            val counter = dao.counter(tenantId) ?: CounterEntity(tenantId, 0)
            val seq = counter.returnSeq + 1
            val saleReturn = base.copy(returnNumber = BusinessLogic.returnNumber(seq))
            dao.upsertCounter(counter.copy(returnSeq = seq))
            math.stockDeltaByItem.forEach { (itemId, delta) ->
                if (delta != 0.0) {
                    dao.inventoryItem(itemId, tenantId)?.let { item ->
                        dao.upsertInventoryItem(item.copy(
                            quantity = item.quantity + delta, updatedAtMillis = now
                        ))
                    }
                }
            }
            if (sale.customerId.isNotBlank() && balanceDelta != 0.0) {
                dao.customer(sale.customerId, tenantId)?.let { cust ->
                    dao.upsertCustomer(cust.copy(
                        balance = cust.balance + balanceDelta, updatedAtMillis = now
                    ))
                }
            }
            dao.upsertReturn(ReturnEntity.from(saleReturn))
            saleReturn
        }
    }

    // ---------------- Staff & invites ----------------
    fun observeMembers(session: Session): Flow<List<UserProfile>> {
        val tenantId = session.tenant.id
        if (!useCloud(session)) {
            return dao.usersFlow(tenantId).map { rows -> rows.map { it.toDomain() } }
        }
        return callbackFlow {
            val reg = col(tenantId, "users").addSnapshotListener { snap, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                trySend(snap?.documents.orEmpty().mapNotNull { it.toProfile(tenantId) }
                    .sortedByDescending { it.role.level })
            }
            awaitClose { reg.remove() }
        }
    }

    fun observeInvites(session: Session): Flow<List<StaffInvite>> {
        val tenantId = session.tenant.id
        if (!useCloud(session)) {
            return dao.invitesFlow(tenantId).map { rows -> rows.map { it.toDomain() } }
        }
        return callbackFlow {
            val reg = col(tenantId, "invites").addSnapshotListener { snap, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                trySend(snap?.documents.orEmpty().mapNotNull { it.toInvite(tenantId) }
                    .sortedByDescending { it.createdAtMillis })
            }
            awaitClose { reg.remove() }
        }
    }

    /**
     * Creates an invite. In cloud mode also writes a top-level lookup doc
     * inviteLookup/{email} so the invited person can claim it on login
     * (rules only let that exact email read it).
     */
    suspend fun createInvite(
        session: Session, name: String, email: String, role: UserRole
    ): StaffInvite {
        val invite = StaffInvite(
            id = newId("inv_"), tenantId = session.tenant.id,
            name = name.trim(), email = email.trim().lowercase(), role = role,
            invitedByUid = session.profile.uid, invitedByName = session.profile.name,
            companyName = session.tenant.name, createdAtMillis = System.currentTimeMillis()
        )
        if (useCloud(session)) {
            val batch = firestore.batch()
            batch.set(col(session.tenant.id, "invites").document(invite.id), invite.toMap())
            batch.set(
                firestore.collection("inviteLookup").document(invite.email),
                invite.toMap() + ("inviteId" to invite.id)
            )
            batch.commit().await()
        } else {
            dao.upsertInvite(com.vexora.app.data.local.InviteEntity.from(invite))
        }
        return invite
    }

    suspend fun cancelInvite(session: Session, invite: StaffInvite) {
        if (useCloud(session)) {
            val batch = firestore.batch()
            batch.update(
                col(session.tenant.id, "invites").document(invite.id),
                mapOf<String, Any>("status" to InviteStatus.CANCELLED.name, "tenantId" to session.tenant.id)
            )
            batch.delete(firestore.collection("inviteLookup").document(invite.email.lowercase()))
            batch.commit().await()
        } else dao.deleteInvite(invite.id, session.tenant.id)
    }

    suspend fun updateMember(session: Session, member: UserProfile) {
        if (useCloud(session)) {
            val batch = firestore.batch()
            val data = mapOf<String, Any>(
                "uid" to member.uid, "tenantId" to session.tenant.id,
                "name" to member.name, "email" to member.email,
                "role" to member.role.name, "active" to member.active
            )
            batch.set(col(session.tenant.id, "users").document(member.uid), data)
            batch.set(firestore.collection("users").document(member.uid), data)
            batch.commit().await()
        } else dao.upsertUser(UserEntity.from(member))
    }

    suspend fun removeMember(session: Session, member: UserProfile) {
        if (useCloud(session)) {
            val batch = firestore.batch()
            batch.delete(col(session.tenant.id, "users").document(member.uid))
            batch.delete(firestore.collection("users").document(member.uid))
            batch.commit().await()
        } else dao.deleteUser(member.uid, session.tenant.id)
    }

    // ---------------- Settings ----------------
    suspend fun updateCompany(session: Session, tenant: Tenant): Tenant {
        val updated = tenant.copy(
            id = session.tenant.id, ownerUid = session.tenant.ownerUid,
            // Tax toggle off: no Tax ID stored, default rate forced to 0.
            taxId = if (tenant.hasTaxNumber) tenant.taxId.trim() else "",
            defaultTaxRate = if (tenant.hasTaxNumber)
                tenant.defaultTaxRate.coerceIn(0.0, 100.0) else 0.0
        )
        if (useCloud(session)) {
            tenantRef(session.tenant.id).update(
                mapOf<String, Any>(
                    "name" to updated.name, "businessType" to updated.businessType.name,
                    "email" to updated.email, "phone" to updated.phone,
                    "country" to updated.country, "state" to updated.state,
                    "district" to updated.district, "city" to updated.city,
                    "hasTaxNumber" to updated.hasTaxNumber, "taxId" to updated.taxId,
                    "defaultTaxRate" to updated.defaultTaxRate,
                    "loyaltyEnabled" to updated.loyaltyEnabled,
                    "loyaltyPointsPer100" to updated.loyaltyPointsPer100,
                    "loyaltyPointValue" to updated.loyaltyPointValue
                )
            ).await()
        }
        dao.upsertTenant(TenantEntity.from(updated))
        return updated
    }

    // ---------------- Expenses (v1.7.0) ----------------
    fun observeExpenses(session: Session): Flow<List<Expense>> {
        val tenantId = session.tenant.id
        if (!useCloud(session)) {
            return dao.expensesFlow(tenantId).map { rows -> rows.map { it.toDomain() } }
        }
        return callbackFlow {
            val reg = col(tenantId, "expenses").addSnapshotListener { snap, error ->
                if (error != null) { close(error); return@addSnapshotListener }
                trySend(snap?.documents.orEmpty().mapNotNull { it.toExpense(tenantId) }
                    .sortedByDescending { it.expenseDateMillis })
            }
            awaitClose { reg.remove() }
        }
    }

    suspend fun saveExpense(session: Session, expense: Expense): Expense {
        require(expense.amount > 0) { "Expense amount must be more than 0." }
        val now = System.currentTimeMillis()
        val toSave = expense.copy(
            id = expense.id.ifBlank { newId("exp_") },
            tenantId = session.tenant.id,
            category = expense.category.trim().ifBlank { "Other" },
            note = expense.note.trim(),
            expenseDateMillis = if (expense.expenseDateMillis > 0)
                expense.expenseDateMillis else now,
            createdAtMillis = if (expense.createdAtMillis > 0)
                expense.createdAtMillis else now,
            createdByUid = expense.createdByUid.ifBlank { session.profile.uid },
            createdByName = expense.createdByName.ifBlank { session.profile.name }
        )
        if (useCloud(session)) {
            col(session.tenant.id, "expenses").document(toSave.id)
                .set(toSave.toMap()).await()
        } else dao.upsertExpense(ExpenseEntity.from(toSave))
        return toSave
    }

    suspend fun deleteExpense(session: Session, expenseId: String) {
        if (useCloud(session)) {
            col(session.tenant.id, "expenses").document(expenseId).delete().await()
        } else dao.deleteExpense(expenseId, session.tenant.id)
    }

    // ---------------- Held bills (v1.7.0, local per tenant) ----------------
    fun observeHeldBills(session: Session): Flow<List<HeldBill>> =
        dao.heldBillsFlow(session.tenant.id).map { rows ->
            rows.map { it.toDomain() }
        }

    suspend fun holdBill(session: Session, bill: HeldBill): HeldBill {
        val toSave = bill.copy(
            id = bill.id.ifBlank { newId("hold_") },
            tenantId = session.tenant.id,
            createdAtMillis = if (bill.createdAtMillis > 0)
                bill.createdAtMillis else System.currentTimeMillis(),
            createdByName = bill.createdByName.ifBlank { session.profile.name }
        )
        dao.upsertHeldBill(HeldBillEntity.from(toSave))
        return toSave
    }

    suspend fun deleteHeldBill(session: Session, billId: String) =
        dao.deleteHeldBill(billId, session.tenant.id)

    /**
     * Delete my account (Play Store requirement). Owner: deletes tenant
     * business collections + tenant doc + membership pointers, then the
     * Firebase Auth user. Non-owner: removes membership + pointer, then
     * Auth user. May throw if Firebase needs recent login (reauth).
     */
    suspend fun deleteAccount(session: Session) {
        val tenantId = session.tenant.id
        val uid = session.profile.uid
        val isOwner = session.profile.role ==
            com.vexora.app.core.model.UserRole.OWNER_ADMIN
        if (useCloud(session)) {
            if (isOwner) {
                // Business data first, tenant doc next (needs membership),
                // membership docs last.
                val collections = listOf(
                    "inventory", "customers", "sales", "payments", "suppliers",
                    "supplierPayments", "purchases", "returns", "expenses",
                    "invites", "meta"
                )
                for (name in collections) {
                    val docs = col(tenantId, name).get().await().documents
                    docs.chunked(400).forEach { chunk ->
                        val batch = firestore.batch()
                        chunk.forEach { batch.delete(it.reference) }
                        batch.commit().await()
                    }
                }
                tenantRef(tenantId).delete().await()
                val memberDocs = col(tenantId, "users").get().await().documents
                memberDocs.chunked(400).forEach { chunk ->
                    val batch = firestore.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            } else {
                col(tenantId, "users").document(uid).delete().await()
            }
            firestore.collection("users").document(uid).delete().await()
            com.google.firebase.auth.FirebaseAuth.getInstance()
                .currentUser?.delete()?.await()
        }
        dao.clearSession()
        dao.deleteUser(uid, tenantId)
        if (isOwner) dao.deleteTenantRow(tenantId)
    }

    // ---------------- Mapping helpers ----------------
    private fun Customer.toMap(): Map<String, Any> = mapOf(
        "id" to id, "tenantId" to tenantId, "name" to name, "phone" to phone,
        "email" to email, "address" to address, "city" to city,
        "state" to state, "taxId" to taxId,
        "openingBalance" to openingBalance, "balance" to balance, "notes" to notes,
        "loyaltyPoints" to loyaltyPoints,
        "createdAtMillis" to createdAtMillis, "updatedAtMillis" to updatedAtMillis,
        "createdByUid" to createdByUid
    )

    private fun CustomerPayment.toMap(): Map<String, Any> = mapOf(
        "id" to id, "tenantId" to tenantId, "customerId" to customerId,
        "customerName" to customerName, "amount" to amount, "method" to method,
        "note" to note, "createdAtMillis" to createdAtMillis, "createdByUid" to createdByUid
    )

    private fun Sale.toMap(): Map<String, Any> = mapOf(
        "id" to id, "tenantId" to tenantId, "invoiceNumber" to invoiceNumber,
        "customerId" to customerId, "customerName" to customerName,
        "lines" to lines.map {
            mapOf<String, Any>(
                "itemId" to it.itemId, "itemName" to it.itemName, "unit" to it.unit,
                "quantity" to it.quantity, "price" to it.price,
                "taxRate" to it.taxRate, "taxAmount" to it.taxAmount
            )
        },
        "subtotal" to subtotal, "discount" to discount, "taxPercent" to taxPercent,
        "taxAmount" to taxAmount, "taxApplied" to taxApplied, "taxName" to taxName,
        "companyTaxId" to companyTaxId, "customerTaxId" to customerTaxId,
        "cgstAmount" to cgstAmount, "sgstAmount" to sgstAmount, "igstAmount" to igstAmount,
        "total" to total, "paidAmount" to paidAmount,
        "dueAmount" to dueAmount, "paymentMethod" to paymentMethod,
        "payments" to payments.map {
            mapOf<String, Any>("method" to it.method, "amount" to it.amount)
        },
        "priceType" to priceType,
        "loyaltyEarned" to loyaltyEarned, "loyaltyRedeemed" to loyaltyRedeemed,
        "status" to status.name, "createdAtMillis" to createdAtMillis,
        "createdByUid" to createdByUid, "createdByName" to createdByName,
        "voidedAtMillis" to voidedAtMillis, "voidedByUid" to voidedByUid
    )

    private fun Expense.toMap(): Map<String, Any> = mapOf(
        "id" to id, "tenantId" to tenantId, "category" to category,
        "amount" to amount, "method" to method, "note" to note,
        "expenseDateMillis" to expenseDateMillis,
        "createdAtMillis" to createdAtMillis,
        "createdByUid" to createdByUid, "createdByName" to createdByName
    )

    private fun DocumentSnapshot.toExpense(tenantId: String): Expense? =
        Expense(
            id = id, tenantId = getString("tenantId") ?: tenantId,
            category = getString("category").orEmpty().ifBlank { "Other" },
            amount = num("amount"),
            method = getString("method").orEmpty().ifBlank { "Cash" },
            note = getString("note").orEmpty(),
            expenseDateMillis = millis("expenseDateMillis"),
            createdAtMillis = millis("createdAtMillis"),
            createdByUid = getString("createdByUid").orEmpty(),
            createdByName = getString("createdByName").orEmpty()
        )

    private fun Supplier.toMap(): Map<String, Any> = mapOf(
        "id" to id, "tenantId" to tenantId, "name" to name, "phone" to phone,
        "email" to email, "address" to address, "taxId" to taxId,
        "openingBalance" to openingBalance, "balance" to balance, "notes" to notes,
        "createdAtMillis" to createdAtMillis, "updatedAtMillis" to updatedAtMillis,
        "createdByUid" to createdByUid
    )

    private fun SupplierPayment.toMap(): Map<String, Any> = mapOf(
        "id" to id, "tenantId" to tenantId, "supplierId" to supplierId,
        "supplierName" to supplierName, "amount" to amount, "method" to method,
        "note" to note, "createdAtMillis" to createdAtMillis, "createdByUid" to createdByUid
    )

    private fun linesToMaps(lines: List<SaleLine>): List<Map<String, Any>> = lines.map {
        mapOf<String, Any>(
            "itemId" to it.itemId, "itemName" to it.itemName, "unit" to it.unit,
            "quantity" to it.quantity, "price" to it.price,
            "taxRate" to it.taxRate, "taxAmount" to it.taxAmount
        )
    }

    private fun Purchase.toMap(): Map<String, Any> = mapOf(
        "id" to id, "tenantId" to tenantId, "purchaseNumber" to purchaseNumber,
        "supplierId" to supplierId, "supplierName" to supplierName,
        "lines" to linesToMaps(lines),
        "subtotal" to subtotal, "discount" to discount, "taxAmount" to taxAmount,
        "taxApplied" to taxApplied, "taxName" to taxName,
        "companyTaxId" to companyTaxId, "supplierTaxId" to supplierTaxId,
        "cgstAmount" to cgstAmount, "sgstAmount" to sgstAmount, "igstAmount" to igstAmount,
        "total" to total, "paidAmount" to paidAmount, "dueAmount" to dueAmount,
        "paymentMethod" to paymentMethod, "status" to status.name,
        "createdAtMillis" to createdAtMillis, "createdByUid" to createdByUid,
        "createdByName" to createdByName, "voidedAtMillis" to voidedAtMillis,
        "voidedByUid" to voidedByUid
    )

    private fun SaleReturn.toMap(): Map<String, Any> = mapOf(
        "id" to id, "tenantId" to tenantId, "returnNumber" to returnNumber,
        "saleId" to saleId, "invoiceNumber" to invoiceNumber,
        "customerId" to customerId, "customerName" to customerName,
        "type" to type.name, "reason" to reason.name, "condition" to condition.name,
        "lines" to linesToMaps(lines),
        "replacementLines" to linesToMaps(replacementLines),
        "returnValue" to returnValue, "replacementValue" to replacementValue,
        "differenceAmount" to differenceAmount, "dueReduction" to dueReduction,
        "cashRefund" to cashRefund, "createdAtMillis" to createdAtMillis,
        "createdByUid" to createdByUid, "createdByName" to createdByName
    )

    @Suppress("UNCHECKED_CAST")
    private fun DocumentSnapshot.linesFrom(field: String): List<SaleLine> {
        val raw = get(field) as? List<Map<String, Any?>> ?: return emptyList()
        return raw.map {
            SaleLine(
                itemId = it["itemId"] as? String ?: "",
                itemName = it["itemName"] as? String ?: "",
                unit = it["unit"] as? String ?: "pcs",
                quantity = (it["quantity"] as? Number)?.toDouble() ?: 0.0,
                price = (it["price"] as? Number)?.toDouble() ?: 0.0,
                taxRate = (it["taxRate"] as? Number)?.toDouble() ?: 0.0,
                taxAmount = (it["taxAmount"] as? Number)?.toDouble() ?: 0.0
            )
        }
    }

    private fun DocumentSnapshot.toSupplier(tenantId: String): Supplier? {
        val name = getString("name") ?: return null
        return Supplier(
            id = id, tenantId = getString("tenantId") ?: tenantId, name = name,
            phone = getString("phone").orEmpty(), email = getString("email").orEmpty(),
            address = getString("address").orEmpty(), taxId = getString("taxId").orEmpty(),
            openingBalance = num("openingBalance"), balance = num("balance"),
            notes = getString("notes").orEmpty(),
            createdAtMillis = millis("createdAtMillis"),
            updatedAtMillis = millis("updatedAtMillis"),
            createdByUid = getString("createdByUid").orEmpty()
        )
    }

    private fun DocumentSnapshot.toSupplierPayment(tenantId: String): SupplierPayment? =
        SupplierPayment(
            id = id, tenantId = getString("tenantId") ?: tenantId,
            supplierId = getString("supplierId").orEmpty(),
            supplierName = getString("supplierName").orEmpty(),
            amount = num("amount"), method = getString("method").orEmpty().ifBlank { "Cash" },
            note = getString("note").orEmpty(),
            createdAtMillis = millis("createdAtMillis"),
            createdByUid = getString("createdByUid").orEmpty()
        )

    private fun DocumentSnapshot.toPurchase(tenantId: String): Purchase? {
        val number = getString("purchaseNumber") ?: return null
        return Purchase(
            id = id, tenantId = getString("tenantId") ?: tenantId, purchaseNumber = number,
            supplierId = getString("supplierId").orEmpty(),
            supplierName = getString("supplierName").orEmpty(),
            lines = linesFrom("lines"),
            subtotal = num("subtotal"), discount = num("discount"),
            taxAmount = num("taxAmount"),
            taxApplied = getBoolean("taxApplied") ?: (num("taxAmount") > 0),
            taxName = getString("taxName").orEmpty(),
            companyTaxId = getString("companyTaxId").orEmpty(),
            supplierTaxId = getString("supplierTaxId").orEmpty(),
            cgstAmount = num("cgstAmount"), sgstAmount = num("sgstAmount"),
            igstAmount = num("igstAmount"),
            total = num("total"), paidAmount = num("paidAmount"),
            dueAmount = num("dueAmount"),
            paymentMethod = getString("paymentMethod").orEmpty().ifBlank { "Cash" },
            status = runCatching { SaleStatus.valueOf(getString("status") ?: "") }
                .getOrDefault(SaleStatus.COMPLETED),
            createdAtMillis = millis("createdAtMillis"),
            createdByUid = getString("createdByUid").orEmpty(),
            createdByName = getString("createdByName").orEmpty(),
            voidedAtMillis = millis("voidedAtMillis"),
            voidedByUid = getString("voidedByUid").orEmpty()
        )
    }

    private fun DocumentSnapshot.toSaleReturn(tenantId: String): SaleReturn? {
        val number = getString("returnNumber") ?: return null
        return SaleReturn(
            id = id, tenantId = getString("tenantId") ?: tenantId, returnNumber = number,
            saleId = getString("saleId").orEmpty(),
            invoiceNumber = getString("invoiceNumber").orEmpty(),
            customerId = getString("customerId").orEmpty(),
            customerName = getString("customerName").orEmpty(),
            type = runCatching { ReturnType.valueOf(getString("type") ?: "") }
                .getOrDefault(ReturnType.REPLACEMENT),
            reason = runCatching { ReturnReason.valueOf(getString("reason") ?: "") }
                .getOrDefault(ReturnReason.CUSTOMER_RETURN),
            condition = runCatching { ReturnCondition.valueOf(getString("condition") ?: "") }
                .getOrDefault(ReturnCondition.RESALEABLE),
            lines = linesFrom("lines"),
            replacementLines = linesFrom("replacementLines"),
            returnValue = num("returnValue"),
            replacementValue = num("replacementValue"),
            differenceAmount = num("differenceAmount"),
            dueReduction = num("dueReduction"), cashRefund = num("cashRefund"),
            createdAtMillis = millis("createdAtMillis"),
            createdByUid = getString("createdByUid").orEmpty(),
            createdByName = getString("createdByName").orEmpty()
        )
    }

    private fun StaffInvite.toMap(): Map<String, Any> = mapOf(
        "id" to id, "tenantId" to tenantId, "name" to name, "email" to email,
        "role" to role.name, "status" to status.name, "invitedByUid" to invitedByUid,
        "invitedByName" to invitedByName, "companyName" to companyName,
        "createdAtMillis" to createdAtMillis
    )

    private fun DocumentSnapshot.num(field: String): Double =
        (get(field) as? Number)?.toDouble() ?: 0.0
    private fun DocumentSnapshot.millis(field: String): Long =
        (get(field) as? Number)?.toLong() ?: 0L

    private fun DocumentSnapshot.toCustomer(tenantId: String): Customer? {
        val name = getString("name") ?: return null
        return Customer(
            id = id, tenantId = getString("tenantId") ?: tenantId, name = name,
            phone = getString("phone").orEmpty(), email = getString("email").orEmpty(),
            address = getString("address").orEmpty(), city = getString("city").orEmpty(),
            state = getString("state").orEmpty(), taxId = getString("taxId").orEmpty(),
            openingBalance = num("openingBalance"), balance = num("balance"),
            notes = getString("notes").orEmpty(),
            loyaltyPoints = num("loyaltyPoints"),
            createdAtMillis = millis("createdAtMillis"),
            updatedAtMillis = millis("updatedAtMillis"),
            createdByUid = getString("createdByUid").orEmpty()
        )
    }

    private fun DocumentSnapshot.toPayment(tenantId: String): CustomerPayment? =
        CustomerPayment(
            id = id, tenantId = getString("tenantId") ?: tenantId,
            customerId = getString("customerId").orEmpty(),
            customerName = getString("customerName").orEmpty(),
            amount = num("amount"), method = getString("method").orEmpty().ifBlank { "Cash" },
            note = getString("note").orEmpty(),
            createdAtMillis = millis("createdAtMillis"),
            createdByUid = getString("createdByUid").orEmpty()
        )

    @Suppress("UNCHECKED_CAST")
    private fun DocumentSnapshot.toSale(tenantId: String): Sale? {
        val invoice = getString("invoiceNumber") ?: return null
        val rawLines = get("lines") as? List<Map<String, Any?>> ?: emptyList()
        return Sale(
            id = id, tenantId = getString("tenantId") ?: tenantId, invoiceNumber = invoice,
            customerId = getString("customerId").orEmpty(),
            customerName = getString("customerName").orEmpty().ifBlank { "Walk-in customer" },
            lines = rawLines.map {
                SaleLine(
                    itemId = it["itemId"] as? String ?: "",
                    itemName = it["itemName"] as? String ?: "",
                    unit = it["unit"] as? String ?: "pcs",
                    quantity = (it["quantity"] as? Number)?.toDouble() ?: 0.0,
                    price = (it["price"] as? Number)?.toDouble() ?: 0.0,
                    taxRate = (it["taxRate"] as? Number)?.toDouble() ?: 0.0,
                    taxAmount = (it["taxAmount"] as? Number)?.toDouble() ?: 0.0
                )
            },
            subtotal = num("subtotal"), discount = num("discount"),
            taxPercent = num("taxPercent"), taxAmount = num("taxAmount"),
            taxApplied = getBoolean("taxApplied") ?: (num("taxAmount") > 0),
            taxName = getString("taxName").orEmpty(),
            companyTaxId = getString("companyTaxId").orEmpty(),
            customerTaxId = getString("customerTaxId").orEmpty(),
            cgstAmount = num("cgstAmount"), sgstAmount = num("sgstAmount"),
            igstAmount = num("igstAmount"),
            total = num("total"), paidAmount = num("paidAmount"),
            dueAmount = num("dueAmount"),
            paymentMethod = getString("paymentMethod").orEmpty().ifBlank { "Cash" },
            payments = (get("payments") as? List<Map<String, Any?>>).orEmpty().map {
                PaymentSplit(
                    it["method"] as? String ?: "Cash",
                    (it["amount"] as? Number)?.toDouble() ?: 0.0
                )
            },
            priceType = getString("priceType").orEmpty().ifBlank { "Retail" },
            loyaltyEarned = num("loyaltyEarned"),
            loyaltyRedeemed = num("loyaltyRedeemed"),
            status = runCatching { SaleStatus.valueOf(getString("status") ?: "") }
                .getOrDefault(SaleStatus.COMPLETED),
            createdAtMillis = millis("createdAtMillis"),
            createdByUid = getString("createdByUid").orEmpty(),
            createdByName = getString("createdByName").orEmpty(),
            voidedAtMillis = millis("voidedAtMillis"),
            voidedByUid = getString("voidedByUid").orEmpty()
        )
    }

    private fun DocumentSnapshot.toProfile(tenantId: String): UserProfile? {
        val uid = getString("uid") ?: id
        return UserProfile(
            uid = uid, tenantId = getString("tenantId") ?: tenantId,
            name = getString("name").orEmpty(), email = getString("email").orEmpty(),
            role = UserRole.fromName(getString("role")),
            active = getBoolean("active") ?: true
        )
    }

    private fun DocumentSnapshot.toInvite(tenantId: String): StaffInvite? {
        val email = getString("email") ?: return null
        return StaffInvite(
            id = id, tenantId = getString("tenantId") ?: tenantId,
            name = getString("name").orEmpty(), email = email,
            role = UserRole.fromName(getString("role")),
            status = runCatching { InviteStatus.valueOf(getString("status") ?: "") }
                .getOrDefault(InviteStatus.PENDING),
            invitedByUid = getString("invitedByUid").orEmpty(),
            invitedByName = getString("invitedByName").orEmpty(),
            companyName = getString("companyName").orEmpty(),
            createdAtMillis = millis("createdAtMillis")
        )
    }
}

// Sale <-> Room entity (lines stored as JSON in preview mode).
fun SaleEntity.toDomain(): Sale {
    val arr = runCatching { JSONArray(linesJson) }.getOrNull() ?: JSONArray()
    val lines = (0 until arr.length()).map { i ->
        val o = arr.optJSONObject(i) ?: JSONObject()
        SaleLine(
            itemId = o.optString("itemId"), itemName = o.optString("itemName"),
            unit = o.optString("unit", "pcs"), quantity = o.optDouble("quantity", 0.0),
            price = o.optDouble("price", 0.0),
            taxRate = o.optDouble("taxRate", 0.0), taxAmount = o.optDouble("taxAmount", 0.0)
        )
    }
    return Sale(
        id = id, tenantId = tenantId, invoiceNumber = invoiceNumber,
        customerId = customerId, customerName = customerName, lines = lines,
        subtotal = subtotal, discount = discount, taxPercent = taxPercent,
        taxAmount = taxAmount, taxApplied = taxApplied, taxName = taxName,
        companyTaxId = companyTaxId, customerTaxId = customerTaxId,
        cgstAmount = cgstAmount, sgstAmount = sgstAmount, igstAmount = igstAmount,
        total = total, paidAmount = paidAmount, dueAmount = dueAmount,
        paymentMethod = paymentMethod,
        payments = paymentsFromJson(paymentsJson), priceType = priceType,
        loyaltyEarned = loyaltyEarned, loyaltyRedeemed = loyaltyRedeemed,
        status = runCatching { SaleStatus.valueOf(status) }
            .getOrDefault(SaleStatus.COMPLETED),
        createdAtMillis = createdAtMillis, createdByUid = createdByUid,
        createdByName = createdByName, voidedAtMillis = voidedAtMillis,
        voidedByUid = voidedByUid
    )
}

fun SaleEntity.Companion.from(sale: Sale): SaleEntity {
    val arr = JSONArray()
    sale.lines.forEach { line ->
        arr.put(JSONObject().apply {
            put("itemId", line.itemId); put("itemName", line.itemName)
            put("unit", line.unit); put("quantity", line.quantity); put("price", line.price)
            put("taxRate", line.taxRate); put("taxAmount", line.taxAmount)
        })
    }
    return SaleEntity(
        id = sale.id, tenantId = sale.tenantId, invoiceNumber = sale.invoiceNumber,
        customerId = sale.customerId, customerName = sale.customerName,
        linesJson = arr.toString(), subtotal = sale.subtotal, discount = sale.discount,
        taxPercent = sale.taxPercent, taxAmount = sale.taxAmount,
        taxApplied = sale.taxApplied, taxName = sale.taxName,
        companyTaxId = sale.companyTaxId, customerTaxId = sale.customerTaxId,
        cgstAmount = sale.cgstAmount, sgstAmount = sale.sgstAmount,
        igstAmount = sale.igstAmount, total = sale.total, paidAmount = sale.paidAmount,
        dueAmount = sale.dueAmount, paymentMethod = sale.paymentMethod,
        paymentsJson = paymentsToJson(sale.payments), priceType = sale.priceType,
        loyaltyEarned = sale.loyaltyEarned, loyaltyRedeemed = sale.loyaltyRedeemed,
        status = sale.status.name, createdAtMillis = sale.createdAtMillis,
        createdByUid = sale.createdByUid, createdByName = sale.createdByName,
        voidedAtMillis = sale.voidedAtMillis, voidedByUid = sale.voidedByUid
    )
}

// Purchase / Return <-> Room entity (lines stored as JSON in preview mode).
private fun linesToJson(lines: List<SaleLine>): String {
    val arr = JSONArray()
    lines.forEach { line ->
        arr.put(JSONObject().apply {
            put("itemId", line.itemId); put("itemName", line.itemName)
            put("unit", line.unit); put("quantity", line.quantity); put("price", line.price)
            put("taxRate", line.taxRate); put("taxAmount", line.taxAmount)
        })
    }
    return arr.toString()
}

private fun linesFromJson(json: String): List<SaleLine> {
    val arr = runCatching { JSONArray(json) }.getOrNull() ?: JSONArray()
    return (0 until arr.length()).map { i ->
        val o = arr.optJSONObject(i) ?: JSONObject()
        SaleLine(
            itemId = o.optString("itemId"), itemName = o.optString("itemName"),
            unit = o.optString("unit", "pcs"), quantity = o.optDouble("quantity", 0.0),
            price = o.optDouble("price", 0.0),
            taxRate = o.optDouble("taxRate", 0.0), taxAmount = o.optDouble("taxAmount", 0.0)
        )
    }
}

fun PurchaseEntity.toDomain(): Purchase = Purchase(
    id = id, tenantId = tenantId, purchaseNumber = purchaseNumber,
    supplierId = supplierId, supplierName = supplierName, lines = linesFromJson(linesJson),
    subtotal = subtotal, discount = discount, taxAmount = taxAmount,
    taxApplied = taxApplied, taxName = taxName,
    companyTaxId = companyTaxId, supplierTaxId = supplierTaxId,
    cgstAmount = cgstAmount, sgstAmount = sgstAmount, igstAmount = igstAmount,
    total = total, paidAmount = paidAmount, dueAmount = dueAmount,
    paymentMethod = paymentMethod,
    status = runCatching { SaleStatus.valueOf(status) }.getOrDefault(SaleStatus.COMPLETED),
    createdAtMillis = createdAtMillis, createdByUid = createdByUid,
    createdByName = createdByName, voidedAtMillis = voidedAtMillis,
    voidedByUid = voidedByUid
)

fun PurchaseEntity.Companion.from(purchase: Purchase): PurchaseEntity = PurchaseEntity(
    id = purchase.id, tenantId = purchase.tenantId,
    purchaseNumber = purchase.purchaseNumber,
    supplierId = purchase.supplierId, supplierName = purchase.supplierName,
    linesJson = linesToJson(purchase.lines),
    subtotal = purchase.subtotal, discount = purchase.discount,
    taxAmount = purchase.taxAmount, taxApplied = purchase.taxApplied,
    taxName = purchase.taxName, companyTaxId = purchase.companyTaxId,
    supplierTaxId = purchase.supplierTaxId,
    cgstAmount = purchase.cgstAmount, sgstAmount = purchase.sgstAmount,
    igstAmount = purchase.igstAmount, total = purchase.total,
    paidAmount = purchase.paidAmount, dueAmount = purchase.dueAmount,
    paymentMethod = purchase.paymentMethod, status = purchase.status.name,
    createdAtMillis = purchase.createdAtMillis, createdByUid = purchase.createdByUid,
    createdByName = purchase.createdByName, voidedAtMillis = purchase.voidedAtMillis,
    voidedByUid = purchase.voidedByUid
)

fun ReturnEntity.toDomain(): SaleReturn = SaleReturn(
    id = id, tenantId = tenantId, returnNumber = returnNumber,
    saleId = saleId, invoiceNumber = invoiceNumber,
    customerId = customerId, customerName = customerName,
    type = runCatching { ReturnType.valueOf(type) }.getOrDefault(ReturnType.REPLACEMENT),
    reason = runCatching { ReturnReason.valueOf(reason) }
        .getOrDefault(ReturnReason.CUSTOMER_RETURN),
    condition = runCatching { ReturnCondition.valueOf(condition) }
        .getOrDefault(ReturnCondition.RESALEABLE),
    lines = linesFromJson(linesJson),
    replacementLines = linesFromJson(replacementLinesJson),
    returnValue = returnValue, replacementValue = replacementValue,
    differenceAmount = differenceAmount, dueReduction = dueReduction,
    cashRefund = cashRefund, createdAtMillis = createdAtMillis,
    createdByUid = createdByUid, createdByName = createdByName
)

fun ReturnEntity.Companion.from(saleReturn: SaleReturn): ReturnEntity = ReturnEntity(
    id = saleReturn.id, tenantId = saleReturn.tenantId,
    returnNumber = saleReturn.returnNumber, saleId = saleReturn.saleId,
    invoiceNumber = saleReturn.invoiceNumber,
    customerId = saleReturn.customerId, customerName = saleReturn.customerName,
    type = saleReturn.type.name, reason = saleReturn.reason.name,
    condition = saleReturn.condition.name,
    linesJson = linesToJson(saleReturn.lines),
    replacementLinesJson = linesToJson(saleReturn.replacementLines),
    returnValue = saleReturn.returnValue,
    replacementValue = saleReturn.replacementValue,
    differenceAmount = saleReturn.differenceAmount,
    dueReduction = saleReturn.dueReduction, cashRefund = saleReturn.cashRefund,
    createdAtMillis = saleReturn.createdAtMillis,
    createdByUid = saleReturn.createdByUid, createdByName = saleReturn.createdByName
)


private fun paymentsToJson(payments: List<PaymentSplit>): String {
    val arr = JSONArray()
    payments.forEach {
        arr.put(JSONObject().apply {
            put("method", it.method); put("amount", it.amount)
        })
    }
    return arr.toString()
}

private fun paymentsFromJson(json: String): List<PaymentSplit> {
    if (json.isBlank()) return emptyList()
    val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
    return (0 until arr.length()).map { i ->
        val o = arr.optJSONObject(i) ?: JSONObject()
        PaymentSplit(o.optString("method", "Cash"), o.optDouble("amount", 0.0))
    }
}

fun HeldBillEntity.toDomain(): HeldBill = HeldBill(
    id = id, tenantId = tenantId, label = label, customerId = customerId,
    customerName = customerName, lines = linesFromJson(linesJson),
    discount = discount, taxApplied = taxApplied, priceType = priceType,
    createdAtMillis = createdAtMillis, createdByName = createdByName
)

fun HeldBillEntity.Companion.from(bill: HeldBill): HeldBillEntity = HeldBillEntity(
    id = bill.id, tenantId = bill.tenantId, label = bill.label,
    customerId = bill.customerId, customerName = bill.customerName,
    linesJson = linesToJson(bill.lines), discount = bill.discount,
    taxApplied = bill.taxApplied, priceType = bill.priceType,
    createdAtMillis = bill.createdAtMillis, createdByName = bill.createdByName
)
