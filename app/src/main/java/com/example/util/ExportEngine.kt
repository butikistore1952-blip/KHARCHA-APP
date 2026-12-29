package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.db.CategoryEntity
import com.example.data.db.FinancialAccountEntity
import com.example.data.model.CurrencyOption
import com.example.data.model.PaymentMethod
import com.example.data.prefs.AppPreferences
import com.example.data.repo.FinancialReportData
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExportEngine {

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private fun uriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun buildWhatsAppTextSummary(
        report: FinancialReportData,
        prefs: AppPreferences
    ): String {
        val currency = prefs.currency
        val sb = StringBuilder()
        sb.appendLine("*${report.title}*")
        if (prefs.businessName.isNotBlank() && report.scopeFilter.name != "PERSONAL") {
            sb.appendLine(prefs.businessName)
        }
        sb.appendLine("Period: ${report.periodLabel}")
        sb.appendLine()
        sb.appendLine("Total Income: ${MoneyFormatter.formatCents(report.totalIncomeCents, currency)}")
        sb.appendLine("Total Expenses: ${MoneyFormatter.formatCents(report.totalExpenseCents, currency)}")
        sb.appendLine("Remaining Balance: ${MoneyFormatter.formatCents(report.netSavingsCents, currency)}")
        sb.appendLine("Closing Account Balance: ${MoneyFormatter.formatCents(report.closingBalanceCents, currency)}")
        if (report.categoryBreakdown.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("*Category Breakdown:*")
            report.categoryBreakdown.take(10).forEach { cat ->
                sb.appendLine("• ${cat.name}: ${MoneyFormatter.formatCents(cat.amountCents, currency)} (${cat.percentage.toInt()}%)")
            }
        }
        sb.appendLine()
        sb.append("_${prefs.whatsappSignature}_")
        return sb.toString()
    }

    /**
     * Generates a professional A4 PDF report with summary KPIs, vector bar chart,
     * category breakdown, payment method totals, detailed ledger rows, header/footer,
     * and automatic page breaks.
     */
    fun generatePdf(
        context: Context,
        report: FinancialReportData,
        categories: List<CategoryEntity>,
        accounts: List<FinancialAccountEntity>,
        prefs: AppPreferences,
        landscape: Boolean = prefs.pdfLandscape
    ): File {
        val pageWidth = if (landscape) 842 else 595 // A4 points @ 72dpi
        val pageHeight = if (landscape) 595 else 842
        val margin = 32f
        val contentWidth = pageWidth - margin * 2f
        val currency = prefs.currency
        val catMap = categories.associateBy { it.id }
        val accMap = accounts.associateBy { it.id }

        val pdf = PdfDocument()
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin

        val emerald = Color.rgb(11, 79, 62)
        val slate = Color.rgb(17, 27, 24)
        val muted = Color.rgb(90, 105, 100)
        val coral = Color.rgb(198, 61, 47)
        val mintBg = Color.rgb(236, 245, 241)
        val lightLine = Color.rgb(218, 226, 223)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 255, 255, 255)
            textSize = 10f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emerald
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate
            textSize = 8.5f
        }
        val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 7.5f
        }
        val linePaint = Paint().apply {
            color = lightLine
            strokeWidth = 0.8f
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        fun drawFooter(c: Canvas, pNum: Int) {
            c.drawLine(margin, pageHeight - 28f, pageWidth - margin, pageHeight - 28f, linePaint)
            c.drawText(prefs.reportFooterNote, margin, pageHeight - 15f, mutedPaint)
            val label = "Page $pNum"
            c.drawText(label, pageWidth - margin - mutedPaint.measureText(label), pageHeight - 15f, mutedPaint)
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - 40f) {
                drawFooter(canvas, pageNum)
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = margin
                // Mini continuation header
                canvas.drawText("Smart Expense Pro  •  ${report.title}  •  ${report.periodLabel}", margin, y + 10f, mutedPaint)
                y += 18f
                canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
                y += 12f
            }
        }

        // Top Branded Header Banner
        fillPaint.color = emerald
        canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + 72f), 8f, 8f, fillPaint)
        canvas.drawText("SMART EXPENSE PRO", margin + 16f, y + 24f, subPaint)
        canvas.drawText(report.title, margin + 16f, y + 45f, titlePaint)
        val metaText = "${report.periodLabel}   |   Generated: ${MoneyFormatter.formatDateTime(report.generatedAtMillis, prefs.dateFormatPattern, prefs.use24HourTime)}"
        canvas.drawText(metaText, margin + 16f, y + 61f, subPaint)
        if (prefs.businessName.isNotBlank() && report.scopeFilter.name != "PERSONAL") {
            val bw = subPaint.measureText(prefs.businessName)
            canvas.drawText(prefs.businessName, pageWidth - margin - 16f - bw, y + 24f, subPaint)
        }
        y += 86f

        // KPI Summary Strip (5 cards)
        val cards = listOf(
            Triple("OPENING BALANCE", MoneyFormatter.formatCents(report.openingBalanceCents, currency), slate),
            Triple("TOTAL INCOME", MoneyFormatter.formatCents(report.totalIncomeCents, currency), emerald),
            Triple("TOTAL EXPENSES", MoneyFormatter.formatCents(report.totalExpenseCents, currency), coral),
            Triple("NET SAVINGS", MoneyFormatter.formatCents(report.netSavingsCents, currency), if (report.netSavingsCents >= 0) emerald else coral),
            Triple("CLOSING BALANCE", MoneyFormatter.formatCents(report.closingBalanceCents, currency), slate)
        )
        val gap = 6f
        val cardW = (contentWidth - gap * 4f) / 5f
        cards.forEachIndexed { idx, (label, value, vColor) ->
            val left = margin + idx * (cardW + gap)
            fillPaint.color = mintBg
            canvas.drawRoundRect(RectF(left, y, left + cardW, y + 46f), 6f, 6f, fillPaint)
            canvas.drawText(label, left + 7f, y + 16f, Paint(mutedPaint).apply { textSize = 6.5f })
            val vp = Paint(bodyBoldPaint).apply { color = vColor; textSize = if (landscape) 10.5f else 9f }
            canvas.drawText(value, left + 7f, y + 34f, vp)
        }
        y += 62f

        // Category Bar Chart & Breakdown
        if (report.categoryBreakdown.isNotEmpty()) {
            ensureSpace(120f)
            canvas.drawText("Category Breakdown", margin, y, sectionPaint)
            y += 14f
            val maxVal = report.categoryBreakdown.maxOf { it.amountCents }.coerceAtLeast(1L)
            report.categoryBreakdown.take(10).forEach { cat ->
                ensureSpace(18f)
                val barMaxW = contentWidth * 0.42f
                val nameX = margin
                val barX = margin + contentWidth * 0.34f
                val valX = pageWidth - margin
                canvas.drawText(cat.name.take(26), nameX, y + 10f, bodyPaint)
                if (prefs.showChartInPdf) {
                    fillPaint.color = Color.rgb(232, 238, 235)
                    canvas.drawRoundRect(RectF(barX, y + 2f, barX + barMaxW, y + 11f), 4f, 4f, fillPaint)
                    fillPaint.color = cat.colorHex.toInt()
                    val bw = (cat.amountCents.toFloat() / maxVal.toFloat()) * barMaxW
                    canvas.drawRoundRect(RectF(barX, y + 2f, barX + bw.coerceAtLeast(2f), y + 11f), 4f, 4f, fillPaint)
                }
                val rightText = "${MoneyFormatter.formatCents(cat.amountCents, currency)} (${cat.percentage.toInt()}%)"
                canvas.drawText(rightText, valX - bodyBoldPaint.measureText(rightText), y + 10f, bodyBoldPaint)
                y += 16f
            }
            y += 10f
        }

        // Payment Method Summary
        if (report.paymentMethodBreakdown.isNotEmpty()) {
            ensureSpace(50f)
            canvas.drawText("Payment Methods", margin, y, sectionPaint)
            y += 14f
            val rowText = report.paymentMethodBreakdown.joinToString("   •   ") {
                "${it.first}: ${MoneyFormatter.formatCents(it.second, currency)}"
            }
            canvas.drawText(rowText.take(if (landscape) 140 else 95), margin, y + 6f, bodyPaint)
            y += 22f
        }

        // Detailed Transactions Table
        ensureSpace(46f)
        canvas.drawText("Detailed Transactions (${report.transactions.size})", margin, y, sectionPaint)
        y += 10f

        val colDate = margin
        val colTitle = margin + (if (landscape) 85f else 66f)
        val colCat = margin + (if (landscape) 265f else 188f)
        val colAcc = margin + (if (landscape) 390f else 282f)
        val colMethod = margin + (if (landscape) 520f else 366f)
        val colStaff = margin + (if (landscape) 620f else 425f)
        val colAmount = pageWidth - margin

        fillPaint.color = emerald
        canvas.drawRect(margin, y, pageWidth - margin, y + 18f, fillPaint)
        val hdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 7.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("DATE", colDate + 4f, y + 12f, hdrPaint)
        canvas.drawText("TITLE / PARTY", colTitle, y + 12f, hdrPaint)
        canvas.drawText("CATEGORY", colCat, y + 12f, hdrPaint)
        canvas.drawText("ACCOUNT", colAcc, y + 12f, hdrPaint)
        canvas.drawText("METHOD", colMethod, y + 12f, hdrPaint)
        if (landscape) canvas.drawText("STAFF", colStaff, y + 12f, hdrPaint)
        canvas.drawText("AMOUNT", colAmount - hdrPaint.measureText("AMOUNT") - 4f, y + 12f, hdrPaint)
        y += 18f

        if (report.transactions.isEmpty()) {
            canvas.drawText("No transactions recorded for the selected period and filters.", margin + 6f, y + 16f, mutedPaint)
            y += 28f
        } else {
            report.transactions.forEachIndexed { index, tx ->
                ensureSpace(18f)
                if (index % 2 == 1) {
                    fillPaint.color = Color.rgb(245, 248, 247)
                    canvas.drawRect(margin, y, pageWidth - margin, y + 16f, fillPaint)
                }
                val dateStr = MoneyFormatter.formatDate(tx.dateEpochMillis, "dd/MM/yyyy")
                val catName = tx.categoryId?.let { catMap[it]?.name } ?: tx.type
                val accName = accMap[tx.accountId]?.name ?: "-"
                val payLabel = runCatching { PaymentMethod.valueOf(tx.paymentMethod).label }.getOrDefault(tx.paymentMethod)
                val titleDisp = if (tx.partyName.isNotBlank()) "${tx.title} (${tx.partyName})" else tx.title
                val amtStr = MoneyFormatter.formatCents(
                    if (tx.type == "EXPENSE") -tx.amountCents else tx.amountCents,
                    currency
                )
                val amtPaint = Paint(bodyBoldPaint).apply {
                    textSize = 7.5f
                    color = when (tx.type) {
                        "INCOME" -> emerald
                        "EXPENSE" -> coral
                        else -> Color.rgb(40, 100, 168)
                    }
                }
                val rowPaint = Paint(bodyPaint).apply { textSize = 7.5f }
                canvas.drawText(dateStr, colDate + 4f, y + 11f, rowPaint)
                canvas.drawText(titleDisp.take(if (landscape) 34 else 24), colTitle, y + 11f, rowPaint)
                canvas.drawText(catName.take(if (landscape) 24 else 17), colCat, y + 11f, rowPaint)
                canvas.drawText(accName.take(if (landscape) 22 else 15), colAcc, y + 11f, rowPaint)
                canvas.drawText(payLabel.take(12), colMethod, y + 11f, rowPaint)
                if (landscape) canvas.drawText(tx.createdByStaffName.take(16), colStaff, y + 11f, rowPaint)
                canvas.drawText(amtStr, colAmount - amtPaint.measureText(amtStr) - 4f, y + 11f, amtPaint)
                y += 16f
            }
        }

        // Final Totals Row
        ensureSpace(24f)
        fillPaint.color = mintBg
        canvas.drawRect(margin, y, pageWidth - margin, y + 20f, fillPaint)
        val totalSummary = "Totals — Income: ${MoneyFormatter.formatCents(report.totalIncomeCents, currency)}   |   Expenses: ${MoneyFormatter.formatCents(report.totalExpenseCents, currency)}   |   Net: ${MoneyFormatter.formatCents(report.netSavingsCents, currency)}"
        canvas.drawText(totalSummary, margin + 6f, y + 13f, bodyBoldPaint)

        drawFooter(canvas, pageNum)
        pdf.finishPage(page)

        val safeName = report.title.replace(Regex("[^a-zA-Z0-9]+"), "_").lowercase()
        val outFile = File(exportsDir(context), "${safeName}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    /**
     * Generates a standards-compliant RFC 4180 CSV file with UTF-8 BOM for Excel.
     */
    fun generateCsv(
        context: Context,
        report: FinancialReportData,
        categories: List<CategoryEntity>,
        accounts: List<FinancialAccountEntity>,
        currency: CurrencyOption
    ): File {
        val catMap = categories.associateBy { it.id }
        val accMap = accounts.associateBy { it.id }
        fun esc(s: String): String = "\"${s.replace("\"", "\"\"")}\""

        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM for Excel
        sb.appendLine("Date,Type,Scope,Title,Category,Subcategory,Account,Payment Method,Party/Supplier/Customer,Reference,Staff,Status,Amount (${currency.code}),Notes")
        report.transactions.forEach { tx ->
            val dateStr = MoneyFormatter.formatDate(tx.dateEpochMillis, "yyyy-MM-dd")
            val cat = tx.categoryId?.let { catMap[it]?.name } ?: ""
            val acc = accMap[tx.accountId]?.name ?: ""
            val method = runCatching { PaymentMethod.valueOf(tx.paymentMethod).label }.getOrDefault(tx.paymentMethod)
            val status = if (tx.isOutstanding) "Outstanding" else "Settled"
            val signed = if (tx.type == "EXPENSE") -tx.amountCents else tx.amountCents
            sb.appendLine(
                listOf(
                    esc(dateStr), esc(tx.type), esc(tx.scope), esc(tx.title),
                    esc(cat), esc(tx.subcategoryName), esc(acc), esc(method),
                    esc(tx.partyName), esc(tx.referenceNumber), esc(tx.createdByStaffName),
                    esc(status), MoneyFormatter.centsToPlainDecimal(signed), esc(tx.notes)
                ).joinToString(",")
            )
        }
        sb.appendLine()
        sb.appendLine("SUMMARY,Income,,,,,,,,,,,${MoneyFormatter.centsToPlainDecimal(report.totalIncomeCents)},")
        sb.appendLine("SUMMARY,Expenses,,,,,,,,,,,${MoneyFormatter.centsToPlainDecimal(report.totalExpenseCents)},")
        sb.appendLine("SUMMARY,Net Savings,,,,,,,,,,,${MoneyFormatter.centsToPlainDecimal(report.netSavingsCents)},")

        val outFile = File(exportsDir(context), "smart_expense_report_${System.currentTimeMillis()}.csv")
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        return outFile
    }

    /**
     * Generates a genuine Microsoft Excel .xlsx OOXML workbook using standard ZipOutputStream
     * with column headings, numeric cells, currency formatting, and SUM totals formula.
     */
    fun generateXlsx(
        context: Context,
        report: FinancialReportData,
        categories: List<CategoryEntity>,
        accounts: List<FinancialAccountEntity>,
        currency: CurrencyOption
    ): File {
        val catMap = categories.associateBy { it.id }
        val accMap = accounts.associateBy { it.id }
        fun xmlEsc(s: String): String = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

        val headers = listOf("Date", "Type", "Scope", "Title", "Category", "Account", "Payment Method", "Party", "Reference", "Staff", "Amount (${currency.code})", "Notes")
        val rowsXml = StringBuilder()

        // Title Row 1
        rowsXml.append("""<row r="1"><c r="A1" t="inlineStr" s="1"><is><t>${xmlEsc(report.title + " - " + report.periodLabel)}</t></is></c></row>""")

        // Header Row 3
        rowsXml.append("""<row r="3">""")
        headers.forEachIndexed { idx, h ->
            val col = ('A' + idx).toString()
            rowsXml.append("""<c r="${col}3" t="inlineStr" s="1"><is><t>${xmlEsc(h)}</t></is></c>""")
        }
        rowsXml.append("</row>")

        val startDataRow = 4
        report.transactions.forEachIndexed { i, tx ->
            val r = startDataRow + i
            val dateStr = MoneyFormatter.formatDate(tx.dateEpochMillis, "yyyy-MM-dd")
            val cat = tx.categoryId?.let { catMap[it]?.name } ?: tx.type
            val acc = accMap[tx.accountId]?.name ?: ""
            val pay = runCatching { PaymentMethod.valueOf(tx.paymentMethod).label }.getOrDefault(tx.paymentMethod)
            val signed = if (tx.type == "EXPENSE") -tx.amountCents else tx.amountCents
            val numVal = MoneyFormatter.centsToPlainDecimal(signed)

            val textCols = listOf(dateStr, tx.type, tx.scope, tx.title, cat, acc, pay, tx.partyName, tx.referenceNumber, tx.createdByStaffName)
            rowsXml.append("""<row r="$r">""")
            textCols.forEachIndexed { cIdx, v ->
                val col = ('A' + cIdx).toString()
                rowsXml.append("""<c r="$col$r" t="inlineStr"><is><t>${xmlEsc(v)}</t></is></c>""")
            }
            rowsXml.append("""<c r="K$r" s="2"><v>$numVal</v></c>""")
            rowsXml.append("""<c r="L$r" t="inlineStr"><is><t>${xmlEsc(tx.notes)}</t></is></c>""")
            rowsXml.append("</row>")
        }

        val lastDataRow = (startDataRow + report.transactions.size - 1).coerceAtLeast(startDataRow)
        val totalRow = lastDataRow + 2
        rowsXml.append("""<row r="$totalRow">""")
        rowsXml.append("""<c r="J$totalRow" t="inlineStr" s="1"><is><t>NET TOTAL</t></is></c>""")
        rowsXml.append("""<c r="K$totalRow" s="3"><f>SUM(K$startDataRow:K$lastDataRow)</f><v>${MoneyFormatter.centsToPlainDecimal(report.netSavingsCents)}</v></c>""")
        rowsXml.append("</row>")
        rowsXml.append("""<row r="${totalRow + 1}"><c r="J${totalRow + 1}" t="inlineStr" s="1"><is><t>TOTAL INCOME</t></is></c><c r="K${totalRow + 1}" s="2"><v>${MoneyFormatter.centsToPlainDecimal(report.totalIncomeCents)}</v></c></row>""")
        rowsXml.append("""<row r="${totalRow + 2}"><c r="J${totalRow + 2}" t="inlineStr" s="1"><is><t>TOTAL EXPENSES</t></is></c><c r="K${totalRow + 2}" s="2"><v>${MoneyFormatter.centsToPlainDecimal(report.totalExpenseCents)}</v></c></row>""")

        val sheetXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <cols>
    <col min="1" max="1" width="13" customWidth="1"/>
    <col min="2" max="3" width="11" customWidth="1"/>
    <col min="4" max="4" width="26" customWidth="1"/>
    <col min="5" max="7" width="18" customWidth="1"/>
    <col min="8" max="10" width="16" customWidth="1"/>
    <col min="11" max="11" width="15" customWidth="1"/>
    <col min="12" max="12" width="28" customWidth="1"/>
  </cols>
  <sheetData>$rowsXml</sheetData>
</worksheet>"""

        val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="10"/><name val="Calibri"/></font>
    <font><b/><sz val="10"/><name val="Calibri"/></font>
  </fonts>
  <fills count="2">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
  </fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="4">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
    <xf numFmtId="4" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
    <xf numFmtId="4" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1" applyNumberFormat="1"/>
  </cellXfs>
</styleSheet>"""

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="Financial Report" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""

        val wbRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

        val outFile = File(exportsDir(context), "smart_expense_report_${System.currentTimeMillis()}.xlsx")
        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun addEntry(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            addEntry("[Content_Types].xml", contentTypes)
            addEntry("_rels/.rels", rootRels)
            addEntry("xl/workbook.xml", workbookXml)
            addEntry("xl/_rels/workbook.xml.rels", wbRels)
            addEntry("xl/styles.xml", stylesXml)
            addEntry("xl/worksheets/sheet1.xml", sheetXml)
        }
        return outFile
    }

    fun shareTextViaWhatsApp(context: Context, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            `package` = "com.whatsapp"
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val chooser = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                },
                "Share report summary"
            )
            context.startActivity(chooser)
        }
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String, preferWhatsApp: Boolean = false) {
        val uri = uriForFile(context, file)
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (preferWhatsApp) {
            try {
                baseIntent.`package` = "com.whatsapp"
                context.startActivity(baseIntent)
                return
            } catch (_: Exception) {
                baseIntent.`package` = null
            }
        }
        context.startActivity(Intent.createChooser(baseIntent, title))
    }

    fun openEmailDraftWithAttachments(
        context: Context,
        recipients: List<String>,
        subject: String,
        body: String,
        files: List<File>
    ) {
        val uris = ArrayList(files.map { uriForFile(context, it) })
        val intent = if (uris.size <= 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "message/rfc822"
                putExtra(Intent.EXTRA_EMAIL, recipients.toTypedArray())
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                if (uris.size == 1) {
                    putExtra(Intent.EXTRA_STREAM, uris[0])
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "message/rfc822"
                putExtra(Intent.EXTRA_EMAIL, recipients.toTypedArray())
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        context.startActivity(Intent.createChooser(intent, "Open email draft"))
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String, landscape: Boolean = false) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (destination == null) {
                    callback?.onWriteFailed("Invalid print destination")
                    return
                }
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }

        val mediaSize = if (landscape) PrintAttributes.MediaSize.ISO_A4.asLandscape()
        else PrintAttributes.MediaSize.ISO_A4.asPortrait()
        val attrs = PrintAttributes.Builder()
            .setMediaSize(mediaSize)
            .build()
        printManager.print(jobName, adapter, attrs)
    }
}
