package com.vexora.app

import com.vexora.app.core.model.BusinessType
import com.vexora.app.core.model.PaperWidth
import com.vexora.app.core.model.PrinterConnection
import com.vexora.app.core.model.PrinterLogic
import com.vexora.app.core.model.PrinterSettings
import com.vexora.app.core.model.ReceiptAlign
import com.vexora.app.core.model.Sale
import com.vexora.app.core.model.SaleLine
import com.vexora.app.core.model.Tenant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrinterLogicUnitTest {

    private val tenant = Tenant(
        id = "tenant_test", name = "C&A Gas Store", businessType = BusinessType.WHOLESALE,
        email = "shop@example.com", phone = "+971 50 123 4567", country = "United Arab Emirates",
        state = "Dubai", district = "", city = "Dubai", ownerUid = "u1", createdAtMillis = 0L
    )

    private val sale = Sale(
        id = "s1", tenantId = "tenant_test", invoiceNumber = "INV-0007",
        customerId = "c1", customerName = "Hotel ABC",
        lines = listOf(
            SaleLine("i1", "Oxygen", "pcs", 2.0, 20.0),
            SaleLine("i2", "Acetylene", "pcs", 1.0, 130.0)
        ),
        subtotal = 170.0, discount = 10.0, taxPercent = 5.0, taxAmount = 8.0,
        total = 168.0, paidAmount = 100.0, dueAmount = 68.0,
        paymentMethod = "Cash", createdAtMillis = 1_700_000_000_000L,
        createdByUid = "u1", createdByName = "Ragavan"
    )

    @Test fun ipAndPortValidation() {
        assertTrue(PrinterLogic.isValidIp("192.168.1.50"))
        assertTrue(PrinterLogic.isValidIp("10.0.0.1"))
        assertFalse(PrinterLogic.isValidIp("192.168.1"))
        assertFalse(PrinterLogic.isValidIp("192.168.1.256"))
        assertFalse(PrinterLogic.isValidIp("192.168.01.5"))
        assertFalse(PrinterLogic.isValidIp("printer.local"))
        assertFalse(PrinterLogic.isValidIp(""))
        assertTrue(PrinterLogic.isValidPort(9100))
        assertFalse(PrinterLogic.isValidPort(0))
        assertFalse(PrinterLogic.isValidPort(70000))
    }

    @Test fun configuredRules() {
        assertFalse(PrinterSettings().isConfigured)
        assertFalse(
            PrinterSettings(connection = PrinterConnection.BLUETOOTH).isConfigured
        )
        assertTrue(
            PrinterSettings(
                connection = PrinterConnection.BLUETOOTH,
                bluetoothAddress = "00:11:22:33:44:55"
            ).isConfigured
        )
        assertTrue(
            PrinterSettings(
                connection = PrinterConnection.WIFI, wifiIp = "192.168.1.50"
            ).isConfigured
        )
        assertFalse(
            PrinterSettings(
                connection = PrinterConnection.WIFI, wifiIp = "bad"
            ).isConfigured
        )
    }

    @Test fun asciiSanitization() {
        assertEquals("Rs.500", PrinterLogic.sanitize("₹500"))
        assertEquals("Cafe - Dubai", PrinterLogic.sanitize("Café • Dubai"))
        assertEquals("a-b", PrinterLogic.sanitize("a—b"))
        assertTrue(PrinterLogic.sanitize("தமிழ்").all { it.code in 32..126 })
    }

    @Test fun wrappingLongNames() {
        val lines = PrinterLogic.wrap(
            "Industrial oxygen cylinder refill service charge", 32
        )
        assertTrue(lines.all { it.length <= 32 })
        assertEquals(
            "Industrial oxygen cylinder",
            lines.first()
        )
        val hard = PrinterLogic.wrap("ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789", 32)
        assertEquals(listOf("ABCDEFGHIJKLMNOPQRSTUVWXYZ012345", "6789"), hard)
    }

    @Test fun twoColumnAlignment() {
        assertEquals(32, PrinterLogic.twoColumn("Subtotal", "170.00", 32).length)
        assertEquals(48, PrinterLogic.twoColumn("Subtotal", "170.00", 48).length)
        assertTrue(PrinterLogic.twoColumn("Subtotal", "170.00", 32).endsWith("170.00"))
        // Value wins when the label is too long.
        val tight = PrinterLogic.twoColumn("A very long label here", "1,234.00", 16)
        assertEquals(16, tight.length)
        assertTrue(tight.endsWith("1,234.00"))
    }

    @Test fun receiptLines58mm() {
        val lines = PrinterLogic.receiptLines(tenant, sale, PaperWidth.MM58)
        // Every normal line fits 32 chars; double-size lines fit 16.
        lines.forEach { line ->
            val limit = if (line.doubleSize) 16 else 32
            assertTrue("'${line.text}' too wide", line.text.length <= limit)
            assertTrue(line.text.all { it.code in 32..126 })
        }
        val texts = lines.map { it.text }
        assertTrue(texts.any { it.contains("C&A Gas Store") })
        assertTrue(texts.any { it.contains("INV-0007") })
        assertTrue(texts.any { it.contains("Customer: Hotel ABC") })
        assertTrue(texts.any { it.contains("Cashier: Ragavan") })
        assertTrue(texts.any { it.trim() == "Oxygen" })
        assertTrue(texts.any { it.contains("2 pcs x 20.00") && it.endsWith("40.00") })
        assertTrue(texts.any { it.startsWith("Discount") && it.endsWith("-10.00") })
        assertTrue(texts.any { it.startsWith("Tax (5%)") && it.endsWith("8.00") })
        val total = lines.first { it.text.startsWith("TOTAL") }
        assertTrue(total.bold && total.doubleSize && total.text.endsWith("168.00"))
        assertTrue(texts.any { it.startsWith("Paid (Cash)") && it.endsWith("100.00") })
        assertTrue(texts.any { it.startsWith("Balance due") && it.endsWith("68.00") })
        assertEquals(ReceiptAlign.CENTER, lines.first().align)
    }

    @Test fun receiptLines80mmWider() {
        val lines = PrinterLogic.receiptLines(tenant, sale, PaperWidth.MM80)
        lines.forEach { line ->
            val limit = if (line.doubleSize) 24 else 48
            assertTrue("'${line.text}' too wide", line.text.length <= limit)
        }
        assertTrue(lines.any { it.text == "-".repeat(48) })
        val total = lines.first { it.text.startsWith("TOTAL") }
        assertEquals(24, total.text.length)
    }

    @Test fun escPosBytesStructure() {
        val bytes = PrinterLogic.receiptBytes(tenant, sale, PaperWidth.MM58)
        // Starts with ESC @ init.
        assertEquals(0x1B.toByte(), bytes[0])
        assertEquals(0x40.toByte(), bytes[1])
        // Ends with feed + partial cut: ESC d 4, GS V B 0.
        val tail = bytes.takeLast(7)
        assertEquals(
            listOf(0x1B, 0x64, 4, 0x1D, 0x56, 0x42, 0).map { it.toByte() }, tail
        )
        // Contains invoice text and a bold-on command.
        val asText = String(bytes, Charsets.US_ASCII)
        assertTrue(asText.contains("INV-0007"))
        assertTrue(asText.contains("Thank you!"))
        var hasBold = false
        for (i in 0 until bytes.size - 2) {
            if (bytes[i] == 0x1B.toByte() && bytes[i + 1] == 0x45.toByte() &&
                bytes[i + 2] == 1.toByte()
            ) hasBold = true
        }
        assertTrue(hasBold)
        // Test receipt also builds.
        assertTrue(PrinterLogic.testBytes(tenant, PaperWidth.MM80).isNotEmpty())
    }
}
