package com.vexora.app.core.model

/**
 * A4 PDF invoice layout (v1.6.0) - pure calculations, unit-tested.
 * The Android renderer (data/pdf/ReceiptPdf.kt) draws exactly to these
 * numbers so pagination can be verified without a device.
 * Units are PDF points: A4 = 595 x 842.
 */
object PdfLogic {
    const val PAGE_WIDTH = 595
    const val PAGE_HEIGHT = 842
    const val MARGIN = 42
    const val CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN

    const val HEADER_HEIGHT = 96
    const val META_HEIGHT = 86
    const val TABLE_HEADER_HEIGHT = 26
    const val ROW_BASE_HEIGHT = 24
    const val ROW_EXTRA_LINE_HEIGHT = 13
    const val FOOTER_HEIGHT = 44
    const val TOTALS_LINE_HEIGHT = 20
    const val GRAND_TOTAL_HEIGHT = 34

    /** Approx characters that fit the item-name column at 10.5pt. */
    const val ITEM_NAME_CHARS = 34

    /** Wrapped line count for an item name (1..3). */
    fun itemNameLines(name: String): Int {
        val clean = name.trim()
        if (clean.length <= ITEM_NAME_CHARS) return 1
        // Word-wrap estimate.
        var lines = 1
        var current = 0
        clean.split(Regex("\\s+")).forEach { word ->
            val w = word.length
            when {
                current == 0 -> current = w
                current + 1 + w <= ITEM_NAME_CHARS -> current += 1 + w
                else -> {
                    lines++
                    current = w
                }
            }
            while (current > ITEM_NAME_CHARS) {
                lines++
                current -= ITEM_NAME_CHARS
            }
        }
        return lines.coerceIn(1, 3)
    }

    fun rowHeight(itemName: String): Int =
        ROW_BASE_HEIGHT + (itemNameLines(itemName) - 1) * ROW_EXTRA_LINE_HEIGHT

    /** Height of the totals block for [totalsLineCount] rows incl. grand total. */
    fun totalsHeight(totalsLineCount: Int): Int =
        14 + totalsLineCount * TOTALS_LINE_HEIGHT + GRAND_TOTAL_HEIGHT + 10

    /** Vertical space for table rows on the first page (after header+meta). */
    fun firstPageRowsHeight(totalsLineCount: Int, isLastPage: Boolean): Int {
        val totals = if (isLastPage) totalsHeight(totalsLineCount) else 0
        return PAGE_HEIGHT - HEADER_HEIGHT - META_HEIGHT - TABLE_HEADER_HEIGHT -
            FOOTER_HEIGHT - totals
    }

    /** Vertical space for table rows on continuation pages (small header). */
    fun nextPageRowsHeight(totalsLineCount: Int, isLastPage: Boolean): Int {
        val totals = if (isLastPage) totalsHeight(totalsLineCount) else 0
        return PAGE_HEIGHT - 64 - TABLE_HEADER_HEIGHT - FOOTER_HEIGHT - totals
    }

    /**
     * Splits item rows into pages. Totals must fit on the last page, so the
     * last page reserves totals space; earlier pages use full height.
     * Returns row index ranges per page (always at least one page).
     */
    fun planPages(itemNames: List<String>, totalsLineCount: Int): List<IntRange> {
        if (itemNames.isEmpty()) return listOf(IntRange.EMPTY)
        val heights = itemNames.map { rowHeight(it) }
        // Try fitting everything (with totals) on one page first.
        if (heights.sum() <= firstPageRowsHeight(totalsLineCount, isLastPage = true)) {
            return listOf(itemNames.indices)
        }
        val pages = mutableListOf<IntRange>()
        var start = 0
        var first = true
        while (start < itemNames.size) {
            val remaining = heights.subList(start, heights.size).sum()
            val capacityWithTotals =
                if (first) firstPageRowsHeight(totalsLineCount, true)
                else nextPageRowsHeight(totalsLineCount, true)
            if (remaining <= capacityWithTotals) {
                pages += start until itemNames.size
                break
            }
            val capacity =
                if (first) firstPageRowsHeight(totalsLineCount, false)
                else nextPageRowsHeight(totalsLineCount, false)
            var used = 0
            var end = start
            while (end < itemNames.size && used + heights[end] <= capacity) {
                used += heights[end]
                end++
            }
            if (end == start) end = start + 1 // never stall on a huge row
            if (end == itemNames.size) {
                // This would be the last page: totals must fit too, so
                // push overflow rows onto one more page.
                while (end > start + 1 &&
                    heights.subList(start, end).sum() > capacityWithTotals
                ) {
                    end--
                }
            }
            pages += start until end
            start = end
            first = false
        }
        return pages
    }

    data class TotalsLine(val label: String, val amount: Double, val bold: Boolean = false)

    /**
     * Totals rows under the items table, in display order. Grand total is
     * drawn separately (highlighted) and is not part of this list.
     */
    fun totalsLines(sale: Sale, tenant: Tenant): List<TotalsLine> {
        val rows = mutableListOf(TotalsLine("Subtotal", sale.subtotal))
        if (sale.discount > 0) rows += TotalsLine("Discount", -sale.discount)
        TaxLogic.taxBreakupLines(sale, tenant).forEach { (label, amount) ->
            rows += TotalsLine(label, amount)
        }
        if (sale.paymentBreakup.size > 1) {
            rows += TotalsLine("Paid", sale.paidAmount)
            sale.paymentBreakup.forEach {
                rows += TotalsLine("  " + it.method, it.amount)
            }
        } else {
            rows += TotalsLine("Paid (${sale.paymentMethod})", sale.paidAmount)
        }
        if (sale.loyaltyEarned > 0) {
            rows += TotalsLine("Loyalty points earned", sale.loyaltyEarned)
        }
        if (sale.dueAmount > 0.001) {
            rows += TotalsLine("Balance due", sale.dueAmount, bold = true)
        }
        return rows
    }

    /** Safe file name for the shared PDF, e.g. VEXORA-INV-0001.pdf */
    fun pdfFileName(invoiceNumber: String): String {
        val safe = invoiceNumber.trim().replace(Regex("[^A-Za-z0-9_-]"), "-")
            .ifBlank { "invoice" }
        return "VEXORA-$safe.pdf"
    }
}
