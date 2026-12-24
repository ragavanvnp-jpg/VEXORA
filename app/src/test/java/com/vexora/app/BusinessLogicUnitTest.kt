package com.vexora.app

import com.vexora.app.core.model.BusinessLogic
import com.vexora.app.core.model.Customer
import com.vexora.app.core.model.Sale
import com.vexora.app.core.model.SaleLine
import com.vexora.app.core.model.SaleStatus
import com.vexora.app.core.model.UserProfile
import com.vexora.app.core.model.UserRole
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BusinessLogicUnitTest {

    private fun line(id: String, qty: Double, price: Double) =
        SaleLine(id, "Item $id", "pcs", qty, price)

    @Test fun invoiceFormatting() {
        assertEquals("INV-0001", BusinessLogic.invoiceNumber(1))
        assertEquals("INV-0042", BusinessLogic.invoiceNumber(42))
        assertEquals("INV-12345", BusinessLogic.invoiceNumber(12345))
    }

    @Test fun saleTotalsWithDiscountAndTax() {
        val totals = BusinessLogic.saleTotals(
            listOf(line("a", 2.0, 100.0), line("b", 1.0, 50.0)),
            discount = 25.0, taxPercent = 10.0
        )
        assertEquals(250.0, totals.subtotal, 0.001)
        assertEquals(25.0, totals.discount, 0.001)
        assertEquals(22.5, totals.taxAmount, 0.001)
        assertEquals(247.5, totals.total, 0.001)
    }

    @Test fun discountPercentAndClamps() {
        assertEquals(20.0, BusinessLogic.discountFromPercent(200.0, 10.0), 0.001)
        assertEquals(200.0, BusinessLogic.discountFromPercent(200.0, 150.0), 0.001)
        val totals = BusinessLogic.saleTotals(listOf(line("a", 1.0, 10.0)), 999.0, 0.0)
        assertEquals(0.0, totals.total, 0.001)
    }

    @Test fun dueCalculation() {
        assertEquals(40.0, BusinessLogic.dueAmount(100.0, 60.0), 0.001)
        assertEquals(0.0, BusinessLogic.dueAmount(100.0, 100.0), 0.001)
        assertEquals(0.0, BusinessLogic.dueAmount(100.0, 120.0), 0.001)
    }

    @Test fun validateSaleRules() {
        val stock = mapOf("a" to 5.0)
        assertNotNull(BusinessLogic.validateSale(emptyList(), 0.0, 0.0, false, stock))
        // Walk-in must pay full.
        assertNotNull(BusinessLogic.validateSale(listOf(line("a", 1.0, 100.0)), 100.0, 50.0, false, stock))
        // Customer credit is fine.
        assertNull(BusinessLogic.validateSale(listOf(line("a", 1.0, 100.0)), 100.0, 50.0, true, stock))
        // Over stock blocked, aggregated across duplicate lines.
        assertNotNull(BusinessLogic.validateSale(
            listOf(line("a", 3.0, 10.0), line("a", 3.0, 10.0)), 60.0, 60.0, false, stock))
        // Overpayment blocked.
        assertNotNull(BusinessLogic.validateSale(listOf(line("a", 1.0, 10.0)), 10.0, 20.0, false, stock))
    }

    @Test fun customerFilterAndOutstanding() {
        val customers = listOf(
            Customer("1", "t", "Arun", phone = "0501234567", balance = 100.0),
            Customer("2", "t", "Bala", phone = "0559999999", balance = -20.0),
            Customer("3", "t", "Citra", balance = 50.0)
        )
        assertEquals(1, BusinessLogic.filterCustomers(customers, "arun").size)
        assertEquals(1, BusinessLogic.filterCustomers(customers, "0559").size)
        assertEquals(150.0, BusinessLogic.totalOutstanding(customers), 0.001)
    }

    private fun sale(id: String, total: Double, at: Long, void: Boolean = false,
                     method: String = "Cash", paid: Double = total) = Sale(
        id = id, tenantId = "t", invoiceNumber = "INV-$id", customerName = "Cust",
        lines = listOf(SaleLine("a", "Apple", "pcs", 2.0, total / 2)),
        subtotal = total, total = total, paidAmount = paid,
        dueAmount = BusinessLogic.dueAmount(total, paid), paymentMethod = method,
        status = if (void) SaleStatus.VOID else SaleStatus.COMPLETED,
        createdAtMillis = at
    )

    @Test fun reportAggregation() {
        val zone = ZoneId.of("Asia/Dubai")
        val now = java.time.LocalDateTime.of(2026, 12, 24, 15, 0)
            .atZone(zone).toInstant().toEpochMilli()
        val todayStart = BusinessLogic.dayStartMillis(now, zone)
        val sales = listOf(
            sale("1", 100.0, todayStart + 1000),
            sale("2", 50.0, todayStart + 2000, method = "Card"),
            sale("3", 999.0, todayStart + 3000, void = true),
            sale("4", 200.0, todayStart - 86_400_000L) // yesterday
        )
        assertEquals(150.0, BusinessLogic.salesTotal(sales, todayStart), 0.001)
        val last7 = BusinessLogic.last7Days(sales, now, zone)
        assertEquals(7, last7.size)
        assertEquals(150.0, last7.last().second, 0.001)
        assertEquals(200.0, last7[last7.size - 2].second, 0.001)
        val top = BusinessLogic.topItems(sales, todayStart)
        assertEquals(1, top.size)
        assertEquals(4.0, top[0].quantity, 0.001)
        assertEquals(150.0, top[0].revenue, 0.001)
        val payments = BusinessLogic.paymentBreakdown(sales, todayStart)
        assertEquals("Cash", payments[0].first)
        assertEquals(100.0, payments[0].second, 0.001)
    }

    @Test fun reportRanges() {
        val zone = ZoneId.of("Asia/Dubai")
        val now = java.time.LocalDateTime.of(2026, 12, 24, 15, 0)
            .atZone(zone).toInstant().toEpochMilli()
        val monthStart = BusinessLogic.rangeStartMillis(
            BusinessLogic.ReportRange.THIS_MONTH, now, zone)
        val expected = java.time.LocalDate.of(2026, 12, 1)
            .atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals(expected, monthStart)
        assertTrue(BusinessLogic.rangeStartMillis(BusinessLogic.ReportRange.DAYS_7, now, zone) <
            BusinessLogic.rangeStartMillis(BusinessLogic.ReportRange.TODAY, now, zone))
    }

    @Test fun roleChangeGuards() {
        val staff = UserProfile("u2", "t", "Staff", "s@x.com", UserRole.STAFF)
        val owner = UserProfile("u1", "t", "Owner", "o@x.com", UserRole.OWNER_ADMIN)
        // Admin can promote staff to manager, not to owner, not above own level.
        assertNull(BusinessLogic.canChangeRole(UserRole.ADMIN, "admin1", staff, UserRole.MANAGER))
        assertNotNull(BusinessLogic.canChangeRole(UserRole.ADMIN, "admin1", staff, UserRole.OWNER_ADMIN))
        // Cannot change self or owner.
        assertNotNull(BusinessLogic.canChangeRole(UserRole.OWNER_ADMIN, "u1", owner, UserRole.ADMIN))
        assertNotNull(BusinessLogic.canChangeRole(UserRole.ADMIN, "admin1", owner, UserRole.STAFF))
        // Staff cannot manage roles at all.
        assertNotNull(BusinessLogic.canChangeRole(UserRole.STAFF, "u2", staff, UserRole.VIEWER))
        // Removal: owner only, not self, not owner.
        assertNull(BusinessLogic.canRemoveMember(UserRole.OWNER_ADMIN, "u1", staff))
        assertNotNull(BusinessLogic.canRemoveMember(UserRole.ADMIN, "admin1", staff))
        assertNotNull(BusinessLogic.canRemoveMember(UserRole.OWNER_ADMIN, "u1", owner))
        // Void permission.
        assertTrue(BusinessLogic.canVoidSale(UserRole.MANAGER))
        assertTrue(!BusinessLogic.canVoidSale(UserRole.STAFF))
    }
}
