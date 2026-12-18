package com.example.ui.sales

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GstCalculator
import com.example.data.MonthSummary
import com.example.data.SaleEntry
import com.example.ui.theme.LedgerNumberStyle
import com.example.ui.theme.TeaGstThemeDefaults

private val COL_SL_W = 44.dp
private val COL_DATE_W = 92.dp
private val COL_BILL_W = 96.dp
private val COL_QTY_W = 86.dp
private val COL_RATE_W = 86.dp
private val COL_TAXABLE_W = 110.dp
private val COL_CGST_W = 94.dp
private val COL_SGST_W = 94.dp
private val COL_TOTAL_W = 114.dp
private val COL_BUYER_W = 152.dp
private val TOTAL_TABLE_WIDTH = COL_SL_W + COL_DATE_W + COL_BILL_W + COL_QTY_W +
    COL_RATE_W + COL_TAXABLE_W + COL_CGST_W + COL_SGST_W + COL_TOTAL_W + COL_BUYER_W + 9.dp

@Composable
fun RegisterSpreadsheetTable(
    entries: List<SaleEntry>,
    summary: MonthSummary,
    onEditSale: (SaleEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hScroll = rememberScrollState()
    val ledger = TeaGstThemeDefaults.ledgerColors
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .border(1.dp, borderColor, MaterialTheme.shapes.medium)
            .testTag("sales_register_table"),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Box(modifier = Modifier.horizontalScroll(hScroll)) {
            Column {
                // Header row with exact requested column order
                Row(
                    modifier = Modifier
                        .height(44.dp)
                        .background(MaterialTheme.colorScheme.primary),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HeaderCell("Sl\nNo", COL_SL_W, TextAlign.Center)
                    HeaderDivider()
                    HeaderCell("Date", COL_DATE_W, TextAlign.Center)
                    HeaderDivider()
                    HeaderCell("Bill No", COL_BILL_W, TextAlign.Start)
                    HeaderDivider()
                    HeaderCell("Qty\n(kg)", COL_QTY_W, TextAlign.End)
                    HeaderDivider()
                    HeaderCell("Rate\n(₹/kg)", COL_RATE_W, TextAlign.End)
                    HeaderDivider()
                    HeaderCell("Taxable\nAmt (₹)", COL_TAXABLE_W, TextAlign.End)
                    HeaderDivider()
                    HeaderCell("CGST\n@ 2.5%", COL_CGST_W, TextAlign.End)
                    HeaderDivider()
                    HeaderCell("SGST\n@ 2.5%", COL_SGST_W, TextAlign.End)
                    HeaderDivider()
                    HeaderCell("Total\nAmt (₹)", COL_TOTAL_W, TextAlign.End)
                    HeaderDivider()
                    HeaderCell("Party / Buyer", COL_BUYER_W, TextAlign.Start)
                }

                // Pinned TOP SUMMARY TOTALS ROW right beneath the column header
                Row(
                    modifier = Modifier
                        .height(46.dp)
                        .background(ledger.summaryStrip)
                        .testTag("table_top_summary_row"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SummaryCell(
                        topText = "SUM",
                        bottomText = "${summary.invoiceCount} inv",
                        width = COL_SL_W + COL_DATE_W + 1.dp,
                        align = TextAlign.Center,
                        dividerColor = ledger.summaryStripBorder,
                    )
                    VerticalDivider(color = ledger.summaryStripBorder, modifier = Modifier.fillMaxHeight())
                    SummaryCell(
                        topText = "GST Total",
                        bottomText = GstCalculator.formatInr(summary.totalGst),
                        width = COL_BILL_W,
                        align = TextAlign.Start,
                        dividerColor = ledger.summaryStripBorder,
                        accent = true,
                    )
                    VerticalDivider(color = ledger.summaryStripBorder, modifier = Modifier.fillMaxHeight())
                    SummaryMonoCell(
                        text = GstCalculator.formatQty(summary.totalQtyKg),
                        width = COL_QTY_W,
                        align = TextAlign.End,
                    )
                    VerticalDivider(color = ledger.summaryStripBorder, modifier = Modifier.fillMaxHeight())
                    SummaryMonoCell(
                        text = "—",
                        width = COL_RATE_W,
                        align = TextAlign.Center,
                    )
                    VerticalDivider(color = ledger.summaryStripBorder, modifier = Modifier.fillMaxHeight())
                    SummaryMonoCell(
                        text = GstCalculator.formatInr(summary.totalTaxable, includeSymbol = false),
                        width = COL_TAXABLE_W,
                        align = TextAlign.End,
                    )
                    VerticalDivider(color = ledger.summaryStripBorder, modifier = Modifier.fillMaxHeight())
                    SummaryMonoCell(
                        text = GstCalculator.formatInr(summary.totalCgst, includeSymbol = false),
                        width = COL_CGST_W,
                        align = TextAlign.End,
                    )
                    VerticalDivider(color = ledger.summaryStripBorder, modifier = Modifier.fillMaxHeight())
                    SummaryMonoCell(
                        text = GstCalculator.formatInr(summary.totalSgst, includeSymbol = false),
                        width = COL_SGST_W,
                        align = TextAlign.End,
                    )
                    VerticalDivider(color = ledger.summaryStripBorder, modifier = Modifier.fillMaxHeight())
                    SummaryMonoCell(
                        text = GstCalculator.formatInr(summary.grandTotal),
                        width = COL_TOTAL_W,
                        align = TextAlign.End,
                        highlight = true,
                    )
                    VerticalDivider(color = ledger.summaryStripBorder, modifier = Modifier.fillMaxHeight())
                    SummaryCell(
                        topText = "${summary.invoiceCount} Bills",
                        bottomText = "CGST+SGST 5%",
                        width = COL_BUYER_W,
                        align = TextAlign.Start,
                        dividerColor = ledger.summaryStripBorder,
                    )
                }
                HorizontalDivider(thickness = 1.5.dp, color = ledger.summaryStripBorder)

                // Scrollable data rows (tap any row to edit/delete)
                LazyColumn(
                    modifier = Modifier.width(TOTAL_TABLE_WIDTH),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 84.dp),
                ) {
                    itemsIndexed(
                        items = entries,
                        key = { _, item -> item.id.ifBlank { "${item.date}_${item.billNo}" } },
                    ) { index, entry ->
                        val rowBg = if (index % 2 == 1) ledger.tableZebra else MaterialTheme.colorScheme.surface
                        Row(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .background(rowBg)
                                .clickable { onEditSale(entry) }
                                .testTag("sale_row_${index}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MonoDataCell((index + 1).toString(), COL_SL_W, TextAlign.Center, muted = true)
                            RowDivider(borderColor)
                            MonoDataCell(GstCalculator.formatDisplayDate(entry.date), COL_DATE_W, TextAlign.Center)
                            RowDivider(borderColor)
                            TextDataCell(entry.billNo, COL_BILL_W, bold = true)
                            RowDivider(borderColor)
                            MonoDataCell(GstCalculator.formatQty(entry.qtyKg), COL_QTY_W, TextAlign.End)
                            RowDivider(borderColor)
                            MonoDataCell(GstCalculator.formatInr(entry.rate, false), COL_RATE_W, TextAlign.End)
                            RowDivider(borderColor)
                            MonoDataCell(GstCalculator.formatInr(entry.taxableAmount, false), COL_TAXABLE_W, TextAlign.End)
                            RowDivider(borderColor)
                            MonoDataCell(GstCalculator.formatInr(entry.cgstAmount, false), COL_CGST_W, TextAlign.End, muted = true)
                            RowDivider(borderColor)
                            MonoDataCell(GstCalculator.formatInr(entry.sgstAmount, false), COL_SGST_W, TextAlign.End, muted = true)
                            RowDivider(borderColor)
                            MonoDataCell(
                                text = GstCalculator.formatInr(entry.totalAmount, false),
                                width = COL_TOTAL_W,
                                align = TextAlign.End,
                                bold = true,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            RowDivider(borderColor)
                            TextDataCell(entry.buyerName.ifBlank { "—" }, COL_BUYER_W, muted = entry.buyerName.isBlank())
                        }
                        HorizontalDivider(color = borderColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(text: String, width: Dp, align: TextAlign) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            lineHeight = 13.sp,
        ),
        color = MaterialTheme.colorScheme.onPrimary,
        textAlign = align,
        maxLines = 2,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 6.dp),
    )
}

@Composable
private fun HeaderDivider() {
    VerticalDivider(
        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f),
        modifier = Modifier.fillMaxHeight(),
    )
}

@Composable
private fun RowDivider(color: Color) {
    VerticalDivider(
        color = color,
        modifier = Modifier.height(48.dp),
    )
}

@Composable
private fun SummaryCell(
    topText: String,
    bottomText: String,
    width: Dp,
    align: TextAlign,
    dividerColor: Color,
    accent: Boolean = false,
) {
    Column(
        modifier = Modifier
            .width(width)
            .padding(horizontal = 6.dp),
        horizontalAlignment = when (align) {
            TextAlign.Center -> Alignment.CenterHorizontally
            TextAlign.End -> Alignment.End
            else -> Alignment.Start
        },
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = topText,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
            ),
            color = if (accent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = bottomText,
            style = LedgerNumberStyle.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SummaryMonoCell(
    text: String,
    width: Dp,
    align: TextAlign,
    highlight: Boolean = false,
) {
    Text(
        text = text,
        style = LedgerNumberStyle.copy(
            fontWeight = FontWeight.Bold,
            fontSize = if (highlight) 12.sp else 11.5.sp,
        ),
        color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        textAlign = align,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 6.dp),
    )
}

@Composable
private fun MonoDataCell(
    text: String,
    width: Dp,
    align: TextAlign,
    bold: Boolean = false,
    muted: Boolean = false,
    color: Color? = null,
) {
    Text(
        text = text,
        style = LedgerNumberStyle.copy(
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        ),
        color = color ?: if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        textAlign = align,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 6.dp),
    )
}

@Composable
private fun TextDataCell(
    text: String,
    width: Dp,
    bold: Boolean = false,
    muted: Boolean = false,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        ),
        color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 8.dp),
    )
}
