package com.example.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

object GstCalculator {
    private val CGST_RATE = BigDecimal("0.025")
    private val SGST_RATE = BigDecimal("0.025")
    private val indiaLocale = Locale.Builder().setLanguage("en").setRegion("IN").build()

    fun calculateInvoice(qtyKg: Double, rate: Double): GstBreakdown {
        val qtyBd = BigDecimal.valueOf(qtyKg.coerceAtLeast(0.0)).setScale(3, RoundingMode.HALF_UP)
        val rateBd = BigDecimal.valueOf(rate.coerceAtLeast(0.0)).setScale(2, RoundingMode.HALF_UP)
        val taxableBd = qtyBd.multiply(rateBd).setScale(2, RoundingMode.HALF_UP)
        val cgstBd = taxableBd.multiply(CGST_RATE).setScale(2, RoundingMode.HALF_UP)
        val sgstBd = taxableBd.multiply(SGST_RATE).setScale(2, RoundingMode.HALF_UP)
        val totalGstBd = cgstBd.add(sgstBd).setScale(2, RoundingMode.HALF_UP)
        val totalBd = taxableBd.add(totalGstBd).setScale(2, RoundingMode.HALF_UP)

        return GstBreakdown(
            qtyKg = qtyBd.toDouble(),
            rate = rateBd.toDouble(),
            taxableAmount = taxableBd.toDouble(),
            cgstAmount = cgstBd.toDouble(),
            sgstAmount = sgstBd.toDouble(),
            totalGst = totalGstBd.toDouble(),
            totalAmount = totalBd.toDouble(),
        )
    }

    fun computeSummary(entries: List<SaleEntry>): MonthSummary {
        var totalQty = BigDecimal.ZERO
        var totalTaxable = BigDecimal.ZERO
        var totalCgst = BigDecimal.ZERO
        var totalSgst = BigDecimal.ZERO
        var totalAmount = BigDecimal.ZERO

        for (entry in entries) {
            totalQty = totalQty.add(BigDecimal.valueOf(entry.qtyKg))
            totalTaxable = totalTaxable.add(BigDecimal.valueOf(entry.taxableAmount))
            totalCgst = totalCgst.add(BigDecimal.valueOf(entry.cgstAmount))
            totalSgst = totalSgst.add(BigDecimal.valueOf(entry.sgstAmount))
            totalAmount = totalAmount.add(BigDecimal.valueOf(entry.totalAmount))
        }

        val totalGst = totalCgst.add(totalSgst).setScale(2, RoundingMode.HALF_UP)
        return MonthSummary(
            invoiceCount = entries.size,
            totalQtyKg = totalQty.setScale(3, RoundingMode.HALF_UP).toDouble(),
            totalTaxable = totalTaxable.setScale(2, RoundingMode.HALF_UP).toDouble(),
            totalCgst = totalCgst.setScale(2, RoundingMode.HALF_UP).toDouble(),
            totalSgst = totalSgst.setScale(2, RoundingMode.HALF_UP).toDouble(),
            totalGst = totalGst.toDouble(),
            grandTotal = totalAmount.setScale(2, RoundingMode.HALF_UP).toDouble(),
        )
    }

    fun formatInr(amount: Double, includeSymbol: Boolean = true): String {
        val formatter = NumberFormat.getNumberInstance(indiaLocale).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        val formatted = formatter.format(BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP))
        return if (includeSymbol) "₹$formatted" else formatted
    }

    fun formatQty(qtyKg: Double): String {
        val bd = BigDecimal.valueOf(qtyKg).setScale(3, RoundingMode.HALF_UP).stripTrailingZeros()
        val scale = bd.scale().coerceIn(0, 3)
        val formatter = NumberFormat.getNumberInstance(indiaLocale).apply {
            minimumFractionDigits = if (scale == 0) 0 else scale.coerceAtLeast(2)
            maximumFractionDigits = 3
        }
        return formatter.format(bd)
    }

    fun currentMonthKey(): String {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    fun currentIsoDate(): String {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
    }

    fun defaultDateForMonth(monthKey: String): String {
        val today = currentIsoDate()
        return if (today.startsWith(monthKey)) today else "$monthKey-01"
    }

    fun shiftMonth(monthKey: String, deltaMonths: Int): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return currentMonthKey()
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    private val monthNames = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )

    private val shortMonthNames = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )

    fun formatMonthTitle(monthKey: String): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return monthKey
        val monthIdx = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val name = monthNames.getOrElse(monthIdx) { monthKey }
        return "$name $year"
    }

    fun formatMonthShortFileSlug(monthKey: String): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return monthKey
        val monthIdx = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val name = shortMonthNames.getOrElse(monthIdx) { monthKey }
        return "${name}_$year"
    }

    fun formatFinancialYear(monthKey: String): String {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return ""
        val month = parts.getOrNull(1)?.toIntOrNull() ?: 1
        return if (month >= 4) {
            "FY $year-${((year + 1) % 100).toString().padStart(2, '0')}"
        } else {
            "FY ${year - 1}-${(year % 100).toString().padStart(2, '0')}"
        }
    }

    fun formatDisplayDate(isoDate: String): String {
        val parts = isoDate.split("-")
        if (parts.size != 3) return isoDate
        return "${parts[2]}-${parts[1]}-${parts[0]}"
    }

    fun isoDateToUtcMillis(isoDate: String): Long {
        val parts = isoDate.split("-")
        if (parts.size != 3) return System.currentTimeMillis()
        val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(Calendar.YEAR, parts[0].toIntOrNull() ?: 2026)
            set(Calendar.MONTH, (parts[1].toIntOrNull() ?: 1) - 1)
            set(Calendar.DAY_OF_MONTH, parts[2].toIntOrNull() ?: 1)
        }
        return cal.timeInMillis
    }

    fun utcMillisToIsoDate(millis: Long): String {
        val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = millis
        }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun suggestNextBillNo(existingEntries: List<SaleEntry>, prefix: String): String {
        val cleanPrefix = prefix.ifBlank { "TL-" }
        var maxNum = 0
        var padWidth = 3
        val trailingDigits = Regex("(\\d+)$")
        for (entry in existingEntries) {
            val match = trailingDigits.find(entry.billNo.trim())
            if (match != null) {
                val digits = match.groupValues[1]
                val num = digits.toIntOrNull() ?: continue
                if (num > maxNum) {
                    maxNum = num
                    padWidth = digits.length.coerceIn(3, 6)
                }
            }
        }
        val nextNum = maxNum + 1
        return "$cleanPrefix${nextNum.toString().padStart(padWidth, '0')}"
    }
}
