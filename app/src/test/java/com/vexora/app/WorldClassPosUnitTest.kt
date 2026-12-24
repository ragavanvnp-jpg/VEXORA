package com.vexora.app

import com.vexora.app.core.model.BusinessLogic
import com.vexora.app.core.model.CustomerPayment
import com.vexora.app.core.model.Expense
import com.vexora.app.core.model.InventoryItem
import com.vexora.app.core.model.PaymentSplit
import com.vexora.app.core.model.Purchase
import com.vexora.app.core.model.Sale
import com.vexora.app.core.model.SaleLine
import com.vexora.app.core.model.SaleReturn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** v1.7.0: split payment, expenses/profit, loyalty, day closing, barcode. */
class WorldClassPosUnitTest {

    private fun sale(
        total: Double = 105.0, paid: Double = 105.0, due: Double = 0.0,
        at: Long = 1_000L, payments: List<PaymentSplit> = emptyList()
    ) = Sale(
        id = "s$at$total", tenantId = "t", invoiceNumber = "INV-0001",
        lines = listOf(SaleLine("i1", "Oxy", "pcs", 1.0, total)),
        subtotal = total, total = total, paidAmount = paid, dueAmount = due,
        paymentMethod = "Cash", payments = payments, createdAtMillis = at
    )

    @Test fun splitValidation() {
        assertNull(BusinessLogic.validateSplit(
            listOf(PaymentSplit("Cash", 60.0), PaymentSplit("Card", 45.0)), 105.0))
        assertNotNull(BusinessLogic.validateSplit(
            listOf(PaymentSplit("Cash", 60.0)), 105.0))
        assertNotNull(BusinessLogic.validateSplit(
            listOf(PaymentSplit("Cash", -1.0), PaymentSplit("Card", 106.0)), 105.0))
    }

    @Test fun paymentBreakdownUsesSplits() {
        val s = sale(payments = listOf(
            PaymentSplit("Cash", 60.0), PaymentSplit("UPI", 45.0)))
        val b = BusinessLogic.paymentBreakdown(listOf(s), 0L).toMap()
        assertEquals(60.0, b["Cash"]!!, 0.001)
        assertEquals(45.0, b["UPI"]!!, 0.001)
    }

    @Test fun expensesAndProfit() {
        val exp = listOf(
            Expense("e1", "t", "Rent", 500.0, expenseDateMillis = 2_000L),
            Expense("e2", "t", "Fuel", 50.0, expenseDateMillis = 500L)
        )
        assertEquals(500.0, BusinessLogic.expensesTotal(exp, 1_000L), 0.001)
        val purchase = Purchase(
            id = "p1", tenantId = "t", purchaseNumber = "PUR-0001",
            supplierId = "sup", total = 40.0, createdAtMillis = 2_000L
        )
        val profit = BusinessLogic.profit(
            listOf(sale(total = 1000.0, at = 2_000L)),
            listOf(purchase), exp, 1_000L
        )
        assertEquals(460.0, profit, 0.001)
    }

    @Test fun loyaltyMath() {
        assertEquals(5.0, BusinessLogic.loyaltyEarned(550.0, true, 1.0), 0.001)
        assertEquals(0.0, BusinessLogic.loyaltyEarned(550.0, false, 1.0), 0.001)
        // Redeem capped by balance and bill.
        assertEquals(30.0, BusinessLogic.loyaltyRedeemValue(
            100.0, 30.0, 1.0, 500.0), 0.001)
        assertEquals(20.0, BusinessLogic.loyaltyRedeemValue(
            100.0, 100.0, 1.0, 20.0), 0.001)
    }

    @Test fun dayClosingMath() {
        val day = 86_400_000L * 20_000L
        val sales = listOf(
            sale(total = 200.0, paid = 200.0, at = day + 1000,
                payments = listOf(
                    PaymentSplit("Cash", 120.0), PaymentSplit("Card", 80.0))),
            sale(total = 50.0, paid = 0.0, due = 50.0, at = day + 2000),
            sale(total = 999.0, at = day - 1000) // previous day, excluded
        )
        val z = BusinessLogic.dayClosing(
            sales = sales,
            purchases = listOf(Purchase(
                id = "p", tenantId = "t", purchaseNumber = "PUR-1",
                supplierId = "s", total = 70.0, createdAtMillis = day + 3000)),
            expenses = listOf(Expense(
                "e", "t", "Fuel", 20.0, method = "Cash",
                expenseDateMillis = day + 4000)),
            returns = listOf(SaleReturn(
                id = "r", tenantId = "t", returnNumber = "RET-1",
                saleId = "s", cashRefund = 10.0, createdAtMillis = day + 5000)),
            payments = listOf(CustomerPayment(
                id = "pay", tenantId = "t", customerId = "c", amount = 30.0,
                method = "Cash", createdAtMillis = day + 6000)),
            dayStartMillis = day
        )
        assertEquals(2, z.billsCount)
        assertEquals(250.0, z.salesTotal, 0.001)
        assertEquals(50.0, z.duesCreated, 0.001)
        assertEquals(30.0, z.duesCollected, 0.001)
        assertEquals(70.0, z.purchasesTotal, 0.001)
        assertEquals(20.0, z.expensesTotal, 0.001)
        assertEquals(10.0, z.refundsTotal, 0.001)
        // cash 120 + dues cash 30 - cash expense 20 - refund 10
        assertEquals(120.0, z.netCashExpected, 0.001)
    }

    @Test fun barcodeFindAndQuickItems() {
        val items = listOf(
            InventoryItem("i1", "t", "Milk", quantity = 10.0,
                barcode = "890123", favourite = true),
            InventoryItem("i2", "t", "Rice", quantity = 5.0, sku = "RICE1"),
            InventoryItem("i3", "t", "Oil", quantity = 0.0, favourite = true)
        )
        assertEquals("i1", BusinessLogic.findByBarcode(items, "890123")?.id)
        assertEquals("i2", BusinessLogic.findByBarcode(items, "RICE1")?.id)
        assertNull(BusinessLogic.findByBarcode(items, "nope"))
        val quick = BusinessLogic.quickItems(items, emptyList())
        assertEquals(listOf("i1", "i2"), quick.map { it.id })
    }
}
