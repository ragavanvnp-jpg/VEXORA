package com.vexora.app

import com.vexora.app.core.model.BusinessLogic
import com.vexora.app.core.model.BusinessType
import com.vexora.app.core.model.InventoryItem
import com.vexora.app.core.model.PdfLogic
import com.vexora.app.core.model.Permission
import com.vexora.app.core.model.Purchase
import com.vexora.app.core.model.ReturnCondition
import com.vexora.app.core.model.ReturnType
import com.vexora.app.core.model.RolePermissions
import com.vexora.app.core.model.Sale
import com.vexora.app.core.model.SaleLine
import com.vexora.app.core.model.SaleReturn
import com.vexora.app.core.model.Supplier
import com.vexora.app.core.model.Tenant
import com.vexora.app.core.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1.6.0: PDF layout, purchases/suppliers, returns, expiry, permissions. */
class PdfPurchaseReturnUnitTest {

    private fun tenant(country: String = "United Arab Emirates") = Tenant(
        id = "tenant_1", name = "Test Store", businessType = BusinessType.RETAIL,
        email = "a@b.com", phone = "123", country = country, city = "Dubai",
        ownerUid = "u1", createdAtMillis = 0L,
        hasTaxNumber = true, taxId = "1000", defaultTaxRate = 5.0
    )

    private fun sale(
        due: Double = 0.0, discount: Double = 0.0
    ) = Sale(
        id = "sale_1", tenantId = "tenant_1", invoiceNumber = "INV-0001",
        customerId = "cust_1", customerName = "Ali",
        lines = listOf(
            SaleLine("i1", "Oxygen", "pcs", 5.0, 20.0, taxRate = 5.0, taxAmount = 5.0),
            SaleLine("i2", "Argon", "pcs", 2.0, 140.0, taxRate = 5.0, taxAmount = 14.0)
        ),
        subtotal = 380.0, discount = discount, taxAmount = 19.0,
        taxApplied = true, taxName = "VAT", companyTaxId = "1000",
        total = 380.0 - discount + 19.0,
        paidAmount = 380.0 - discount + 19.0 - due, dueAmount = due,
        paymentMethod = "Cash", createdAtMillis = 1_000L
    )

    // ---- PDF layout ----
    @Test
    fun pdfSinglePageForFewItems() {
        val pages = PdfLogic.planPages(listOf("Oxygen", "Argon"), totalsLineCount = 4)
        assertEquals(1, pages.size)
        assertEquals(0..1, pages[0])
    }

    @Test
    fun pdfPaginatesManyItemsAndKeepsTotalsOnLastPage() {
        val names = (1..80).map { "Item $it" }
        val pages = PdfLogic.planPages(names, totalsLineCount = 5)
        assertTrue(pages.size >= 3)
        // Ranges are contiguous and cover every row exactly once.
        assertEquals(0, pages.first().first)
        assertEquals(79, pages.last().last)
        for (i in 1 until pages.size) {
            assertEquals(pages[i - 1].last + 1, pages[i].first)
        }
        // Last page rows + totals fit the page.
        val lastRows = pages.last().sumOf { PdfLogic.rowHeight(names[it]) }
        assertTrue(
            lastRows <= PdfLogic.nextPageRowsHeight(5, isLastPage = true) ||
                pages.size == 1
        )
    }

    @Test
    fun pdfLongNamesWrapToTallerRows() {
        assertEquals(1, PdfLogic.itemNameLines("Milk"))
        assertTrue(
            PdfLogic.itemNameLines(
                "Organic Full Cream Fresh Milk 1 Litre Family Pack Special Offer"
            ) >= 2
        )
        assertTrue(
            PdfLogic.rowHeight("Organic Full Cream Fresh Milk 1 Litre Family Pack") >
                PdfLogic.rowHeight("Milk")
        )
    }

    @Test
    fun pdfTotalsLinesIncludeTaxPaidAndDue() {
        val rows = PdfLogic.totalsLines(sale(due = 99.0), tenant())
        assertEquals("Subtotal", rows[0].label)
        assertTrue(rows.any { it.label == "VAT 5%" && it.amount == 19.0 })
        assertTrue(rows.any { it.label == "Paid (Cash)" })
        val dueRow = rows.last()
        assertEquals("Balance due", dueRow.label)
        assertEquals(99.0, dueRow.amount, 0.001)
        assertTrue(dueRow.bold)
        assertEquals("VEXORA-INV-0001.pdf", PdfLogic.pdfFileName("INV-0001"))
    }

    // ---- Purchases / suppliers ----
    @Test
    fun purchaseNumberAndValidation() {
        assertEquals("PUR-0001", BusinessLogic.purchaseNumber(1))
        assertEquals("PUR-0123", BusinessLogic.purchaseNumber(123))
        val lines = listOf(SaleLine("i1", "Oxygen", "pcs", 10.0, 12.0, taxRate = 5.0))
        assertNull(BusinessLogic.validatePurchase(lines, 126.0, 126.0, true))
        assertTrue(
            BusinessLogic.validatePurchase(lines, 126.0, 0.0, false)!!
                .contains("supplier")
        )
        assertTrue(
            BusinessLogic.validatePurchase(emptyList(), 0.0, 0.0, true)!!
                .contains("at least one item")
        )
        assertTrue(
            BusinessLogic.validatePurchase(lines, 126.0, 200.0, true)!!
                .contains("more than the purchase total")
        )
    }

    @Test
    fun purchaseTotalsTaxAndDue() {
        val lines = listOf(
            SaleLine("i1", "Oxygen", "pcs", 10.0, 12.0, taxRate = 5.0),
            SaleLine("i2", "Argon", "pcs", 2.0, 100.0, taxRate = 5.0)
        )
        val totals = BusinessLogic.saleTotals(lines, discount = 20.0, taxApplied = true)
        assertEquals(320.0, totals.subtotal, 0.001)
        // Discount first: (320-20) * 5% = 15 tax.
        assertEquals(15.0, totals.taxAmount, 0.001)
        assertEquals(315.0, totals.total, 0.001)
        assertEquals(115.0, BusinessLogic.dueAmount(totals.total, 200.0), 0.001)
        val plain = BusinessLogic.saleTotals(lines, 0.0, taxApplied = false)
        assertEquals(0.0, plain.taxAmount, 0.001)
    }

    @Test
    fun supplierPayableTotalsAndFilter() {
        val suppliers = listOf(
            Supplier("s1", "t", "Gas Co", phone = "111", balance = 500.0),
            Supplier("s2", "t", "Milk Supplier", taxId = "TRN9", balance = 250.0),
            Supplier("s3", "t", "Advance Paid", balance = -50.0)
        )
        assertEquals(750.0, BusinessLogic.totalPayable(suppliers), 0.001)
        assertEquals(1, BusinessLogic.filterSuppliers(suppliers, "milk").size)
        assertEquals(1, BusinessLogic.filterSuppliers(suppliers, "trn9").size)
        assertEquals(3, BusinessLogic.filterSuppliers(suppliers, "").size)
    }

    @Test
    fun purchaseVoidBlockedWhenStockSold() {
        val purchase = Purchase(
            id = "p1", tenantId = "t", purchaseNumber = "PUR-0001",
            supplierId = "s1",
            lines = listOf(SaleLine("i1", "Oxygen", "pcs", 10.0, 12.0))
        )
        assertEquals(
            "Oxygen",
            BusinessLogic.purchaseVoidBlocker(purchase, mapOf("i1" to 4.0))
        )
        assertNull(BusinessLogic.purchaseVoidBlocker(purchase, mapOf("i1" to 10.0)))
        assertNull(BusinessLogic.purchaseVoidBlocker(purchase, mapOf("i1" to 25.0)))
    }

    @Test
    fun purchasesReportTotalExcludesVoid() {
        val purchases = listOf(
            Purchase("p1", "t", "PUR-0001", "s1", total = 100.0, createdAtMillis = 5000),
            Purchase(
                "p2", "t", "PUR-0002", "s1", total = 50.0, createdAtMillis = 6000,
                status = com.vexora.app.core.model.SaleStatus.VOID
            ),
            Purchase("p3", "t", "PUR-0003", "s1", total = 25.0, createdAtMillis = 100)
        )
        assertEquals(100.0, BusinessLogic.purchasesTotal(purchases, 1000), 0.001)
    }

    @Test
    fun managePurchasesPermissionMatrix() {
        assertTrue(RolePermissions.has(UserRole.OWNER_ADMIN, Permission.MANAGE_PURCHASES))
        assertTrue(RolePermissions.has(UserRole.ADMIN, Permission.MANAGE_PURCHASES))
        assertTrue(RolePermissions.has(UserRole.MANAGER, Permission.MANAGE_PURCHASES))
        assertTrue(RolePermissions.has(UserRole.STAFF, Permission.MANAGE_PURCHASES))
        assertFalse(RolePermissions.has(UserRole.VIEWER, Permission.MANAGE_PURCHASES))
    }

    // ---- Returns / replacement ----
    @Test
    fun returnableQtySubtractsAlreadyReturned() {
        val s = sale()
        val existing = listOf(
            SaleReturn(
                id = "r1", tenantId = "t", returnNumber = "RET-0001",
                saleId = s.id,
                lines = listOf(SaleLine("i1", "Oxygen", "pcs", 2.0, 20.0, taxRate = 5.0))
            )
        )
        val returnable = BusinessLogic.returnableQty(s, existing)
        assertEquals(3.0, returnable["i1"]!!, 0.001)
        assertEquals(2.0, returnable["i2"]!!, 0.001)
        // Returning more than returnable is rejected.
        val tooMuch = listOf(SaleLine("i1", "Oxygen", "pcs", 4.0, 20.0, taxRate = 5.0))
        assertTrue(
            BusinessLogic.validateReturn(
                s, ReturnType.REFUND, tooMuch, emptyList(), existing,
                mapOf("i1" to 10.0), ReturnCondition.RESALEABLE
            )!!.contains("returnable")
        )
    }

    @Test
    fun refundMathDueFirstThenCash() {
        // Sale total 399, due 30. Return 1 Oxygen: 20 + 5% tax = 21 back.
        val s = sale(due = 30.0)
        val returned = listOf(SaleLine("i1", "Oxygen", "pcs", 1.0, 20.0, taxRate = 5.0))
        val math = BusinessLogic.returnMath(
            s, ReturnType.REFUND, ReturnCondition.RESALEABLE, returned, emptyList()
        )
        assertEquals(21.0, math.returnValue, 0.001)
        assertEquals(-21.0, math.differenceAmount, 0.001)
        assertEquals(21.0, math.dueReduction, 0.001)
        assertEquals(0.0, math.cashRefund, 0.001)
        assertEquals(1.0, math.stockDeltaByItem["i1"]!!, 0.001)

        // Fully paid sale: whole refund is cash. Damaged: no stock back.
        val math2 = BusinessLogic.returnMath(
            sale(due = 0.0), ReturnType.REFUND,
            ReturnCondition.DAMAGED_EXPIRED, returned, emptyList()
        )
        assertEquals(0.0, math2.dueReduction, 0.001)
        assertEquals(21.0, math2.cashRefund, 0.001)
        assertTrue(math2.stockDeltaByItem.isEmpty())
    }

    @Test
    fun replacementSameItemStockEffects() {
        val s = sale()
        val returned = listOf(SaleLine("i1", "Oxygen", "pcs", 2.0, 20.0, taxRate = 5.0))
        // Resaleable: +2 back, -2 out = net 0, no money difference.
        val resaleable = BusinessLogic.returnMath(
            s, ReturnType.REPLACEMENT, ReturnCondition.RESALEABLE, returned, returned
        )
        assertEquals(0.0, resaleable.differenceAmount, 0.001)
        assertEquals(0.0, resaleable.stockDeltaByItem["i1"]!!, 0.001)
        // Damaged/expired: nothing back, 2 fresh go out = stock -2.
        val damaged = BusinessLogic.returnMath(
            s, ReturnType.REPLACEMENT, ReturnCondition.DAMAGED_EXPIRED, returned, returned
        )
        assertEquals(-2.0, damaged.stockDeltaByItem["i1"]!!, 0.001)
        assertEquals(0.0, damaged.cashRefund, 0.001)
    }

    @Test
    fun exchangeDifferencePayableAndRefund() {
        val s = sale()
        val returned = listOf(SaleLine("i1", "Oxygen", "pcs", 1.0, 20.0, taxRate = 5.0))
        // Exchange for Argon 140 + tax = 147; difference 147-21 = 126 payable.
        val exchange = listOf(SaleLine("i2", "Argon", "pcs", 1.0, 140.0, taxRate = 5.0))
        val math = BusinessLogic.returnMath(
            s, ReturnType.EXCHANGE, ReturnCondition.RESALEABLE, returned, exchange
        )
        assertEquals(147.0, math.replacementValue, 0.001)
        assertEquals(126.0, math.differenceAmount, 0.001)
        assertEquals(1.0, math.stockDeltaByItem["i1"]!!, 0.001)
        assertEquals(-1.0, math.stockDeltaByItem["i2"]!!, 0.001)
        // Exchange stock guard.
        assertTrue(
            BusinessLogic.validateReturn(
                s, ReturnType.EXCHANGE, returned, exchange, emptyList(),
                mapOf("i1" to 5.0, "i2" to 0.0), ReturnCondition.RESALEABLE
            )!!.contains("stock")
        )
        assertNull(
            BusinessLogic.validateReturn(
                s, ReturnType.EXCHANGE, returned, exchange, emptyList(),
                mapOf("i1" to 5.0, "i2" to 3.0), ReturnCondition.RESALEABLE
            )
        )
    }

    @Test
    fun returnValueAppliesSaleDiscount() {
        // 38 discount on 380 subtotal = 10% off; Oxygen 20 -> 18 + 5% = 18.90.
        val s = sale(discount = 38.0)
        val returned = listOf(SaleLine("i1", "Oxygen", "pcs", 1.0, 20.0, taxRate = 5.0))
        assertEquals(18.90, BusinessLogic.returnLineValue(s, returned), 0.001)
        assertEquals("RET-0001", BusinessLogic.returnNumber(1))
    }

    // ---- Expiry ----
    @Test
    fun expiryBadges() {
        val now = 1_800_000_000_000L
        val day = 86_400_000L
        val expired = InventoryItem(
            id = "i1", tenantId = "t", name = "Milk", expiryDateMillis = now - day
        )
        val soon = InventoryItem(
            id = "i2", tenantId = "t", name = "Curd", expiryDateMillis = now + 10 * day
        )
        val fine = InventoryItem(
            id = "i3", tenantId = "t", name = "Rice", expiryDateMillis = now + 90 * day
        )
        val none = InventoryItem(id = "i4", tenantId = "t", name = "Gas")
        assertTrue(expired.isExpired(now))
        assertTrue(expired.isExpiringSoon(now))
        assertFalse(soon.isExpired(now))
        assertTrue(soon.isExpiringSoon(now))
        assertFalse(fine.isExpiringSoon(now))
        assertFalse(none.isExpired(now))
        assertFalse(none.isExpiringSoon(now))
        assertNull(none.daysToExpiry(now))
    }
}
