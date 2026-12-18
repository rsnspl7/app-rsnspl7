package com.example.export

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.GstCalculator
import com.example.data.MonthSummary
import com.example.data.SaleEntry
import com.example.data.SellerProfile
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExcelExportWriter {
    const val XLSX_MIME_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    const val CSV_MIME_TYPE = "text/csv"

    fun buildFileName(monthKey: String, businessName: String, extension: String): String {
        val slug = businessName
            .ifBlank { "TeaGST" }
            .replace(Regex("[^a-zA-Z0-9]+"), "_")
            .trim('_')
            .take(24)
            .ifBlank { "TeaGST" }
        val monthSlug = GstCalculator.formatMonthShortFileSlug(monthKey)
        return "${slug}_GST_Sales_${monthSlug}.$extension"
    }

    fun writeXlsxToCache(
        context: Context,
        monthKey: String,
        entries: List<SaleEntry>,
        profile: SellerProfile?,
    ): Pair<File, Uri> {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = buildFileName(monthKey, profile?.businessName.orEmpty(), "xlsx")
        val file = File(exportDir, fileName)
        FileOutputStream(file).use { out ->
            writeXlsx(out, monthKey, entries, profile)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return file to uri
    }

    fun writeCsvToCache(
        context: Context,
        monthKey: String,
        entries: List<SaleEntry>,
        profile: SellerProfile?,
    ): Pair<File, Uri> {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = buildFileName(monthKey, profile?.businessName.orEmpty(), "csv")
        val file = File(exportDir, fileName)
        FileOutputStream(file).use { out ->
            writeCsv(out, monthKey, entries, profile)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return file to uri
    }

    fun writeXlsx(
        outputStream: OutputStream,
        monthKey: String,
        entries: List<SaleEntry>,
        profile: SellerProfile?,
    ) {
        val summary = GstCalculator.computeSummary(entries)
        ZipOutputStream(outputStream).use { zip ->
            addZipEntry(zip, "[Content_Types].xml", contentTypesXml())
            addZipEntry(zip, "_rels/.rels", rootRelsXml())
            addZipEntry(zip, "xl/workbook.xml", workbookXml())
            addZipEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml())
            addZipEntry(zip, "xl/styles.xml", stylesXml())
            addZipEntry(zip, "xl/worksheets/sheet1.xml", salesRegisterSheetXml(monthKey, entries, summary, profile))
            addZipEntry(zip, "xl/worksheets/sheet2.xml", gstSummarySheetXml(monthKey, entries, summary, profile))
        }
    }

    fun writeCsv(
        outputStream: OutputStream,
        monthKey: String,
        entries: List<SaleEntry>,
        profile: SellerProfile?,
    ) {
        val summary = GstCalculator.computeSummary(entries)
        val sb = StringBuilder()
        // UTF-8 BOM for clean Excel import of ₹ symbol
        sb.append('\uFEFF')
        val seller = profile?.businessName?.ifBlank { "Tea Leaf Seller" } ?: "Tea Leaf Seller"
        val gstin = profile?.gstin.orEmpty()
        sb.appendLine("${csvCell("TeaGST Monthly Sales Register")},${csvCell(GstCalculator.formatMonthTitle(monthKey))},${csvCell(seller)},${csvCell(if (gstin.isNotBlank()) "GSTIN: $gstin" else "")}")
        sb.appendLine("TOTAL SUMMARY,,Invoices: ${summary.invoiceCount},${fmtNum(summary.totalQtyKg, 3)},,${fmtNum(summary.totalTaxable, 2)},${fmtNum(summary.totalCgst, 2)},${fmtNum(summary.totalSgst, 2)},${fmtNum(summary.grandTotal, 2)},Total GST: ${fmtNum(summary.totalGst, 2)}")
        sb.appendLine("Sl No,Date,Bill No,Qty (kg),Rate (INR),Taxable Amount (INR),CGST @ 2.5% (INR),SGST @ 2.5% (INR),Total Amount (INR),Party / Buyer")
        entries.forEachIndexed { idx, e ->
            sb.appendLine(
                listOf(
                    (idx + 1).toString(),
                    csvCell(GstCalculator.formatDisplayDate(e.date)),
                    csvCell(e.billNo),
                    fmtNum(e.qtyKg, 3),
                    fmtNum(e.rate, 2),
                    fmtNum(e.taxableAmount, 2),
                    fmtNum(e.cgstAmount, 2),
                    fmtNum(e.sgstAmount, 2),
                    fmtNum(e.totalAmount, 2),
                    csvCell(e.buyerName),
                ).joinToString(",")
            )
        }
        outputStream.write(sb.toString().toByteArray(Charsets.UTF_8))
    }

    private fun salesRegisterSheetXml(
        monthKey: String,
        entries: List<SaleEntry>,
        summary: MonthSummary,
        profile: SellerProfile?,
    ): String {
        val monthTitle = GstCalculator.formatMonthTitle(monthKey)
        val fy = GstCalculator.formatFinancialYear(monthKey)
        val seller = profile?.businessName?.ifBlank { "Tea Leaf Seller" } ?: "Tea Leaf Seller"
        val gstinPart = profile?.gstin?.takeIf { it.isNotBlank() }?.let { " · GSTIN: $it" } ?: ""
        val addrPart = profile?.address?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""

        val headerRow = 7
        val firstDataRow = 8
        val lastDataRow = (firstDataRow + entries.size - 1).coerceAtLeast(firstDataRow)

        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append("""<sheetViews><sheetView tabSelected="1" workbookViewId="0"><pane ySplit="7" topLeftCell="A8" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        sb.append("""<cols>""")
        sb.append("""<col min="1" max="1" width="7" customWidth="1"/>""")   // Sl No
        sb.append("""<col min="2" max="2" width="13" customWidth="1"/>""")  // Date
        sb.append("""<col min="3" max="3" width="15" customWidth="1"/>""")  // Bill No
        sb.append("""<col min="4" max="4" width="13" customWidth="1"/>""")  // Qty (kg)
        sb.append("""<col min="5" max="5" width="13" customWidth="1"/>""")  // Rate
        sb.append("""<col min="6" max="6" width="17" customWidth="1"/>""")  // Taxable Amount
        sb.append("""<col min="7" max="7" width="15" customWidth="1"/>""")  // CGST 2.5%
        sb.append("""<col min="8" max="8" width="15" customWidth="1"/>""")  // SGST 2.5%
        sb.append("""<col min="9" max="9" width="17" customWidth="1"/>""")  // Total Amount
        sb.append("""<col min="10" max="10" width="26" customWidth="1"/>""") // Party / Buyer
        sb.append("""</cols>""")
        sb.append("""<sheetData>""")

        // Row 1: Title banner
        sb.append("""<row r="1" ht="28" customHeight="1">""")
        sb.append(inlineStrCell("A1", "$seller — Monthly GST Sales Register ($monthTitle · $fy)", 1))
        for (col in listOf("B", "C", "D", "E", "F", "G", "H", "I", "J")) {
            sb.append(inlineStrCell("${col}1", "", 1))
        }
        sb.append("""</row>""")

        // Row 2: Subtitle
        sb.append("""<row r="2" ht="18" customHeight="1">""")
        sb.append(inlineStrCell("A2", "Tax Slab: 5% GST (CGST 2.5% + SGST 2.5%)$gstinPart$addrPart", 2))
        for (col in listOf("B", "C", "D", "E", "F", "G", "H", "I", "J")) {
            sb.append(inlineStrCell("${col}2", "", 2))
        }
        sb.append("""</row>""")

        // Row 3: Blank spacer
        sb.append("""<row r="3" ht="8" customHeight="1"/>""")

        // Row 4: Top summary label header
        sb.append("""<row r="4" ht="19" customHeight="1">""")
        sb.append(inlineStrCell("A4", "SUMMARY", 18))
        sb.append(inlineStrCell("B4", "Invoices Issued", 18))
        sb.append(inlineStrCell("C4", "Total GST (5%)", 18))
        sb.append(inlineStrCell("D4", "Total Qty (kg)", 18))
        sb.append(inlineStrCell("E4", "Avg Rate (₹)", 18))
        sb.append(inlineStrCell("F4", "Sum Taxable (₹)", 18))
        sb.append(inlineStrCell("G4", "Sum CGST 2.5%", 18))
        sb.append(inlineStrCell("H4", "Sum SGST 2.5%", 18))
        sb.append(inlineStrCell("I4", "Grand Total (₹)", 18))
        sb.append(inlineStrCell("J4", "Filing Notes", 18))
        sb.append("""</row>""")

        // Row 5: Top summary live Excel formula row
        val hasEntries = entries.isNotEmpty()
        val avgRate = if (summary.totalQtyKg > 0.0) {
            BigDecimal.valueOf(summary.totalTaxable)
                .divide(BigDecimal.valueOf(summary.totalQtyKg), 2, RoundingMode.HALF_UP)
                .toDouble()
        } else 0.0

        sb.append("""<row r="5" ht="24" customHeight="1">""")
        sb.append(inlineStrCell("A5", "TOTAL", 3))
        if (hasEntries) {
            sb.append(formulaCell("B5", "COUNTA(C$firstDataRow:C$lastDataRow)", summary.invoiceCount.toDouble(), 4))
            sb.append(formulaCell("C5", "G5+H5", summary.totalGst, 6))
            sb.append(formulaCell("D5", "SUM(D$firstDataRow:D$lastDataRow)", summary.totalQtyKg, 5))
            sb.append(formulaCell("E5", "IF(D5>0,ROUND(F5/D5,2),0)", avgRate, 6))
            sb.append(formulaCell("F5", "SUM(F$firstDataRow:F$lastDataRow)", summary.totalTaxable, 6))
            sb.append(formulaCell("G5", "SUM(G$firstDataRow:G$lastDataRow)", summary.totalCgst, 6))
            sb.append(formulaCell("H5", "SUM(H$firstDataRow:H$lastDataRow)", summary.totalSgst, 6))
            sb.append(formulaCell("I5", "SUM(I$firstDataRow:I$lastDataRow)", summary.grandTotal, 19))
        } else {
            sb.append(numCell("B5", 0.0, 4))
            sb.append(numCell("C5", 0.0, 6))
            sb.append(numCell("D5", 0.0, 5))
            sb.append(numCell("E5", 0.0, 6))
            sb.append(numCell("F5", 0.0, 6))
            sb.append(numCell("G5", 0.0, 6))
            sb.append(numCell("H5", 0.0, 6))
            sb.append(numCell("I5", 0.0, 19))
        }
        sb.append(inlineStrCell("J5", "Ready for GSTR-1 / 3B", 3))
        sb.append("""</row>""")

        // Row 6: Spacer
        sb.append("""<row r="6" ht="10" customHeight="1"/>""")

        // Row 7: Column headers matching user brief exact order
        sb.append("""<row r="$headerRow" ht="28" customHeight="1">""")
        val headers = listOf(
            "Sl No",
            "Date",
            "Bill No",
            "Qty (kg)",
            "Rate (₹/kg)",
            "Taxable Amount (₹)",
            "CGST @ 2.5% (₹)",
            "SGST @ 2.5% (₹)",
            "Total Amount (₹)",
            "Party / Buyer",
        )
        headers.forEachIndexed { idx, label ->
            val col = ('A' + idx).toString()
            sb.append(inlineStrCell("$col$headerRow", label, 7))
        }
        sb.append("""</row>""")

        // Data rows with live row formulas
        entries.forEachIndexed { idx, entry ->
            val r = firstDataRow + idx
            val isOdd = idx % 2 == 1
            val sText = if (isOdd) 9 else 8
            val sCenter = if (isOdd) 11 else 10
            val sQty = if (isOdd) 13 else 12
            val sMoney = if (isOdd) 15 else 14
            val sTotal = if (isOdd) 17 else 16

            sb.append("""<row r="$r" ht="20" customHeight="1">""")
            sb.append(numCell("A$r", (idx + 1).toDouble(), sCenter))
            sb.append(inlineStrCell("B$r", GstCalculator.formatDisplayDate(entry.date), sCenter))
            sb.append(inlineStrCell("C$r", entry.billNo, sText))
            sb.append(numCell("D$r", entry.qtyKg, sQty))
            sb.append(numCell("E$r", entry.rate, sMoney))
            sb.append(formulaCell("F$r", "ROUND(D$r*E$r,2)", entry.taxableAmount, sMoney))
            sb.append(formulaCell("G$r", "ROUND(F$r*0.025,2)", entry.cgstAmount, sMoney))
            sb.append(formulaCell("H$r", "ROUND(F$r*0.025,2)", entry.sgstAmount, sMoney))
            sb.append(formulaCell("I$r", "ROUND(F$r+G$r+H$r,2)", entry.totalAmount, sTotal))
            sb.append(inlineStrCell("J$r", entry.buyerName, sText))
            sb.append("""</row>""")
        }

        sb.append("""</sheetData>""")
        sb.append("""<mergeCells count="2"><mergeCell ref="A1:J1"/><mergeCell ref="A2:J2"/></mergeCells>""")
        sb.append("""<pageMargins left="0.4" right="0.4" top="0.5" bottom="0.5" header="0.2" footer="0.2"/>""")
        sb.append("""</worksheet>""")
        return sb.toString()
    }

    private fun gstSummarySheetXml(
        monthKey: String,
        entries: List<SaleEntry>,
        summary: MonthSummary,
        profile: SellerProfile?,
    ): String {
        val monthTitle = GstCalculator.formatMonthTitle(monthKey)
        val fy = GstCalculator.formatFinancialYear(monthKey)
        val seller = profile?.businessName?.ifBlank { "Tea Leaf Seller" } ?: "Tea Leaf Seller"
        val gstin = profile?.gstin?.ifBlank { "Not specified" } ?: "Not specified"
        val firstBill = entries.firstOrNull()?.billNo ?: "-"
        val lastBill = entries.lastOrNull()?.billNo ?: "-"

        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append("""<cols>""")
        sb.append("""<col min="1" max="1" width="32" customWidth="1"/>""")
        sb.append("""<col min="2" max="2" width="24" customWidth="1"/>""")
        sb.append("""</cols>""")
        sb.append("""<sheetData>""")

        sb.append("""<row r="1" ht="28" customHeight="1">""")
        sb.append(inlineStrCell("A1", "GST Return Filing Summary — $monthTitle", 1))
        sb.append(inlineStrCell("B1", "", 1))
        sb.append("""</row>""")

        sb.append("""<row r="2" ht="18" customHeight="1">""")
        sb.append(inlineStrCell("A2", "$seller · $fy", 2))
        sb.append(inlineStrCell("B2", "", 2))
        sb.append("""</row>""")

        val textRows = listOf(
            "Business / Trade Name" to seller,
            "GSTIN" to gstin,
            "Return Period" to "$monthTitle ($fy)",
            "Tax Rate Slab" to "5% (CGST 2.5% + SGST 2.5%)",
            "Invoice Series Range" to if (entries.isEmpty()) "No invoices" else "$firstBill to $lastBill",
        )
        var r = 4
        textRows.forEachIndexed { i, (label, value) ->
            val s = if (i % 2 == 1) 9 else 8
            sb.append("""<row r="$r" ht="20" customHeight="1">""")
            sb.append(inlineStrCell("A$r", label, s))
            sb.append(inlineStrCell("B$r", value, s))
            sb.append("""</row>""")
            r++
        }

        r++
        sb.append("""<row r="$r" ht="24" customHeight="1">""")
        sb.append(inlineStrCell("A$r", "Metric", 7))
        sb.append(inlineStrCell("B$r", "Amount / Value", 7))
        sb.append("""</row>""")
        r++

        sb.append("""<row r="$r" ht="21" customHeight="1">""")
        sb.append(inlineStrCell("A$r", "Total Invoices Issued", 8))
        sb.append(formulaCell("B$r", "'Sales Register'!B5", summary.invoiceCount.toDouble(), 4))
        sb.append("""</row>"""); r++

        sb.append("""<row r="$r" ht="21" customHeight="1">""")
        sb.append(inlineStrCell("A$r", "Total Quantity Sold (kg)", 9))
        sb.append(formulaCell("B$r", "'Sales Register'!D5", summary.totalQtyKg, 5))
        sb.append("""</row>"""); r++

        sb.append("""<row r="$r" ht="21" customHeight="1">""")
        sb.append(inlineStrCell("A$r", "Total Taxable Value (₹)", 8))
        sb.append(formulaCell("B$r", "'Sales Register'!F5", summary.totalTaxable, 6))
        sb.append("""</row>"""); r++

        sb.append("""<row r="$r" ht="21" customHeight="1">""")
        sb.append(inlineStrCell("A$r", "Total CGST @ 2.5% (₹)", 9))
        sb.append(formulaCell("B$r", "'Sales Register'!G5", summary.totalCgst, 6))
        sb.append("""</row>"""); r++

        sb.append("""<row r="$r" ht="21" customHeight="1">""")
        sb.append(inlineStrCell("A$r", "Total SGST @ 2.5% (₹)", 8))
        sb.append(formulaCell("B$r", "'Sales Register'!H5", summary.totalSgst, 6))
        sb.append("""</row>"""); r++

        sb.append("""<row r="$r" ht="22" customHeight="1">""")
        sb.append(inlineStrCell("A$r", "Total GST Payable @ 5% (₹)", 3))
        sb.append(formulaCell("B$r", "'Sales Register'!C5", summary.totalGst, 6))
        sb.append("""</row>"""); r++

        sb.append("""<row r="$r" ht="25" customHeight="1">""")
        sb.append(inlineStrCell("A$r", "Grand Total Invoice Value (₹)", 3))
        sb.append(formulaCell("B$r", "'Sales Register'!I5", summary.grandTotal, 19))
        sb.append("""</row>""")

        sb.append("""</sheetData>""")
        sb.append("""<mergeCells count="2"><mergeCell ref="A1:B1"/><mergeCell ref="A2:B2"/></mergeCells>""")
        sb.append("""</worksheet>""")
        return sb.toString()
    }

    private fun contentTypesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

    private fun rootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun workbookXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Sales Register" sheetId="1" r:id="rId1"/>
    <sheet name="GST Summary" sheetId="2" r:id="rId2"/>
  </sheets>
  <calcPr calcId="191029" fullCalcOnLoad="1"/>
</workbook>"""

    private fun workbookRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private fun stylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="3">
    <numFmt numFmtId="164" formatCode="#,##0"/>
    <numFmt numFmtId="165" formatCode="#,##0.000"/>
    <numFmt numFmtId="166" formatCode="#,##0.00"/>
  </numFmts>
  <fonts count="8">
    <font><sz val="10"/><color rgb="FF181C19"/><name val="Calibri"/></font>
    <font><b/><sz val="14"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><sz val="10"/><color rgb="FFDCEADF"/><name val="Calibri"/></font>
    <font><b/><sz val="10"/><color rgb="FF5A3E0A"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF1B4332"/><name val="Calibri"/></font>
    <font><b/><sz val="10"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><b/><sz val="10"/><color rgb="FF1B4332"/><name val="Calibri"/></font>
    <font><b/><sz val="9"/><color rgb="FF7A5714"/><name val="Calibri"/></font>
  </fonts>
  <fills count="6">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF1B4332"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFDF6E7"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF6F5EE"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFE6F2EB"/><bgColor indexed="64"/></patternFill></fill>
  </fills>
  <borders count="3">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FFD5D0C3"/></left>
      <right style="thin"><color rgb="FFD5D0C3"/></right>
      <top style="thin"><color rgb="FFD5D0C3"/></top>
      <bottom style="thin"><color rgb="FFD5D0C3"/></bottom>
      <diagonal/>
    </border>
    <border>
      <left style="thin"><color rgb="FFC9A44C"/></left>
      <right style="thin"><color rgb="FFC9A44C"/></right>
      <top style="thin"><color rgb="FFC9A44C"/></top>
      <bottom style="thin"><color rgb="FFC9A44C"/></bottom>
      <diagonal/>
    </border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="20">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1"><alignment horizontal="left" vertical="center" indent="1"/></xf>
    <xf numFmtId="0" fontId="2" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1"><alignment horizontal="left" vertical="center" indent="1"/></xf>
    <xf numFmtId="0" fontId="3" fillId="3" borderId="2" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="164" fontId="4" fillId="3" borderId="2" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="165" fontId="4" fillId="3" borderId="2" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
    <xf numFmtId="166" fontId="4" fillId="3" borderId="2" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
    <xf numFmtId="0" fontId="5" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
    <xf numFmtId="0" fontId="0" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center"/></xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="0" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="165" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
    <xf numFmtId="165" fontId="0" fillId="4" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
    <xf numFmtId="166" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
    <xf numFmtId="166" fontId="0" fillId="4" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
    <xf numFmtId="166" fontId="6" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
    <xf numFmtId="166" fontId="6" fillId="4" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
    <xf numFmtId="0" fontId="7" fillId="3" borderId="2" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="166" fontId="4" fillId="5" borderId="2" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right" vertical="center"/></xf>
  </cellXfs>
</styleSheet>"""

    private fun inlineStrCell(ref: String, value: String, style: Int): String =
        """<c r="$ref" s="$style" t="inlineStr"><is><t xml:space="preserve">${escapeXml(value)}</t></is></c>"""

    private fun numCell(ref: String, value: Double, style: Int): String =
        """<c r="$ref" s="$style"><v>${BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()}</v></c>"""

    private fun formulaCell(ref: String, formula: String, cachedValue: Double, style: Int): String =
        """<c r="$ref" s="$style"><f>${escapeXmlText(formula)}</f><v>${BigDecimal.valueOf(cachedValue).stripTrailingZeros().toPlainString()}</v></c>"""

    private fun addZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun escapeXmlText(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                else -> if (ch.code >= 0x20 || ch == '\t' || ch == '\n' || ch == '\r') sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun escapeXml(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> if (ch.code >= 0x20 || ch == '\t' || ch == '\n' || ch == '\r') sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun csvCell(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun fmtNum(value: Double, scale: Int): String =
        BigDecimal.valueOf(value).setScale(scale, RoundingMode.HALF_UP).toPlainString()
}
