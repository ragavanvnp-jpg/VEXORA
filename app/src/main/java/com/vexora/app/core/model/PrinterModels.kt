package com.vexora.app.core.model

import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Thermal receipt printing (v1.3.0) - pure logic, unit-tested. */

enum class PrinterConnection(val label: String) {
    NONE("None"), BLUETOOTH("Bluetooth"), WIFI("Wi-Fi (LAN)")
}

enum class PaperWidth(val label: String, val charsPerLine: Int) {
    MM58("58 mm", 32), MM80("80 mm", 48)
}

data class PrinterSettings(
    val connection: PrinterConnection = PrinterConnection.NONE,
    val bluetoothAddress: String = "",
    val bluetoothName: String = "",
    val wifiIp: String = "",
    val wifiPort: Int = 9100,
    val paperWidth: PaperWidth = PaperWidth.MM58,
    val autoPrint: Boolean = false
) {
    val isConfigured: Boolean
        get() = when (connection) {
            PrinterConnection.NONE -> false
            PrinterConnection.BLUETOOTH -> bluetoothAddress.isNotBlank()
            PrinterConnection.WIFI -> PrinterLogic.isValidIp(wifiIp) &&
                PrinterLogic.isValidPort(wifiPort)
        }

    val summary: String
        get() = when (connection) {
            PrinterConnection.NONE -> "No printer"
            PrinterConnection.BLUETOOTH ->
                bluetoothName.ifBlank { bluetoothAddress }.ifBlank { "Bluetooth (not selected)" }
            PrinterConnection.WIFI ->
                if (wifiIp.isBlank()) "Wi-Fi (no IP)" else "$wifiIp:$wifiPort"
        }
}

enum class ReceiptAlign { LEFT, CENTER, RIGHT }

data class ReceiptLine(
    val text: String,
    val align: ReceiptAlign = ReceiptAlign.LEFT,
    val bold: Boolean = false,
    val doubleSize: Boolean = false
)

object PrinterLogic {
    fun isValidIp(ip: String): Boolean {
        val parts = ip.trim().split(".")
        if (parts.size != 4) return false
        return parts.all { part ->
            part.isNotEmpty() && part.length <= 3 && part.all { it.isDigit() } &&
                (part.length == 1 || !part.startsWith("0")) &&
                part.toInt() in 0..255
        }
    }

    fun isValidPort(port: Int): Boolean = port in 1..65535

    /** Thermal printers speak ASCII: fold accents, map symbols, drop the rest. */
    fun sanitize(text: String): String {
        val mapped = text
            .replace("₹", "Rs.")
            .replace("•", "-").replace("·", "-")
            .replace("—", "-").replace("–", "-")
            .replace("“", "\"").replace("”", "\"")
            .replace("‘", "'").replace("’", "'")
            .replace("…", "...")
        val folded = Normalizer.normalize(mapped, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
        return folded.map { ch ->
            when {
                ch == '\n' || ch == '\t' -> ' '
                ch.code in 32..126 -> ch
                else -> '?'
            }
        }.joinToString("").replace(Regex(" {2,}"), " ").trim()
    }

    /** Word-wrap to [width], hard-splitting words longer than the line. */
    fun wrap(text: String, width: Int): List<String> {
        val clean = sanitize(text)
        if (clean.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        var current = ""
        for (rawWord in clean.split(" ")) {
            var word = rawWord
            while (word.length > width) {
                if (current.isNotEmpty()) { lines += current; current = "" }
                lines += word.substring(0, width)
                word = word.substring(width)
            }
            current = when {
                current.isEmpty() -> word
                current.length + 1 + word.length <= width -> "$current $word"
                else -> { lines += current; word }
            }
        }
        if (current.isNotEmpty()) lines += current
        return lines
    }

    /** Left label + right value padded to exactly [width] (value wins if tight). */
    fun twoColumn(left: String, right: String, width: Int): String {
        val r = sanitize(right)
        val maxLeft = (width - r.length - 1).coerceAtLeast(0)
        val l = sanitize(left).take(maxLeft)
        return l + " ".repeat((width - l.length - r.length).coerceAtLeast(1)) + r
    }

    fun divider(width: Int): String = "-".repeat(width)

    fun formatReceiptDate(millis: Long): String =
        if (millis <= 0) "" else SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
            .format(Date(millis))

    /**
     * Full receipt as styled lines for [paper] width. Double-size lines are
     * laid out at half width because the glyphs are twice as wide.
     */
    fun receiptLines(tenant: Tenant, sale: Sale, paper: PaperWidth): List<ReceiptLine> {
        val w = paper.charsPerLine
        val lines = mutableListOf<ReceiptLine>()
        fun center(text: String, bold: Boolean = false, double: Boolean = false) {
            val width = if (double) w / 2 else w
            wrap(text, width).forEach { lines += ReceiptLine(it, ReceiptAlign.CENTER, bold, double) }
        }
        fun left(text: String, bold: Boolean = false) {
            wrap(text, w).forEach { lines += ReceiptLine(it, ReceiptAlign.LEFT, bold) }
        }
        fun row(label: String, value: String, bold: Boolean = false) {
            lines += ReceiptLine(twoColumn(label, value, w), ReceiptAlign.LEFT, bold)
        }

        center(tenant.name.ifBlank { "VEXORA" }, bold = true, double = true)
        center(tenant.businessType.label)
        val place = listOf(tenant.city, tenant.state, tenant.country)
            .map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", ")
        if (place.isNotEmpty()) center(place)
        if (tenant.phone.isNotBlank()) center("Phone: ${tenant.phone}")
        // Tax ID only on tax bills (plain bills show no tax details at all).
        val companyTaxId = sale.companyTaxId.ifBlank { tenant.taxId }
        if (sale.taxApplied && companyTaxId.isNotBlank()) {
            center("${TaxLogic.taxIdLabel(tenant.country)}: $companyTaxId")
        }
        lines += ReceiptLine(divider(w))
        row("Invoice:", sale.invoiceNumber, bold = true)
        val date = formatReceiptDate(sale.createdAtMillis)
        if (date.isNotEmpty()) left(date)
        left("Customer: ${sale.customerName.ifBlank { "Walk-in customer" }}")
        if (sale.taxApplied && sale.customerTaxId.isNotBlank()) {
            left("${TaxLogic.taxIdLabel(tenant.country)}: ${sale.customerTaxId}")
        }
        if (sale.createdByName.isNotBlank()) left("Cashier: ${sale.createdByName}")
        lines += ReceiptLine(divider(w))
        row("Item", "Amount", bold = true)
        sale.lines.forEach { line ->
            left(line.itemName)
            row(
                "  ${InventoryLogic.formatQuantity(line.quantity)} ${line.unit}" +
                    " x ${InventoryLogic.formatMoney(line.price)}",
                InventoryLogic.formatMoney(line.lineTotal)
            )
        }
        lines += ReceiptLine(divider(w))
        row("Subtotal", InventoryLogic.formatMoney(sale.subtotal))
        if (sale.discount > 0) row("Discount", "-" + InventoryLogic.formatMoney(sale.discount))
        TaxLogic.taxBreakupLines(sale, tenant).forEach { (label, amount) ->
            row(label, InventoryLogic.formatMoney(amount))
        }
        // Grand total in double size: lay out at half the character width.
        lines += ReceiptLine(
            twoColumn("TOTAL", InventoryLogic.formatMoney(sale.total), w / 2),
            ReceiptAlign.LEFT, bold = true, doubleSize = true
        )
        if (sale.paymentBreakup.size > 1) {
            row("Paid", InventoryLogic.formatMoney(sale.paidAmount))
            sale.paymentBreakup.forEach {
                row("  " + it.method, InventoryLogic.formatMoney(it.amount))
            }
        } else {
            row("Paid (${sale.paymentMethod})", InventoryLogic.formatMoney(sale.paidAmount))
        }
        if (sale.loyaltyEarned > 0) {
            row("Loyalty points earned", InventoryLogic.formatQuantity(sale.loyaltyEarned))
        }
        if (sale.dueAmount > 0.001) {
            row("Balance due", InventoryLogic.formatMoney(sale.dueAmount), bold = true)
        }
        if (sale.isVoid) center("*** VOID ***", bold = true)
        lines += ReceiptLine(divider(w))
        center("Thank you!")
        center("VEXORA - Your Business. One Smart Platform.")
        return lines
    }

    fun testReceiptLines(tenant: Tenant, paper: PaperWidth): List<ReceiptLine> {
        val w = paper.charsPerLine
        return listOf(
            ReceiptLine(
                wrap(tenant.name.ifBlank { "VEXORA" }, w / 2).firstOrNull() ?: "VEXORA",
                ReceiptAlign.CENTER, bold = true, doubleSize = true
            ),
            ReceiptLine("SMART BUSINESS MANAGEMENT", ReceiptAlign.CENTER),
            ReceiptLine(divider(w)),
            ReceiptLine("Printer test - OK", ReceiptAlign.CENTER, bold = true),
            ReceiptLine(
                "Paper: ${paper.label} (${paper.charsPerLine} chars)",
                ReceiptAlign.CENTER
            ),
            ReceiptLine(divider(w)),
            ReceiptLine("Thank you!", ReceiptAlign.CENTER)
        )
    }

    /** ESC/POS bytes: init, per-line align/bold/size, feed, cut. */
    fun escPosBytes(lines: List<ReceiptLine>): ByteArray {
        val out = mutableListOf<Byte>()
        fun cmd(vararg bytes: Int) = bytes.forEach { out += it.toByte() }
        cmd(0x1B, 0x40) // ESC @ initialize
        lines.forEach { line ->
            cmd(0x1B, 0x61, when (line.align) { // ESC a alignment
                ReceiptAlign.LEFT -> 0
                ReceiptAlign.CENTER -> 1
                ReceiptAlign.RIGHT -> 2
            })
            cmd(0x1B, 0x45, if (line.bold) 1 else 0) // ESC E bold
            cmd(0x1D, 0x21, if (line.doubleSize) 0x11 else 0x00) // GS ! size
            sanitize(line.text).toByteArray(Charsets.US_ASCII).forEach { out += it }
            cmd(0x0A)
        }
        cmd(0x1B, 0x45, 0)
        cmd(0x1D, 0x21, 0x00)
        cmd(0x1B, 0x61, 0)
        cmd(0x1B, 0x64, 4) // ESC d feed 4 lines
        cmd(0x1D, 0x56, 0x42, 0x00) // GS V partial cut
        return out.toByteArray()
    }

    fun receiptBytes(tenant: Tenant, sale: Sale, paper: PaperWidth): ByteArray =
        escPosBytes(receiptLines(tenant, sale, paper))

    fun testBytes(tenant: Tenant, paper: PaperWidth): ByteArray =
        escPosBytes(testReceiptLines(tenant, paper))

    /** Plain text report (day closing) as ESC/POS bytes. */
    fun plainTextBytes(text: String, paper: PaperWidth): ByteArray =
        escPosBytes(text.lines().flatMap { wrap(it, paper.charsPerLine) }
            .map { ReceiptLine(it) })
}
