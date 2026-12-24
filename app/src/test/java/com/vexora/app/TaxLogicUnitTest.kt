package com.vexora.app

import com.vexora.app.core.model.BusinessLogic
import com.vexora.app.core.model.BusinessType
import com.vexora.app.core.model.InventoryItem
import com.vexora.app.core.model.PaperWidth
import com.vexora.app.core.model.PrinterLogic
import com.vexora.app.core.model.Sale
import com.vexora.app.core.model.SaleLine
import com.vexora.app.core.model.SaleStatus
import com.vexora.app.core.model.TaxLogic
import com.vexora.app.core.model.Tenant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaxLogicUnitTest {

    private fun tenant(
        country: String = "United Arab Emirates", state: String = "Dubai",
        hasTax: Boolean = true, taxId: String = "100200300400003", rate: Double = 5.0
    ) = Tenant(
        id = "t1", name = "C&A Gas Store", businessType = BusinessType.WHOLESALE,
        email = "shop@example.com", phone = "+971 50 123 4567", country = country,
        state = state, city = "Dubai", ownerUid = "u1", createdAtMillis = 0L,
        hasTaxNumber = hasTax, taxId = taxId, defaultTaxRate = rate
    )

    @Test fun countryDatasetDefaults() {
        assertEquals("VAT", TaxLogic.taxName("United Arab Emirates"))
        assertEquals(5.0, TaxLogic.defaultRate("United Arab Emirates"), 0.001)
        assertEquals(5.0, TaxLogic.defaultRate("UAE"), 0.001)
        assertEquals("GST", TaxLogic.taxName("India"))
        assertEquals(18.0, TaxLogic.defaultRate("India"), 0.001)
        assertEquals(15.0, TaxLogic.defaultRate("Saudi Arabia"), 0.001)
        assertEquals(0.0, TaxLogic.defaultRate("Qatar"), 0.001)
        assertEquals(0.0, TaxLogic.defaultRate("Kuwait"), 0.001)
        assertEquals(19.0, TaxLogic.defaultRate("Germany"), 0.001)
        assertEquals(20.0, TaxLogic.defaultRate("United Kingdom"), 0.001)
        assertEquals(10.0, TaxLogic.defaultRate("Japan"), 0.001)
        assertEquals(10.0, TaxLogic.defaultRate("South Korea"), 0.001)
        assertEquals(11.0, TaxLogic.defaultRate("Indonesia"), 0.001)
        assertEquals(12.0, TaxLogic.defaultRate("Philippines"), 0.001)
        assertEquals(7.0, TaxLogic.defaultRate("Thailand"), 0.001)
        assertEquals(10.0, TaxLogic.defaultRate("Vietnam"), 0.001)
        assertEquals(13.0, TaxLogic.defaultRate("China"), 0.001)
        assertEquals(15.0, TaxLogic.defaultRate("South Africa"), 0.001)
        assertEquals(16.0, TaxLogic.defaultRate("Kenya"), 0.001)
        assertEquals(7.5, TaxLogic.defaultRate("Nigeria"), 0.001)
        assertEquals(14.0, TaxLogic.defaultRate("Egypt"), 0.001)
        assertEquals(20.0, TaxLogic.defaultRate("Turkey"), 0.001)
        assertEquals(20.0, TaxLogic.defaultRate("Russia"), 0.001)
        assertEquals(5.0, TaxLogic.defaultRate("Canada"), 0.001)
        assertEquals(16.0, TaxLogic.defaultRate("Mexico"), 0.001)
        assertEquals(21.0, TaxLogic.defaultRate("Argentina"), 0.001)
        assertEquals("SST", TaxLogic.taxName("Malaysia"))
        assertEquals("GST", TaxLogic.taxName("Singapore"))
        // Unknown country falls back to plain Tax 0%, still editable.
        assertEquals("Tax", TaxLogic.taxName("Atlantis"))
        assertEquals(0.0, TaxLogic.defaultRate("Atlantis"), 0.001)
        assertFalse(TaxLogic.isKnownCountry("Atlantis"))
        assertTrue(TaxLogic.datasetSize >= 100)
    }

    @Test fun taxIdLabels() {
        assertEquals("TRN", TaxLogic.taxIdLabel("United Arab Emirates"))
        assertEquals("GSTIN", TaxLogic.taxIdLabel("India"))
        assertEquals("Tax ID", TaxLogic.taxIdLabel("Germany"))
    }

    @Test fun perLineTaxWithDiscountBeforeTax() {
        // 2 x 100 @5% + 1 x 50 @18% = 250; discount 25 (10%) first.
        val totals = BusinessLogic.saleTotals(
            listOf(
                SaleLine("a", "A", "pcs", 2.0, 100.0, taxRate = 5.0),
                SaleLine("b", "B", "pcs", 1.0, 50.0, taxRate = 18.0)
            ),
            discount = 25.0, taxApplied = true
        )
        assertEquals(250.0, totals.subtotal, 0.001)
        assertEquals(9.0, totals.lines[0].taxAmount, 0.001)   // 180 x 5%
        assertEquals(8.1, totals.lines[1].taxAmount, 0.001)   // 45 x 18%
        assertEquals(17.1, totals.taxAmount, 0.001)
        assertEquals(242.1, totals.total, 0.001)
    }

    @Test fun noTaxBillTotals() {
        // Tax toggle off: plain bill, tax 0, line rates stored as 0.
        val totals = BusinessLogic.saleTotals(
            listOf(SaleLine("a", "A", "pcs", 2.0, 100.0, taxRate = 5.0)),
            discount = 20.0, taxApplied = false
        )
        assertEquals(0.0, totals.taxAmount, 0.001)
        assertEquals(180.0, totals.total, 0.001)
        assertEquals(0.0, totals.lines.single().taxRate, 0.001)
        assertEquals(0.0, totals.lines.single().taxAmount, 0.001)
    }

    @Test fun indiaSplitSameAndDifferentState() {
        val same = TaxLogic.indiaSplit(180.0, "India", "Tamil Nadu", "Tamil Nadu")
        assertEquals(90.0, same.cgst, 0.001)
        assertEquals(90.0, same.sgst, 0.001)
        assertEquals(0.0, same.igst, 0.001)
        // Unknown customer state counts as same state.
        val unknown = TaxLogic.indiaSplit(180.0, "India", "Tamil Nadu", "")
        assertEquals(90.0, unknown.cgst, 0.001)
        val other = TaxLogic.indiaSplit(180.0, "India", "Tamil Nadu", "Kerala")
        assertEquals(0.0, other.cgst, 0.001)
        assertEquals(180.0, other.igst, 0.001)
        // Non-India never splits.
        val uae = TaxLogic.indiaSplit(50.0, "United Arab Emirates", "Dubai", "Dubai")
        assertEquals(0.0, uae.cgst + uae.sgst + uae.igst, 0.001)
    }

    @Test fun itemTaxRateFallbackToCompanyDefault() {
        val old = InventoryItem(id = "i1", tenantId = "t1", name = "Oxygen")
        assertEquals(-1.0, old.taxRate, 0.001)
        assertEquals(5.0, old.effectiveTaxRate(5.0), 0.001)
        val zeroRated = old.copy(taxRate = 0.0)
        assertEquals(0.0, zeroRated.effectiveTaxRate(5.0), 0.001)
    }

    private fun sale(
        taxApplied: Boolean = true, taxAmount: Double = 8.0,
        cgst: Double = 0.0, sgst: Double = 0.0, igst: Double = 0.0,
        taxName: String = "VAT", companyTaxId: String = "100200300400003",
        customerTaxId: String = "100999888777003"
    ) = Sale(
        id = "s1", tenantId = "t1", invoiceNumber = "INV-0007",
        customerId = "c1", customerName = "Hotel ABC",
        lines = listOf(
            SaleLine("i1", "Oxygen", "pcs", 2.0, 20.0, taxRate = 5.0, taxAmount = 2.0),
            SaleLine("i2", "Acetylene", "pcs", 1.0, 130.0, taxRate = 5.0, taxAmount = 6.0)
        ),
        subtotal = 170.0, discount = 10.0, taxAmount = taxAmount,
        taxApplied = taxApplied, taxName = taxName,
        companyTaxId = companyTaxId, customerTaxId = customerTaxId,
        cgstAmount = cgst, sgstAmount = sgst, igstAmount = igst,
        total = 168.0, paidAmount = 168.0, dueAmount = 0.0,
        createdAtMillis = 1_700_000_000_000L, createdByName = "Ragavan"
    )

    @Test fun receiptTaxLinesAndIds() {
        val text = PrinterLogic.receiptLines(tenant(), sale(), PaperWidth.MM80)
            .joinToString("\n") { it.text }
        assertTrue(text.contains("TRN: 100200300400003"))
        assertTrue(text.contains("TRN: 100999888777003"))
        assertTrue(text.contains("VAT 5%"))
        assertTrue(text.contains("8.00"))
    }

    @Test fun plainBillReceiptHasNoTax() {
        val plain = sale(taxApplied = false, taxAmount = 0.0, taxName = "",
            companyTaxId = "", customerTaxId = "")
        val text = PrinterLogic.receiptLines(
            tenant(hasTax = false, taxId = "", rate = 0.0), plain, PaperWidth.MM80
        ).joinToString("\n") { it.text }
        assertFalse(text.contains("VAT"))
        assertFalse(text.contains("TRN"))
        assertTrue(TaxLogic.taxBreakupLines(plain, tenant()).isEmpty())
    }

    @Test fun indiaReceiptSplitLines() {
        val india = tenant(country = "India", state = "Tamil Nadu",
            taxId = "33ABCDE1234F1Z5", rate = 18.0)
        val gstSale = sale(taxAmount = 180.0, cgst = 90.0, sgst = 90.0,
            taxName = "GST", companyTaxId = "33ABCDE1234F1Z5", customerTaxId = "")
        val rows = TaxLogic.taxBreakupLines(gstSale, india)
        assertEquals(listOf("CGST" to 90.0, "SGST" to 90.0), rows)
        val text = PrinterLogic.receiptLines(india, gstSale, PaperWidth.MM80)
            .joinToString("\n") { it.text }
        assertTrue(text.contains("GSTIN: 33ABCDE1234F1Z5"))
        assertTrue(text.contains("CGST"))
        assertTrue(text.contains("SGST"))
        val igstSale = sale(taxAmount = 180.0, igst = 180.0, taxName = "GST")
        assertEquals(
            listOf("IGST" to 180.0), TaxLogic.taxBreakupLines(igstSale, india)
        )
    }

    @Test fun taxCollectedReport() {
        val sales = listOf(
            sale(taxAmount = 8.0).copy(createdAtMillis = 1000L),
            sale(taxAmount = 20.0).copy(id = "s2", createdAtMillis = 2000L),
            sale(taxAmount = 99.0).copy(
                id = "s3", createdAtMillis = 3000L, status = SaleStatus.VOID
            )
        )
        assertEquals(28.0, BusinessLogic.taxCollected(sales, 0L), 0.001)
        assertEquals(20.0, BusinessLogic.taxCollected(sales, 1500L), 0.001)
    }
}
