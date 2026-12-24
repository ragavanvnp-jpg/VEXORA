package com.vexora.app.core.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Customers, sales, payments, staff invites and reports (v1.2.0). */

data class Customer(
    val id: String,
    val tenantId: String,
    val name: String,
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val city: String = "",
    /** Customer state (India CGST/SGST vs IGST split). */
    val state: String = "",
    /** Buyer tax registration number (TRN/GSTIN/Tax ID), optional. */
    val taxId: String = "",
    val openingBalance: Double = 0.0,
    /** Stored balance: opening + credit-sale dues - payments (voids reversed). */
    val balance: Double = 0.0,
    val notes: String = "",
    /** Loyalty points balance (v1.7.0). */
    val loyaltyPoints: Double = 0.0,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val createdByUid: String = ""
)

data class CustomerPayment(
    val id: String,
    val tenantId: String,
    val customerId: String,
    val customerName: String = "",
    val amount: Double,
    val method: String = "Cash",
    val note: String = "",
    val createdAtMillis: Long = 0L,
    val createdByUid: String = ""
)

data class SaleLine(
    val itemId: String,
    val itemName: String,
    val unit: String = "pcs",
    val quantity: Double,
    val price: Double,
    /** Tax % applied to this line (0 when tax is off for the bill). */
    val taxRate: Double = 0.0,
    /** Tax amount for this line after discount allocation. */
    val taxAmount: Double = 0.0
) {
    val lineTotal: Double get() = quantity * price
}

enum class SaleStatus { COMPLETED, VOID }

data class Sale(
    val id: String,
    val tenantId: String,
    val invoiceNumber: String,
    val customerId: String = "",          // blank = walk-in
    val customerName: String = "Walk-in customer",
    val lines: List<SaleLine> = emptyList(),
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    /** Legacy single manual tax % (pre-v1.4.0 sales). */
    val taxPercent: Double = 0.0,
    val taxAmount: Double = 0.0,
    /** False = plain bill, no tax applied (company/bill tax toggle off). */
    val taxApplied: Boolean = true,
    /** Tax name snapshot at billing time (VAT/GST/SST/Tax). */
    val taxName: String = "",
    val companyTaxId: String = "",
    val customerTaxId: String = "",
    /** India GST split (zero outside India). */
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val igstAmount: Double = 0.0,
    val total: Double = 0.0,
    val paidAmount: Double = 0.0,
    val dueAmount: Double = 0.0,
    val paymentMethod: String = "Cash",
    /** Split payment breakup (v1.7.0); empty = single paymentMethod. */
    val payments: List<PaymentSplit> = emptyList(),
    /** Retail or Wholesale price type used. */
    val priceType: String = "Retail",
    val loyaltyEarned: Double = 0.0,
    val loyaltyRedeemed: Double = 0.0,
    val status: SaleStatus = SaleStatus.COMPLETED,
    val createdAtMillis: Long = 0L,
    val createdByUid: String = "",
    val createdByName: String = "",
    val voidedAtMillis: Long = 0L,
    val voidedByUid: String = ""
) {
    val isVoid: Boolean get() = status == SaleStatus.VOID
    /** Effective payment breakup, falling back to the single method. */
    val paymentBreakup: List<PaymentSplit>
        get() = payments.filter { it.amount > 0 }.ifEmpty {
            if (paidAmount > 0) listOf(PaymentSplit(paymentMethod, paidAmount))
            else emptyList()
        }
}

data class PaymentSplit(val method: String, val amount: Double)

/** Business expense (v1.7.0): rent, salary, transport... */
data class Expense(
    val id: String,
    val tenantId: String,
    val category: String,
    val amount: Double,
    val method: String = "Cash",
    val note: String = "",
    val expenseDateMillis: Long = 0L,
    val createdAtMillis: Long = 0L,
    val createdByUid: String = "",
    val createdByName: String = ""
)

/** Held / parked POS bill (v1.7.0), stored locally per tenant. */
data class HeldBill(
    val id: String,
    val tenantId: String,
    val label: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val lines: List<SaleLine> = emptyList(),
    val discount: Double = 0.0,
    val taxApplied: Boolean = true,
    val priceType: String = "Retail",
    val createdAtMillis: Long = 0L,
    val createdByName: String = ""
) {
    val total: Double get() = BusinessLogic.saleTotals(lines, discount, taxApplied).total
}

/** Supplier we buy stock from (v1.6.0). Balance = amount we owe them. */
data class Supplier(
    val id: String,
    val tenantId: String,
    val name: String,
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    /** Supplier tax registration number (TRN/GSTIN/Tax ID), optional. */
    val taxId: String = "",
    val openingBalance: Double = 0.0,
    /** Stored payable: opening + purchase dues - payments (voids reversed). */
    val balance: Double = 0.0,
    val notes: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val createdByUid: String = ""
)

data class SupplierPayment(
    val id: String,
    val tenantId: String,
    val supplierId: String,
    val supplierName: String = "",
    val amount: Double,
    val method: String = "Cash",
    val note: String = "",
    val createdAtMillis: Long = 0L,
    val createdByUid: String = ""
)

/**
 * Stock bought from a supplier (v1.6.0). Lines reuse [SaleLine] with
 * price = purchase cost price. Saving increases stock, updates each item's
 * cost price to the latest purchase price and adds any due to the
 * supplier's payable.
 */
data class Purchase(
    val id: String,
    val tenantId: String,
    val purchaseNumber: String,
    val supplierId: String,
    val supplierName: String = "",
    val lines: List<SaleLine> = emptyList(),
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val taxAmount: Double = 0.0,
    val taxApplied: Boolean = true,
    val taxName: String = "",
    val companyTaxId: String = "",
    val supplierTaxId: String = "",
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val igstAmount: Double = 0.0,
    val total: Double = 0.0,
    val paidAmount: Double = 0.0,
    val dueAmount: Double = 0.0,
    val paymentMethod: String = "Cash",
    val status: SaleStatus = SaleStatus.COMPLETED,
    val createdAtMillis: Long = 0L,
    val createdByUid: String = "",
    val createdByName: String = "",
    val voidedAtMillis: Long = 0L,
    val voidedByUid: String = ""
) {
    val isVoid: Boolean get() = status == SaleStatus.VOID
}

enum class ReturnType { REPLACEMENT, REFUND, EXCHANGE }
enum class ReturnReason { EXPIRED, DAMAGED, CUSTOMER_RETURN, WRONG_ITEM }
enum class ReturnCondition { RESALEABLE, DAMAGED_EXPIRED }

/**
 * Sales return / replacement against an existing sale (v1.6.0), stored at
 * tenants/{id}/returns. [lines] = items coming back, [replacementLines] =
 * items going out again (same item for REPLACEMENT, chosen item for
 * EXCHANGE, empty for REFUND). Money: differenceAmount > 0 customer pays
 * extra, < 0 money back (dueReduction first, then cashRefund).
 */
data class SaleReturn(
    val id: String,
    val tenantId: String,
    val returnNumber: String,
    val saleId: String,
    val invoiceNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val type: ReturnType = ReturnType.REPLACEMENT,
    val reason: ReturnReason = ReturnReason.CUSTOMER_RETURN,
    val condition: ReturnCondition = ReturnCondition.RESALEABLE,
    val lines: List<SaleLine> = emptyList(),
    val replacementLines: List<SaleLine> = emptyList(),
    val returnValue: Double = 0.0,
    val replacementValue: Double = 0.0,
    val differenceAmount: Double = 0.0,
    val dueReduction: Double = 0.0,
    val cashRefund: Double = 0.0,
    val createdAtMillis: Long = 0L,
    val createdByUid: String = "",
    val createdByName: String = ""
)

enum class InviteStatus { PENDING, CLAIMED, CANCELLED }

data class StaffInvite(
    val id: String,
    val tenantId: String,
    val name: String = "",
    val email: String,
    val role: UserRole = UserRole.STAFF,
    val status: InviteStatus = InviteStatus.PENDING,
    val invitedByUid: String = "",
    val invitedByName: String = "",
    val companyName: String = "",
    val createdAtMillis: Long = 0L
)

/** Pure business rules - unit-tested, no Android/Firebase dependencies. */
object BusinessLogic {
    val PAYMENT_METHODS = listOf("Cash", "Card", "UPI", "Bank", "Credit")

    fun invoiceNumber(sequence: Long): String =
        "INV-" + sequence.toString().padStart(4, '0')

    data class SaleTotals(
        val subtotal: Double, val discount: Double,
        val taxAmount: Double, val total: Double,
        /** Lines with per-line taxAmount filled in. */
        val lines: List<SaleLine> = emptyList()
    )

    /**
     * Per-line tax (prices are tax-exclusive). Discount comes off first and
     * is allocated across lines in proportion to line value, then each
     * line's tax % applies to its discounted value. When [taxApplied] is
     * false the bill is plain: tax 0, line rates stored as 0.
     */
    fun saleTotals(
        lines: List<SaleLine>, discount: Double, taxApplied: Boolean = true
    ): SaleTotals {
        val subtotal = lines.sumOf { it.lineTotal }.coerceAtLeast(0.0)
        val disc = discount.coerceIn(0.0, subtotal)
        val taxableFactor = if (subtotal > 0) (subtotal - disc) / subtotal else 0.0
        val taxedLines = lines.map { line ->
            val rate = if (taxApplied) line.taxRate.coerceAtLeast(0.0) else 0.0
            line.copy(
                taxRate = rate,
                taxAmount = line.lineTotal * taxableFactor * rate / 100.0
            )
        }
        val tax = taxedLines.sumOf { it.taxAmount }
        return SaleTotals(subtotal, disc, tax, subtotal - disc + tax, taxedLines)
    }

    /** Legacy single-rate totals (pre-v1.4.0); discount before tax. */
    fun saleTotals(lines: List<SaleLine>, discount: Double, taxPercent: Double): SaleTotals =
        saleTotals(lines.map { it.copy(taxRate = taxPercent) }, discount, taxApplied = true)

    fun discountFromPercent(subtotal: Double, percent: Double): Double =
        (subtotal * percent.coerceIn(0.0, 100.0) / 100.0)

    fun dueAmount(total: Double, paid: Double): Double =
        (total - paid).coerceAtLeast(0.0)

    /** Returns an error message, or null when the sale can be saved. */
    fun validateSale(
        lines: List<SaleLine>, total: Double, paid: Double,
        hasCustomer: Boolean, stockByItemId: Map<String, Double>
    ): String? {
        if (lines.isEmpty()) return "Add at least one item to the bill."
        if (lines.any { it.quantity <= 0 }) return "Item quantity must be more than 0."
        if (lines.any { it.price < 0 }) return "Item price cannot be negative."
        if (paid < 0) return "Paid amount cannot be negative."
        if (paid > total + 0.001) return "Paid amount is more than the bill total."
        if (!hasCustomer && dueAmount(total, paid) > 0.001) {
            return "Walk-in customer must pay the full amount. Select a customer for credit."
        }
        val needed = lines.groupBy { it.itemId }
            .mapValues { (_, ls) -> ls.sumOf { it.quantity } }
        for ((itemId, qty) in needed) {
            val stock = stockByItemId[itemId] ?: 0.0
            if (qty > stock + 0.0001) {
                val name = lines.first { it.itemId == itemId }.itemName
                return "Not enough stock for $name: only ${InventoryLogic.formatQuantity(stock)} available."
            }
        }
        return null
    }

    fun filterCustomers(customers: List<Customer>, query: String): List<Customer> {
        val q = query.trim().lowercase()
        return customers.filter {
            q.isEmpty() || it.name.lowercase().contains(q) ||
                it.phone.lowercase().contains(q) || it.email.lowercase().contains(q) ||
                    it.taxId.lowercase().contains(q)
        }.sortedBy { it.name.lowercase() }
    }

    fun totalOutstanding(customers: List<Customer>): Double =
        customers.sumOf { it.balance.coerceAtLeast(0.0) }

    fun filterSales(sales: List<Sale>, query: String, dayStartMillis: Long?): List<Sale> {
        val q = query.trim().lowercase()
        return sales.filter {
            (dayStartMillis == null || it.createdAtMillis >= dayStartMillis) &&
                (q.isEmpty() || it.invoiceNumber.lowercase().contains(q) ||
                    it.customerName.lowercase().contains(q))
        }.sortedByDescending { it.createdAtMillis }
    }

    // ---- Staff role guards ----
    fun canChangeRole(
        actor: UserRole, actorUid: String, target: UserProfile, newRole: UserRole
    ): String? = when {
        !RolePermissions.has(actor, Permission.MANAGE_USERS) ->
            "You do not have permission to manage staff."
        target.uid == actorUid -> "You cannot change your own role."
        target.role == UserRole.OWNER_ADMIN -> "The Owner role cannot be changed."
        newRole == UserRole.OWNER_ADMIN -> "Owner role cannot be granted here."
        !RolePermissions.canGrant(actor, newRole) ->
            "You cannot grant a role above your own level."
        target.role.level > actor.level -> "You cannot change a higher role."
        else -> null
    }

    fun canRemoveMember(actor: UserRole, actorUid: String, target: UserProfile): String? = when {
        actor != UserRole.OWNER_ADMIN -> "Only the Owner can remove a member."
        target.uid == actorUid -> "You cannot remove yourself."
        target.role == UserRole.OWNER_ADMIN -> "The Owner cannot be removed."
        else -> null
    }

    fun canVoidSale(role: UserRole): Boolean =
        role == UserRole.OWNER_ADMIN || role == UserRole.ADMIN || role == UserRole.MANAGER

    // ---- Reports ----
    enum class ReportRange(val label: String) {
        TODAY("Today"), DAYS_7("7 days"), DAYS_30("30 days"), THIS_MONTH("This month")
    }

    fun rangeStartMillis(range: ReportRange, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val start: LocalDate = when (range) {
            ReportRange.TODAY -> today
            ReportRange.DAYS_7 -> today.minusDays(6)
            ReportRange.DAYS_30 -> today.minusDays(29)
            ReportRange.THIS_MONTH -> today.withDayOfMonth(1)
        }
        return start.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    fun dayStartMillis(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        rangeStartMillis(ReportRange.TODAY, nowMillis, zone)

    fun completedIn(sales: List<Sale>, fromMillis: Long): List<Sale> =
        sales.filter { !it.isVoid && it.createdAtMillis >= fromMillis }

    fun salesTotal(sales: List<Sale>, fromMillis: Long): Double =
        completedIn(sales, fromMillis).sumOf { it.total }

    /** Tax collected on completed (non-void) sales in the period. */
    fun taxCollected(sales: List<Sale>, fromMillis: Long): Double =
        completedIn(sales, fromMillis).sumOf { it.taxAmount }

    /** Last 7 calendar days, oldest first: (date, total). */
    fun last7Days(
        sales: List<Sale>, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()
    ): List<Pair<LocalDate, Double>> {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        return (6 downTo 0).map { back ->
            val date = today.minusDays(back.toLong())
            val total = sales.filter {
                !it.isVoid &&
                    Instant.ofEpochMilli(it.createdAtMillis).atZone(zone).toLocalDate() == date
            }.sumOf { it.total }
            date to total
        }
    }

    data class TopItem(val name: String, val quantity: Double, val revenue: Double)

    fun topItems(sales: List<Sale>, fromMillis: Long, limit: Int = 5): List<TopItem> {
        val byName = mutableMapOf<String, TopItem>()
        completedIn(sales, fromMillis).forEach { sale ->
            sale.lines.forEach { line ->
                val prev = byName[line.itemName]
                byName[line.itemName] = TopItem(
                    line.itemName,
                    (prev?.quantity ?: 0.0) + line.quantity,
                    (prev?.revenue ?: 0.0) + line.lineTotal
                )
            }
        }
        return byName.values.sortedByDescending { it.revenue }.take(limit)
    }

    fun paymentBreakdown(sales: List<Sale>, fromMillis: Long): List<Pair<String, Double>> =
        completedIn(sales, fromMillis)
            .flatMap { it.paymentBreakup }
            .groupBy { it.method.ifBlank { "Cash" } }
            .map { (method, list) -> method to list.sumOf { it.amount } }
            .sortedByDescending { it.second }

    // ---- v1.7.0: split payment, expenses, loyalty, day closing ----
    val EXPENSE_CATEGORIES = listOf(
        "Rent", "Salary", "Transport", "Electricity", "Water", "Internet",
        "Fuel", "Maintenance", "Marketing", "Other"
    )
    val SPLIT_METHODS = listOf("Cash", "Card", "UPI", "Bank")

    /** Error or null: split amounts must be >=0 and sum to paid. */
    fun validateSplit(payments: List<PaymentSplit>, paid: Double): String? {
        if (payments.any { it.amount < 0 }) return "Split amount cannot be negative."
        val sum = payments.sumOf { it.amount }
        if (kotlin.math.abs(sum - paid) > 0.01) {
            return "Split payment total must match the paid amount."
        }
        return null
    }

    fun expensesTotal(expenses: List<Expense>, fromMillis: Long): Double =
        expenses.filter { it.expenseDateMillis >= fromMillis }.sumOf { it.amount }

    /** Profit for a period: sales - purchases - expenses (simple cash view). */
    fun profit(
        sales: List<Sale>, purchases: List<Purchase>,
        expenses: List<Expense>, fromMillis: Long
    ): Double = salesTotal(sales, fromMillis) -
        purchasesTotal(purchases, fromMillis) - expensesTotal(expenses, fromMillis)

    fun loyaltyEarned(total: Double, enabled: Boolean, pointsPer100: Double): Double =
        if (!enabled || total <= 0) 0.0
        else kotlin.math.floor(total / 100.0 * pointsPer100.coerceAtLeast(0.0))

    /** Money discount for redeeming points, capped by balance and bill. */
    fun loyaltyRedeemValue(
        pointsToRedeem: Double, balance: Double, pointValue: Double, billTotal: Double
    ): Double = (pointsToRedeem.coerceIn(0.0, balance.coerceAtLeast(0.0)) *
        pointValue.coerceAtLeast(0.0)).coerceAtMost(billTotal.coerceAtLeast(0.0))

    data class DayClosing(
        val billsCount: Int, val salesTotal: Double,
        val paymentBreakup: List<Pair<String, Double>>,
        val duesCreated: Double, val duesCollected: Double,
        val purchasesTotal: Double, val expensesTotal: Double,
        val returnsCount: Int, val refundsTotal: Double,
        val netCashExpected: Double
    )

    /** Z report for one day [dayStart, dayStart+1day). */
    fun dayClosing(
        sales: List<Sale>, purchases: List<Purchase>, expenses: List<Expense>,
        returns: List<SaleReturn>, payments: List<CustomerPayment>,
        dayStartMillis: Long
    ): DayClosing {
        val end = dayStartMillis + 86_400_000L
        fun inDay(t: Long) = t in dayStartMillis until end
        val daySales = sales.filter { !it.isVoid && inDay(it.createdAtMillis) }
        val breakup = daySales.flatMap { it.paymentBreakup }
            .groupBy { it.method }.map { (m, l) -> m to l.sumOf { it.amount } }
            .sortedByDescending { it.second }
        val cashIn = breakup.firstOrNull { it.first == "Cash" }?.second ?: 0.0
        val duesCollected = payments.filter { inDay(it.createdAtMillis) }
            .sumOf { it.amount }
        val cashDues = payments.filter {
            inDay(it.createdAtMillis) && it.method == "Cash"
        }.sumOf { it.amount }
        val dayExpenses = expenses.filter { inDay(it.expenseDateMillis) }
        val cashExpenses = dayExpenses.filter { it.method == "Cash" }
            .sumOf { it.amount }
        val dayReturns = returns.filter { inDay(it.createdAtMillis) }
        val refunds = dayReturns.sumOf { it.cashRefund }
        return DayClosing(
            billsCount = daySales.size,
            salesTotal = daySales.sumOf { it.total },
            paymentBreakup = breakup,
            duesCreated = daySales.sumOf { it.dueAmount },
            duesCollected = duesCollected,
            purchasesTotal = purchases.filter { !it.isVoid && inDay(it.createdAtMillis) }
                .sumOf { it.total },
            expensesTotal = dayExpenses.sumOf { it.amount },
            returnsCount = dayReturns.size,
            refundsTotal = refunds,
            netCashExpected = cashIn + cashDues - cashExpenses - refunds
        )
    }

    /** Find item by exact barcode (scan), else null. */
    fun findByBarcode(items: List<InventoryItem>, barcode: String): InventoryItem? {
        val code = barcode.trim()
        if (code.isEmpty()) return null
        return items.firstOrNull { it.barcode.trim() == code }
            ?: items.firstOrNull { it.sku.trim() == code }
    }

    /** Quick items: favourites first, then top sellers, max [limit]. */
    fun quickItems(
        items: List<InventoryItem>, sales: List<Sale>, limit: Int = 12
    ): List<InventoryItem> {
        val soldQty = sales.filter { !it.isVoid }.flatMap { it.lines }
            .groupBy { it.itemId }
            .mapValues { (_, ls) -> ls.sumOf { it.quantity } }
        return items.filter { it.quantity > 0 }
            .sortedWith(
                compareByDescending<InventoryItem> { it.favourite }
                    .thenByDescending { soldQty[it.id] ?: 0.0 }
                    .thenBy { it.name.lowercase() }
            ).take(limit)
    }

    // ---- Purchases & suppliers (v1.6.0) ----
    fun purchaseNumber(sequence: Long): String =
        "PUR-" + sequence.toString().padStart(4, '0')

    /** Returns an error message, or null when the purchase can be saved. */
    fun validatePurchase(
        lines: List<SaleLine>, total: Double, paid: Double, hasSupplier: Boolean
    ): String? {
        if (!hasSupplier) return "Select a supplier for this purchase."
        if (lines.isEmpty()) return "Add at least one item to the purchase."
        if (lines.any { it.quantity <= 0 }) return "Item quantity must be more than 0."
        if (lines.any { it.price < 0 }) return "Item cost price cannot be negative."
        if (paid < 0) return "Paid amount cannot be negative."
        if (paid > total + 0.001) return "Paid amount is more than the purchase total."
        return null
    }

    /**
     * Voiding a purchase removes its stock again, so it is blocked when any
     * item no longer has enough stock (already sold). Returns the blocking
     * item name, or null when the void is safe.
     */
    fun purchaseVoidBlocker(
        purchase: Purchase, stockByItemId: Map<String, Double>
    ): String? {
        val needed = purchase.lines.groupBy { it.itemId }
            .mapValues { (_, ls) -> ls.sumOf { it.quantity } }
        for ((itemId, qty) in needed) {
            val stock = stockByItemId[itemId] ?: 0.0
            if (qty > stock + 0.0001) {
                return purchase.lines.first { it.itemId == itemId }.itemName
            }
        }
        return null
    }

    fun filterSuppliers(suppliers: List<Supplier>, query: String): List<Supplier> {
        val q = query.trim().lowercase()
        return suppliers.filter {
            q.isEmpty() || it.name.lowercase().contains(q) ||
                it.phone.lowercase().contains(q) || it.email.lowercase().contains(q) ||
                it.taxId.lowercase().contains(q)
        }.sortedBy { it.name.lowercase() }
    }

    /** Total amount owed to all suppliers (payables). */
    fun totalPayable(suppliers: List<Supplier>): Double =
        suppliers.sumOf { it.balance.coerceAtLeast(0.0) }

    fun filterPurchases(
        purchases: List<Purchase>, query: String, dayStartMillis: Long?
    ): List<Purchase> {
        val q = query.trim().lowercase()
        return purchases.filter {
            (dayStartMillis == null || it.createdAtMillis >= dayStartMillis) &&
                (q.isEmpty() || it.purchaseNumber.lowercase().contains(q) ||
                    it.supplierName.lowercase().contains(q))
        }.sortedByDescending { it.createdAtMillis }
    }

    fun completedPurchasesIn(purchases: List<Purchase>, fromMillis: Long): List<Purchase> =
        purchases.filter { !it.isVoid && it.createdAtMillis >= fromMillis }

    fun purchasesTotal(purchases: List<Purchase>, fromMillis: Long): Double =
        completedPurchasesIn(purchases, fromMillis).sumOf { it.total }

    // ---- Sales returns / replacement (v1.6.0) ----
    fun returnNumber(sequence: Long): String =
        "RET-" + sequence.toString().padStart(4, '0')

    /** Qty already returned per item for a sale (all its return records). */
    fun returnedQtyByItem(returns: List<SaleReturn>, saleId: String): Map<String, Double> =
        returns.filter { it.saleId == saleId }
            .flatMap { it.lines }
            .groupBy { it.itemId }
            .mapValues { (_, ls) -> ls.sumOf { it.quantity } }

    /** Still-returnable qty per item: sold minus already returned. */
    fun returnableQty(sale: Sale, returns: List<SaleReturn>): Map<String, Double> {
        val returned = returnedQtyByItem(returns, sale.id)
        return sale.lines.groupBy { it.itemId }
            .mapValues { (itemId, ls) ->
                (ls.sumOf { it.quantity } - (returned[itemId] ?: 0.0)).coerceAtLeast(0.0)
            }
    }

    /**
     * Value of returned lines at what the customer actually paid: line
     * price, sale discount allocated proportionally, plus line tax.
     */
    fun returnLineValue(sale: Sale, lines: List<SaleLine>): Double {
        val factor = if (sale.subtotal > 0)
            (sale.subtotal - sale.discount).coerceAtLeast(0.0) / sale.subtotal else 1.0
        return lines.sumOf { it.lineTotal * factor * (1.0 + it.taxRate / 100.0) }
    }

    /** Value of replacement/exchange lines at sale price + tax. */
    fun replacementLineValue(lines: List<SaleLine>): Double =
        lines.sumOf { it.lineTotal * (1.0 + it.taxRate / 100.0) }

    data class ReturnMath(
        val returnValue: Double,
        val replacementValue: Double,
        /** >0 customer pays extra, <0 money back to customer. */
        val differenceAmount: Double,
        /** Part of a refund that reduces the sale/customer due. */
        val dueReduction: Double,
        /** Part of a refund paid back in cash. */
        val cashRefund: Double,
        /** Net stock change per item (+ back to stock, - out of stock). */
        val stockDeltaByItem: Map<String, Double>
    )

    /**
     * Full return math. Stock: resaleable returns go back (+), damaged/
     * expired do not; replacement/exchange items go out (-). Money back
     * first reduces any outstanding due on the sale, rest is cash refund.
     */
    fun returnMath(
        sale: Sale,
        type: ReturnType,
        condition: ReturnCondition,
        returnedLines: List<SaleLine>,
        replacementLines: List<SaleLine>
    ): ReturnMath {
        val returnValue = returnLineValue(sale, returnedLines)
        val replacementValue = when (type) {
            ReturnType.REFUND -> 0.0
            ReturnType.REPLACEMENT -> returnValue // same item, same value
            ReturnType.EXCHANGE -> replacementLineValue(replacementLines)
        }
        val difference = replacementValue - returnValue
        val moneyBack = (-difference).coerceAtLeast(0.0)
        val dueReduction = minOf(sale.dueAmount.coerceAtLeast(0.0), moneyBack)
        val cashRefund = moneyBack - dueReduction
        val stock = mutableMapOf<String, Double>()
        if (condition == ReturnCondition.RESALEABLE) {
            returnedLines.forEach {
                stock[it.itemId] = (stock[it.itemId] ?: 0.0) + it.quantity
            }
        }
        val outLines = when (type) {
            ReturnType.REFUND -> emptyList()
            ReturnType.REPLACEMENT -> returnedLines
            ReturnType.EXCHANGE -> replacementLines
        }
        outLines.forEach {
            stock[it.itemId] = (stock[it.itemId] ?: 0.0) - it.quantity
        }
        return ReturnMath(
            returnValue, replacementValue, difference,
            dueReduction, cashRefund, stock
        )
    }

    /** Returns an error message, or null when the return can be saved. */
    fun validateReturn(
        sale: Sale,
        type: ReturnType,
        returnedLines: List<SaleLine>,
        replacementLines: List<SaleLine>,
        returns: List<SaleReturn>,
        stockByItemId: Map<String, Double>,
        condition: ReturnCondition
    ): String? {
        if (sale.isVoid) return "This sale is void. Returns are not possible."
        if (returnedLines.isEmpty() || returnedLines.all { it.quantity <= 0 }) {
            return "Select at least one item to return."
        }
        if (returnedLines.any { it.quantity < 0 }) {
            return "Return quantity cannot be negative."
        }
        val returnable = returnableQty(sale, returns)
        val wanted = returnedLines.groupBy { it.itemId }
            .mapValues { (_, ls) -> ls.sumOf { it.quantity } }
        for ((itemId, qty) in wanted) {
            if (qty > (returnable[itemId] ?: 0.0) + 0.0001) {
                return "Return quantity is more than the returnable quantity."
            }
        }
        if (type == ReturnType.EXCHANGE &&
            (replacementLines.isEmpty() || replacementLines.all { it.quantity <= 0 })
        ) {
            return "Select the exchange item."
        }
        val math = returnMath(sale, type, condition, returnedLines, replacementLines)
        for ((itemId, delta) in math.stockDeltaByItem) {
            if (delta < 0 && (stockByItemId[itemId] ?: 0.0) + delta < -0.0001) {
                return "Not enough stock for the exchange item."
            }
        }
        return null
    }

    fun daysBetween(fromMillis: Long, toMillis: Long): Long =
        ChronoUnit.DAYS.between(
            Instant.ofEpochMilli(fromMillis), Instant.ofEpochMilli(toMillis)
        )
}
