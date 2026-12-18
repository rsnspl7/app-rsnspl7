package com.example

import com.example.data.GstCalculator
import com.example.data.SaleEntry
import com.example.data.SellerProfile
import com.example.export.ExcelExportWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class GstAndExportTest {

    @Test
    fun calculatesExactCgstAndSgstWithHalfUpRounding() {
        val result = GstCalculator.calculateInvoice(qtyKg = 120.5, rate = 250.0)
        assertEquals(30125.0, result.taxableAmount, 0.001)
        assertEquals(753.13, result.cgstAmount, 0.001)
        assertEquals(753.13, result.sgstAmount, 0.001)
        assertEquals(1506.26, result.totalGst, 0.001)
        assertEquals(31631.26, result.totalAmount, 0.001)
    }

    @Test
    fun computesMonthSummaryTotalsAccurately() {
        val entries = listOf(
            SaleEntry(
                id = "1",
                monthKey = "2026-12",
                date = "2026-12-01",
                billNo = "TL-001",
                qtyKg = 100.0,
                rate = 200.0,
                taxableAmount = 20000.0,
                cgstAmount = 500.0,
                sgstAmount = 500.0,
                totalAmount = 21000.0,
            ),
            SaleEntry(
                id = "2",
                monthKey = "2026-12",
                date = "2026-12-03",
                billNo = "TL-002",
                qtyKg = 50.5,
                rate = 240.0,
                taxableAmount = 12120.0,
                cgstAmount = 303.0,
                sgstAmount = 303.0,
                totalAmount = 12726.0,
            ),
        )
        val summary = GstCalculator.computeSummary(entries)
        assertEquals(2, summary.invoiceCount)
        assertEquals(150.5, summary.totalQtyKg, 0.001)
        assertEquals(32120.0, summary.totalTaxable, 0.001)
        assertEquals(803.0, summary.totalCgst, 0.001)
        assertEquals(803.0, summary.totalSgst, 0.001)
        assertEquals(1606.0, summary.totalGst, 0.001)
        assertEquals(33726.0, summary.grandTotal, 0.001)
    }

    @Test
    fun suggestsNextSequentialBillNumber() {
        val entries = listOf(
            SaleEntry(billNo = "TL-004"),
            SaleEntry(billNo = "TL-012"),
        )
        assertEquals("TL-013", GstCalculator.suggestNextBillNo(entries, "TL-"))
        assertEquals("TL-001", GstCalculator.suggestNextBillNo(emptyList(), "TL-"))
    }

    @Test
    fun generatesValidTwoSheetXlsxWithFormulasAndSummary() {
        val entries = listOf(
            SaleEntry(
                id = "1",
                monthKey = "2026-12",
                date = "2026-12-05",
                billNo = "TL-001",
                buyerName = "Darjeeling & Sons <Tea>",
                qtyKg = 100.0,
                rate = 250.0,
                taxableAmount = 25000.0,
                cgstAmount = 625.0,
                sgstAmount = 625.0,
                totalAmount = 26250.0,
            ),
        )
        val profile = SellerProfile(
            businessName = "Kanchenjunga Tea Estate",
            gstin = "19ABCDE1234F1Z5",
            address = "Kurseong",
        )
        val out = ByteArrayOutputStream()
        ExcelExportWriter.writeXlsx(out, "2026-12", entries, profile)

        val zipEntries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                zipEntries[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                entry = zip.nextEntry
            }
        }

        assertTrue(zipEntries.containsKey("[Content_Types].xml"))
        assertTrue(zipEntries.containsKey("xl/workbook.xml"))
        assertTrue(zipEntries.containsKey("xl/styles.xml"))
        val sheet1 = zipEntries["xl/worksheets/sheet1.xml"].orEmpty()
        val sheet2 = zipEntries["xl/worksheets/sheet2.xml"].orEmpty()
        assertTrue(sheet1.contains("COUNTA(C8:C8)"))
        assertTrue(sheet1.contains("ROUND(D8*E8,2)"))
        assertTrue(sheet1.contains("Darjeeling &amp; Sons &lt;Tea&gt;"))
        assertTrue(sheet2.contains("'Sales Register'!F5"))
    }
}
