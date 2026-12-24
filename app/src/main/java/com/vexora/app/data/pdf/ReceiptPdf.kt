package com.vexora.app.data.pdf

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.vexora.app.R
import com.vexora.app.core.model.InventoryLogic
import com.vexora.app.core.model.PdfLogic
import com.vexora.app.core.model.Sale
import com.vexora.app.core.model.TaxLogic
import com.vexora.app.core.model.Tenant
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Professional A4 PDF invoice (v1.6.0), drawn with Android PdfDocument -
 * no external dependencies. Navy/gold VEXORA branding, items table with
 * alternating shading, tax breakup, highlighted grand total, VOID badge,
 * multi-page when there are many items. Layout numbers come from
 * [PdfLogic] so pagination is unit-tested.
 */
object ReceiptPdf {

    private val NAVY = Color.rgb(4, 20, 46)
    private val NAVY_LIGHT = Color.rgb(10, 46, 99)
    private val GOLD = Color.rgb(212, 175, 55)
    private val BLUE = Color.rgb(0, 102, 255)
    private val INK = Color.rgb(11, 27, 51)
    private val MUTED = Color.rgb(91, 107, 130)
    private val SILVER = Color.rgb(199, 210, 224)
    private val ROW_ALT = Color.rgb(243, 246, 252)
    private val RED = Color.rgb(198, 40, 40)
    private val GREEN = Color.rgb(27, 122, 67)

    /** Generates the PDF into cacheDir/receipts and returns the file. */
    suspend fun generate(context: Context, tenant: Tenant, sale: Sale): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
            val file = File(dir, PdfLogic.pdfFileName(sale.invoiceNumber))
            val document = PdfDocument()
            try {
                val totals = PdfLogic.totalsLines(sale, tenant)
                val pages = PdfLogic.planPages(sale.lines.map { it.itemName }, totals.size)
                pages.forEachIndexed { pageIndex, range ->
                    val pageInfo = PdfDocument.PageInfo.Builder(
                        PdfLogic.PAGE_WIDTH, PdfLogic.PAGE_HEIGHT, pageIndex + 1
                    ).create()
                    val page = document.startPage(pageInfo)
                    drawPage(
                        context, page.canvas, tenant, sale, totals,
                        range, pageIndex, pages.size
                    )
                    document.finishPage(page)
                }
                FileOutputStream(file).use { document.writeTo(it) }
            } finally {
                document.close()
            }
            file
        }

    /** Shares the generated PDF via FileProvider (WhatsApp, email, Drive...). */
    fun share(context: Context, file: File, invoiceNumber: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context, context.packageName + ".fileprovider", file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Invoice $invoiceNumber")
            putExtra(Intent.EXTRA_TEXT, "Invoice $invoiceNumber")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    private fun paint(
        color: Int, size: Float, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT
    ) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        textAlign = align
        typeface = if (bold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        else Typeface.DEFAULT
    }

    private fun drawPage(
        context: Context, canvas: Canvas, tenant: Tenant, sale: Sale,
        totals: List<PdfLogic.TotalsLine>, range: IntRange,
        pageIndex: Int, pageCount: Int
    ) {
        val margin = PdfLogic.MARGIN.toFloat()
        val right = (PdfLogic.PAGE_WIDTH - PdfLogic.MARGIN).toFloat()
        val width = PdfLogic.PAGE_WIDTH.toFloat()
        canvas.drawColor(Color.WHITE)

        var y: Float
        if (pageIndex == 0) {
            // ---- Navy branding header ----
            canvas.drawRect(0f, 0f, width, PdfLogic.HEADER_HEIGHT.toFloat(), paint(NAVY, 1f))
            canvas.drawRect(
                0f, PdfLogic.HEADER_HEIGHT.toFloat(), width,
                PdfLogic.HEADER_HEIGHT + 4f, paint(GOLD, 1f)
            )
            // Logo mark
            try {
                val bitmap = BitmapFactory.decodeResource(
                    context.resources, R.drawable.vexora_mark
                )
                if (bitmap != null) {
                    canvas.drawBitmap(
                        bitmap, null,
                        RectF(margin, 18f, margin + 60f, 78f), Paint(Paint.FILTER_BITMAP_FLAG)
                    )
                }
            } catch (e: Exception) {
                // Logo is decorative; invoice still generates without it.
            }
            val textX = margin + 74f
            canvas.drawText(tenant.name, textX, 40f, paint(Color.WHITE, 19f, bold = true))
            val sub = listOf(
                tenant.businessType.label,
                listOf(tenant.city, tenant.state, tenant.country)
                    .filter { it.isNotBlank() }.joinToString(", ")
            ).filter { it.isNotBlank() }.joinToString("  •  ")
            canvas.drawText(sub, textX, 58f, paint(SILVER, 10.5f))
            val contact = mutableListOf<String>()
            if (tenant.phone.isNotBlank()) contact += tenant.phone
            val companyTaxId = sale.companyTaxId.ifBlank { tenant.taxId }
            if (sale.taxApplied && companyTaxId.isNotBlank()) {
                contact += "${TaxLogic.taxIdLabel(tenant.country)}: $companyTaxId"
            }
            if (contact.isNotEmpty()) {
                canvas.drawText(contact.joinToString("  •  "), textX, 75f, paint(SILVER, 10.5f))
            }
            // Right side: brand + document type
            canvas.drawText("VEXORA", right, 40f, paint(GOLD, 17f, bold = true, Paint.Align.RIGHT))
            canvas.drawText(
                if (sale.taxApplied) "TAX INVOICE" else "INVOICE",
                right, 60f, paint(Color.WHITE, 12f, bold = true, Paint.Align.RIGHT)
            )
            y = PdfLogic.HEADER_HEIGHT + 34f

            // ---- Invoice meta ----
            canvas.drawText(sale.invoiceNumber, margin, y, paint(NAVY, 16f, bold = true))
            val status = when {
                sale.isVoid -> "VOID" to RED
                sale.dueAmount > 0.001 -> "DUE" to RED
                else -> "PAID" to GREEN
            }
            canvas.drawText(
                status.first, right, y,
                paint(status.second, 13f, bold = true, Paint.Align.RIGHT)
            )
            y += 20f
            val dateText = if (sale.createdAtMillis > 0) {
                SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
                    .format(Date(sale.createdAtMillis))
            } else "—"
            canvas.drawText(dateText, margin, y, paint(MUTED, 11f))
            y += 18f
            canvas.drawText(
                "Customer: ${sale.customerName}", margin, y, paint(INK, 11.5f, bold = true)
            )
            if (sale.createdByName.isNotBlank()) {
                canvas.drawText(
                    "Billed by ${sale.createdByName}", right, y,
                    paint(MUTED, 11f, align = Paint.Align.RIGHT)
                )
            }
            y += 16f
            if (sale.taxApplied && sale.customerTaxId.isNotBlank()) {
                canvas.drawText(
                    "${TaxLogic.taxIdLabel(tenant.country)}: ${sale.customerTaxId}",
                    margin, y, paint(MUTED, 11f)
                )
            }
            y = (PdfLogic.HEADER_HEIGHT + PdfLogic.META_HEIGHT).toFloat()
        } else {
            // ---- Continuation header ----
            canvas.drawRect(0f, 0f, width, 52f, paint(NAVY, 1f))
            canvas.drawRect(0f, 52f, width, 55f, paint(GOLD, 1f))
            canvas.drawText(
                "${tenant.name}  •  ${sale.invoiceNumber} (continued)",
                margin, 34f, paint(Color.WHITE, 12f, bold = true)
            )
            canvas.drawText("VEXORA", right, 34f, paint(GOLD, 12f, bold = true, Paint.Align.RIGHT))
            y = 64f
        }

        // ---- Items table ----
        val colQty = margin + 268f
        val colPrice = margin + 348f
        val colTax = margin + 418f
        canvas.drawRect(
            margin, y, right, y + PdfLogic.TABLE_HEADER_HEIGHT,
            paint(NAVY_LIGHT, 1f)
        )
        val headY = y + 17f
        canvas.drawText("Item", margin + 10f, headY, paint(Color.WHITE, 10.5f, bold = true))
        canvas.drawText("Qty", colQty, headY, paint(Color.WHITE, 10.5f, bold = true, Paint.Align.RIGHT))
        canvas.drawText("Price", colPrice, headY, paint(Color.WHITE, 10.5f, bold = true, Paint.Align.RIGHT))
        canvas.drawText("Tax %", colTax, headY, paint(Color.WHITE, 10.5f, bold = true, Paint.Align.RIGHT))
        canvas.drawText("Amount", right - 10f, headY, paint(Color.WHITE, 10.5f, bold = true, Paint.Align.RIGHT))
        y += PdfLogic.TABLE_HEADER_HEIGHT

        var rowIndex = 0
        for (i in range) {
            val line = sale.lines[i]
            val rowH = PdfLogic.rowHeight(line.itemName).toFloat()
            if (rowIndex % 2 == 1) {
                canvas.drawRect(margin, y, right, y + rowH, paint(ROW_ALT, 1f))
            }
            val namePaint = paint(INK, 10.5f)
            wrapText(line.itemName, namePaint, 248f).take(3)
                .forEachIndexed { lineNo, text ->
                    canvas.drawText(text, margin + 10f, y + 16f + lineNo * 13f, namePaint)
                }
            val baseY = y + 16f
            canvas.drawText(
                "${InventoryLogic.formatQuantity(line.quantity)} ${line.unit}",
                colQty, baseY, paint(INK, 10.5f, align = Paint.Align.RIGHT)
            )
            canvas.drawText(
                InventoryLogic.formatMoney(line.price), colPrice, baseY,
                paint(INK, 10.5f, align = Paint.Align.RIGHT)
            )
            canvas.drawText(
                if (sale.taxApplied && line.taxRate > 0)
                    InventoryLogic.formatQuantity(line.taxRate) + "%" else "—",
                colTax, baseY, paint(MUTED, 10.5f, align = Paint.Align.RIGHT)
            )
            canvas.drawText(
                InventoryLogic.formatMoney(line.lineTotal), right - 10f, baseY,
                paint(INK, 10.5f, bold = true, align = Paint.Align.RIGHT)
            )
            y += rowH
            rowIndex++
        }
        canvas.drawLine(margin, y, right, y, paint(SILVER, 1f).apply { strokeWidth = 1f })

        // ---- Totals (last page only) ----
        if (pageIndex == pageCount - 1) {
            y += 14f
            val totalsLeft = right - 230f
            totals.forEach { row ->
                y += PdfLogic.TOTALS_LINE_HEIGHT
                val color = if (row.bold) RED else MUTED
                canvas.drawText(row.label, totalsLeft, y, paint(color, 11.5f, bold = row.bold))
                canvas.drawText(
                    InventoryLogic.formatMoney(row.amount), right - 10f, y,
                    paint(if (row.bold) RED else INK, 11.5f, bold = row.bold, Paint.Align.RIGHT)
                )
            }
            y += 10f
            // Grand total highlighted band
            canvas.drawRect(totalsLeft, y, right, y + PdfLogic.GRAND_TOTAL_HEIGHT, paint(NAVY, 1f))
            canvas.drawText(
                "GRAND TOTAL", totalsLeft + 12f, y + 22f,
                paint(GOLD, 12f, bold = true)
            )
            canvas.drawText(
                InventoryLogic.formatMoney(sale.total), right - 12f, y + 23f,
                paint(Color.WHITE, 15f, bold = true, Paint.Align.RIGHT)
            )
            y += PdfLogic.GRAND_TOTAL_HEIGHT
        }

        // ---- VOID watermark ----
        if (sale.isVoid) {
            canvas.save()
            canvas.rotate(-24f, width / 2, PdfLogic.PAGE_HEIGHT / 2f)
            canvas.drawText(
                "VOID", width / 2, PdfLogic.PAGE_HEIGHT / 2f,
                paint(Color.argb(46, 198, 40, 40), 110f, bold = true, Paint.Align.CENTER)
            )
            canvas.restore()
        }

        // ---- Footer ----
        val footerY = PdfLogic.PAGE_HEIGHT - 30f
        canvas.drawLine(margin, footerY - 16f, right, footerY - 16f,
            paint(SILVER, 1f).apply { strokeWidth = 1f })
        canvas.drawText("Thank you!", margin, footerY, paint(NAVY, 11f, bold = true))
        canvas.drawText(
            "Powered by VEXORA — Smart Business Management" +
                if (pageCount > 1) "  •  Page ${pageIndex + 1} of $pageCount" else "",
            right, footerY, paint(MUTED, 9.5f, align = Paint.Align.RIGHT)
        )
    }

    /** Simple word wrap by measured width. */
    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return listOf("")
        val lines = mutableListOf<String>()
        var current = ""
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth || current.isEmpty()) {
                current = candidate
            } else {
                lines += current
                current = word
            }
        }
        if (current.isNotEmpty()) lines += current
        return lines
    }
}
