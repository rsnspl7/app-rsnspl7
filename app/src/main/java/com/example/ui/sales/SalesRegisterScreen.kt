package com.example.ui.sales

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.GstCalculator
import com.example.data.MonthSummary
import com.example.data.SaleEntry
import com.example.data.SalesRepository
import com.example.data.UiState
import com.example.export.ExcelExportWriter
import com.example.ui.auth.signOut
import com.example.ui.theme.LedgerNumberStyle
import com.example.ui.theme.TeaGstThemeDefaults
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SalesRegisterRoute(currentUserId: String) {
    val vm: SalesViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                SalesViewModel(SalesRepository(db), currentUserId)
            }
        },
    )
    SalesRegisterScreen(viewModel = vm)
}

@Composable
private fun SalesRegisterScreen(viewModel: SalesViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val selectedMonthKey by viewModel.selectedMonthKey.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val viewMode by viewModel.viewMode.collectAsStateWithLifecycle()
    val salesState by viewModel.salesState.collectAsStateWithLifecycle()
    val filteredSales by viewModel.filteredSales.collectAsStateWithLifecycle()
    val summary by viewModel.monthSummary.collectAsStateWithLifecycle()
    val profile by viewModel.sellerProfile.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    var showEditorSheet by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<SaleEntry?>(null) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Zero-permission Storage Access Framework launcher for saving real .xlsx Excel workbook
    val saveXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExcelExportWriter.XLSX_MIME_TYPE),
    ) { uri ->
        if (uri != null) {
            val entries = (salesState as? UiState.Success)?.data.orEmpty()
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            ExcelExportWriter.writeXlsx(out, selectedMonthKey, entries, profile)
                        } ?: error("Unable to open destination file.")
                    }
                    viewModel.notifyMessage("Excel (.xlsx) saved successfully.")
                } catch (e: Exception) {
                    viewModel.notifyMessage("Export failed: ${e.localizedMessage ?: "try again"}")
                }
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingEntry = null
                    showEditorSheet = true
                },
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.cd_add_sale),
                    )
                },
                text = { Text(stringResource(R.string.add_sale)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_sale_fab"),
            )
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val isWide = maxWidth >= 840.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = if (isWide) 1180.dp else 720.dp)
                    .align(Alignment.TopCenter)
                    .padding(horizontal = if (isWide) 24.dp else 14.dp),
            ) {
                // Header bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_teagst_fg_1797612031166),
                                contentDescription = stringResource(R.string.cd_app_logo),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = profile?.businessName?.ifBlank { "Tea Leaf GST Register" }
                                    ?: "Tea Leaf GST Register",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalButton(
                            onClick = { showExportSheet = true },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.testTag("open_export_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = stringResource(R.string.cd_export_excel),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Excel", style = MaterialTheme.typography.labelMedium)
                        }
                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier.testTag("open_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AccountCircle,
                                contentDescription = stringResource(R.string.cd_settings),
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }

                // Month Selector Strip
                MonthSelectorStrip(
                    monthKey = selectedMonthKey,
                    onPrev = { viewModel.shiftMonth(-1) },
                    onNext = { viewModel.shiftMonth(1) },
                    onJumpToday = { viewModel.jumpToCurrentMonth() },
                )

                Spacer(Modifier.height(10.dp))

                // Top Summary Hero Card (Taxable, GST, Qty, Invoices Issued)
                HeroSummaryCard(summary = summary)

                Spacer(Modifier.height(10.dp))

                // Search + Table/Card View Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.search_placeholder),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.cd_clear_search),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("search_sales_input"),
                    )

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        IconButton(
                            onClick = { viewModel.toggleViewMode() },
                            modifier = Modifier.testTag("toggle_view_mode_button"),
                        ) {
                            Icon(
                                imageVector = if (viewMode == RegisterViewMode.TABLE) {
                                    Icons.Outlined.ViewAgenda
                                } else {
                                    Icons.Outlined.TableChart
                                },
                                contentDescription = stringResource(R.string.cd_toggle_view),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Main Content Area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(bottom = 8.dp),
                ) {
                    when (val state = salesState) {
                        is UiState.Loading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }

                        is UiState.Error -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = "Couldn't load monthly register",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(14.dp))
                                Button(onClick = { viewModel.retry() }) {
                                    Text(stringResource(R.string.retry))
                                }
                            }
                        }

                        is UiState.Success -> {
                            if (state.data.isEmpty()) {
                                EmptyMonthState(
                                    onAddClick = {
                                        editingEntry = null
                                        showEditorSheet = true
                                    },
                                )
                            } else if (filteredSales.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = "No matching invoices",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    TextButton(onClick = { viewModel.setSearchQuery("") }) {
                                        Text("Clear search")
                                    }
                                }
                            } else if (viewMode == RegisterViewMode.TABLE) {
                                RegisterSpreadsheetTable(
                                    entries = filteredSales,
                                    summary = summary,
                                    onEditSale = { entry ->
                                        editingEntry = entry
                                        showEditorSheet = true
                                    },
                                )
                            } else {
                                SalesCardList(
                                    entries = filteredSales,
                                    onEditSale = { entry ->
                                        editingEntry = entry
                                        showEditorSheet = true
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditorSheet) {
        SaleEditorSheet(
            editingEntry = editingEntry,
            defaultDate = GstCalculator.defaultDateForMonth(selectedMonthKey),
            suggestedBillNo = viewModel.suggestNextBillNo(),
            defaultRate = profile?.defaultRate ?: 0.0,
            isSaving = isSaving,
            onDismiss = { showEditorSheet = false },
            onSave = { date, billNo, buyerName, qtyKg, rate, onError ->
                viewModel.saveSale(
                    existingId = editingEntry?.id,
                    date = date,
                    billNo = billNo,
                    buyerName = buyerName,
                    qtyKg = qtyKg,
                    rate = rate,
                ) { ok, err ->
                    if (ok) showEditorSheet = false else onError(err ?: "Save failed.")
                }
            },
            onDelete = if (editingEntry != null) {
                { entry ->
                    viewModel.deleteSale(entry) { ok ->
                        if (ok) showEditorSheet = false
                    }
                }
            } else null,
        )
    }

    if (showExportSheet) {
        ExportSheet(
            monthKey = selectedMonthKey,
            summary = summary,
            businessName = profile?.businessName.orEmpty(),
            onDismiss = { showExportSheet = false },
            onSaveXlsx = {
                showExportSheet = false
                val fileName = ExcelExportWriter.buildFileName(
                    selectedMonthKey,
                    profile?.businessName.orEmpty(),
                    "xlsx",
                )
                saveXlsxLauncher.launch(fileName)
            },
            onShareXlsx = {
                showExportSheet = false
                val entries = (salesState as? UiState.Success)?.data.orEmpty()
                scope.launch {
                    try {
                        val (_, uri) = withContext(Dispatchers.IO) {
                            ExcelExportWriter.writeXlsxToCache(context, selectedMonthKey, entries, profile)
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = ExcelExportWriter.XLSX_MIME_TYPE
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(
                                Intent.EXTRA_SUBJECT,
                                "GST Sales Register - ${GstCalculator.formatMonthTitle(selectedMonthKey)}",
                            )
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share Excel (.xlsx)"))
                    } catch (e: Exception) {
                        viewModel.notifyMessage("Unable to share Excel file: ${e.localizedMessage ?: "error"}")
                    }
                }
            },
            onShareCsv = {
                showExportSheet = false
                val entries = (salesState as? UiState.Success)?.data.orEmpty()
                scope.launch {
                    try {
                        val (_, uri) = withContext(Dispatchers.IO) {
                            ExcelExportWriter.writeCsvToCache(context, selectedMonthKey, entries, profile)
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = ExcelExportWriter.CSV_MIME_TYPE
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(
                                Intent.EXTRA_SUBJECT,
                                "GST Sales Register CSV - ${GstCalculator.formatMonthTitle(selectedMonthKey)}",
                            )
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share CSV (.csv)"))
                    } catch (e: Exception) {
                        viewModel.notifyMessage("Unable to share CSV file: ${e.localizedMessage ?: "error"}")
                    }
                }
            },
        )
    }

    if (showSettingsSheet) {
        BusinessSettingsSheet(
            profile = profile,
            userEmail = Firebase.auth.currentUser?.email.orEmpty(),
            isSaving = isSaving,
            onDismiss = { showSettingsSheet = false },
            onSaveProfile = { name, gstin, address, defaultRate, prefix, onError ->
                viewModel.saveProfile(name, gstin, address, defaultRate, prefix) { ok, err ->
                    if (ok) showSettingsSheet = false else onError(err ?: "Save failed.")
                }
            },
            onSignOut = {
                showSettingsSheet = false
                signOut(credentialManager, scope)
            },
        )
    }
}

@Composable
private fun MonthSelectorStrip(
    monthKey: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onJumpToday: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = onPrev,
                modifier = Modifier.testTag("prev_month_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.cd_prev_month),
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onJumpToday)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Text(
                    text = GstCalculator.formatMonthTitle(monthKey),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = GstCalculator.formatFinancialYear(monthKey),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }

            IconButton(
                onClick = onNext,
                modifier = Modifier.testTag("next_month_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.cd_next_month),
                )
            }
        }
    }
}

@Composable
private fun HeroSummaryCard(summary: MonthSummary) {
    val ledger = TeaGstThemeDefaults.ledgerColors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(
                Brush.linearGradient(
                    colors = listOf(ledger.heroCardStart, ledger.heroCardEnd),
                )
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("hero_summary_card"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SummaryKpiBlock(
                    label = stringResource(R.string.summary_taxable),
                    value = GstCalculator.formatInr(summary.totalTaxable),
                    caption = "Grand ${GstCalculator.formatInr(summary.grandTotal)}",
                    modifier = Modifier.weight(1.15f),
                    valueColor = ledger.heroOnCard,
                )
                SummaryKpiBlock(
                    label = stringResource(R.string.summary_gst),
                    value = GstCalculator.formatInr(summary.totalGst),
                    caption = "C ${GstCalculator.formatInr(summary.totalCgst, false)} · S ${GstCalculator.formatInr(summary.totalSgst, false)}",
                    modifier = Modifier.weight(1.15f),
                    valueColor = ledger.heroGoldAccent,
                )
            }
            HorizontalDivider(color = ledger.heroOnCard.copy(alpha = 0.14f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${stringResource(R.string.summary_qty)}: ",
                        style = MaterialTheme.typography.labelSmall,
                        color = ledger.heroOnCardMuted,
                    )
                    Text(
                        text = "${GstCalculator.formatQty(summary.totalQtyKg)} kg",
                        style = LedgerNumberStyle.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                        color = ledger.heroOnCard,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ledger.heroGoldAccent.copy(alpha = 0.18f),
                ) {
                    Text(
                        text = "${summary.invoiceCount} ${if (summary.invoiceCount == 1) "Invoice" else "Invoices"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ledger.heroGoldAccent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryKpiBlock(
    label: String,
    value: String,
    caption: String,
    modifier: Modifier = Modifier,
    valueColor: androidx.compose.ui.graphics.Color,
) {
    val ledger = TeaGstThemeDefaults.ledgerColors
    Column(modifier = modifier) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                letterSpacing = 0.5.sp,
            ),
            color = ledger.heroOnCardMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = LedgerNumberStyle.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = caption,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = ledger.heroOnCardMuted.copy(alpha = 0.9f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SalesCardList(
    entries: List<SaleEntry>,
    onEditSale: (SaleEntry) -> Unit,
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 84.dp),
    ) {
        itemsIndexed(
            items = entries,
            key = { _, item -> item.id.ifBlank { "${item.date}_${item.billNo}" } },
        ) { index, entry ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEditSale(entry) }
                    .testTag("sale_card_$index"),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "#${index + 1}",
                                    style = LedgerNumberStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = entry.billNo,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = GstCalculator.formatDisplayDate(entry.date),
                            style = LedgerNumberStyle.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (entry.buyerName.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = entry.buyerName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column {
                            Text(
                                text = "${GstCalculator.formatQty(entry.qtyKg)} kg × ${GstCalculator.formatInr(entry.rate)}",
                                style = LedgerNumberStyle.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Taxable ${GstCalculator.formatInr(entry.taxableAmount, false)} · CGST ${GstCalculator.formatInr(entry.cgstAmount, false)} · SGST ${GstCalculator.formatInr(entry.sgstAmount, false)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = GstCalculator.formatInr(entry.totalAmount),
                            style = LedgerNumberStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyMonthState(onAddClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_ledger_1797612032239),
            contentDescription = stringResource(R.string.cd_empty_ledger),
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .clip(MaterialTheme.shapes.large),
            contentScale = ContentScale.FillWidth,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.empty_month_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.empty_month_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        FilledTonalButton(
            onClick = onAddClick,
            modifier = Modifier.testTag("empty_add_sale_button"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.add_sale))
        }
    }
}
