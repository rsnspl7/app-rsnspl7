package com.example.ui.sales

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GstCalculator
import com.example.data.SaleEntry
import com.example.ui.theme.LedgerNumberStyle
import com.example.ui.theme.TeaGstThemeDefaults

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaleEditorSheet(
    editingEntry: SaleEntry?,
    defaultDate: String,
    suggestedBillNo: String,
    defaultRate: Double,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        date: String,
        billNo: String,
        buyerName: String,
        qtyKg: Double,
        rate: Double,
        onError: (String) -> Unit,
    ) -> Unit,
    onDelete: ((SaleEntry) -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var date by remember(editingEntry, defaultDate) {
        mutableStateOf(editingEntry?.date ?: defaultDate)
    }
    var billNo by remember(editingEntry, suggestedBillNo) {
        mutableStateOf(editingEntry?.billNo ?: suggestedBillNo)
    }
    var buyerName by remember(editingEntry) {
        mutableStateOf(editingEntry?.buyerName.orEmpty())
    }
    var qtyText by remember(editingEntry) {
        mutableStateOf(
            if (editingEntry != null) {
                GstCalculator.formatQty(editingEntry.qtyKg).replace(",", "")
            } else ""
        )
    }
    var rateText by remember(editingEntry, defaultRate) {
        mutableStateOf(
            when {
                editingEntry != null -> editingEntry.rate.toString().removeSuffix(".0")
                defaultRate > 0.0 -> defaultRate.toString().removeSuffix(".0")
                else -> ""
            }
        )
    }
    var formError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val parsedQty = qtyText.trim().toDoubleOrNull() ?: 0.0
    val parsedRate = rateText.trim().toDoubleOrNull() ?: 0.0
    val preview = remember(parsedQty, parsedRate) {
        GstCalculator.calculateInvoice(parsedQty, parsedRate)
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.ime)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (editingEntry == null) {
                        stringResource(R.string.add_sale)
                    } else {
                        stringResource(R.string.edit_sale)
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (editingEntry != null && onDelete != null) {
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        enabled = !isSaving,
                        modifier = Modifier.testTag("delete_sale_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.delete_sale),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                androidx.compose.foundation.layout.Box(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = GstCalculator.formatDisplayDate(date),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Date") },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = stringResource(R.string.cd_pick_date),
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sale_date_input"),
                    )
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { showDatePicker = true },
                    )
                }
                OutlinedTextField(
                    value = billNo,
                    onValueChange = { if (it.length <= 40) billNo = it; formError = null },
                    label = { Text("Bill No") },
                    placeholder = { Text("TL-001") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sale_bill_no_input"),
                )
            }

            OutlinedTextField(
                value = buyerName,
                onValueChange = { if (it.length <= 100) buyerName = it },
                label = { Text("Party / Buyer Name (optional)") },
                placeholder = { Text("e.g., Siliguri Tea Depot") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sale_buyer_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { raw ->
                        if (raw.matches(Regex("^\\d*\\.?\\d{0,3}$"))) {
                            qtyText = raw
                            formError = null
                        }
                    },
                    label = { Text("Qty (kg)") },
                    placeholder = { Text("0.00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sale_qty_input"),
                )
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { raw ->
                        if (raw.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                            rateText = raw
                            formError = null
                        }
                    },
                    label = { Text("Rate (₹/kg)") },
                    placeholder = { Text("0.00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sale_rate_input"),
                )
            }

            // Live GST Calculation Preview Card
            val ledger = TeaGstThemeDefaults.ledgerColors
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = ledger.summaryStrip,
                border = BorderStroke(1.dp, ledger.summaryStripBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "LIVE GST CALCULATION (5% SLAB)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    PreviewRow("Taxable Amount", GstCalculator.formatInr(preview.taxableAmount))
                    PreviewRow("CGST @ 2.5%", GstCalculator.formatInr(preview.cgstAmount))
                    PreviewRow("SGST @ 2.5%", GstCalculator.formatInr(preview.sgstAmount))
                    HorizontalDivider(color = ledger.summaryStripBorder)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Total Invoice Amount",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = GstCalculator.formatInr(preview.totalAmount),
                            style = LedgerNumberStyle.copy(
                                fontSize = MaterialTheme.typography.titleMedium.fontSize,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            if (formError != null) {
                Text(
                    text = formError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isSaving,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Button(
                    onClick = {
                        when {
                            billNo.trim().isEmpty() -> formError = "Enter a bill / invoice number."
                            parsedQty <= 0.0 -> formError = "Enter quantity in kg greater than 0."
                            parsedQty > 1_000_000.0 -> formError = "Quantity must be under 10,00,000 kg."
                            parsedRate <= 0.0 -> formError = "Enter rate per kg greater than ₹0."
                            parsedRate > 1_000_000.0 -> formError = "Rate must be under ₹10,00,000."
                            else -> {
                                formError = null
                                onSave(date, billNo, buyerName, parsedQty, parsedRate) { msg ->
                                    formError = msg
                                }
                            }
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                        .testTag("save_sale_button"),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(
                            if (editingEntry == null) {
                                stringResource(R.string.save_invoice)
                            } else {
                                stringResource(R.string.update_invoice)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(date) { GstCalculator.isoDateToUtcMillis(date) }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            date = GstCalculator.utcMillisToIsoDate(millis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showDeleteConfirm && editingEntry != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = {
                Text("Bill ${editingEntry.billNo} (${GstCalculator.formatInr(editingEntry.totalAmount)}) will be removed permanently.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(editingEntry)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun PreviewRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = LedgerNumberStyle,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
