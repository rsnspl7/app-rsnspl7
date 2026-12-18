package com.example.ui.sales

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GstCalculator
import com.example.data.MonthSummary
import com.example.data.SaleEntry
import com.example.data.SalesRepository
import com.example.data.SellerProfile
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class RegisterViewMode { TABLE, CARDS }

@OptIn(ExperimentalCoroutinesApi::class)
class SalesViewModel(
    private val repository: SalesRepository,
    private val currentUserId: String,
) : ViewModel() {

    private val _selectedMonthKey = MutableStateFlow(GstCalculator.currentMonthKey())
    val selectedMonthKey: StateFlow<String> = _selectedMonthKey.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _viewMode = MutableStateFlow(RegisterViewMode.TABLE)
    val viewMode: StateFlow<RegisterViewMode> = _viewMode.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _retryTrigger = MutableStateFlow(0)

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val sellerProfile: StateFlow<SellerProfile?> = _retryTrigger
        .flatMapLatest {
            repository.observeSellerProfile(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Unable to observe seller profile", firestoreError ?: error)
                    emit(null)
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null,
        )

    val salesState: StateFlow<UiState<List<SaleEntry>>> =
        combine(_selectedMonthKey, _retryTrigger) { monthKey, _ -> monthKey }
            .flatMapLatest { monthKey ->
                repository.observeSalesForMonth(currentUserId, monthKey)
                    .map<List<SaleEntry>, UiState<List<SaleEntry>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing sales for $monthKey", rootError)
                        emit(UiState.Error(rootError.message ?: "Unable to load sales register."))
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    val filteredSales: StateFlow<List<SaleEntry>> =
        combine(salesState, _searchQuery) { state, query ->
            val list = (state as? UiState.Success)?.data.orEmpty()
            val q = query.trim().lowercase()
            if (q.isEmpty()) {
                list
            } else {
                list.filter { entry ->
                    entry.billNo.lowercase().contains(q) ||
                        entry.buyerName.lowercase().contains(q) ||
                        GstCalculator.formatDisplayDate(entry.date).contains(q)
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList(),
        )

    val monthSummary: StateFlow<MonthSummary> = salesState
        .map { state ->
            val entries = (state as? UiState.Success)?.data.orEmpty()
            GstCalculator.computeSummary(entries)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = MonthSummary(),
        )

    fun shiftMonth(delta: Int) {
        _selectedMonthKey.value = GstCalculator.shiftMonth(_selectedMonthKey.value, delta)
    }

    fun jumpToCurrentMonth() {
        _selectedMonthKey.value = GstCalculator.currentMonthKey()
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleViewMode() {
        _viewMode.value = if (_viewMode.value == RegisterViewMode.TABLE) {
            RegisterViewMode.CARDS
        } else {
            RegisterViewMode.TABLE
        }
    }

    fun retry() {
        _retryTrigger.value += 1
    }

    fun suggestNextBillNo(): String {
        val currentEntries = (salesState.value as? UiState.Success)?.data.orEmpty()
        val prefix = sellerProfile.value?.billPrefix ?: "TL-"
        return GstCalculator.suggestNextBillNo(currentEntries, prefix)
    }

    fun saveSale(
        existingId: String?,
        date: String,
        billNo: String,
        buyerName: String,
        qtyKg: Double,
        rate: Double,
        onComplete: (Boolean, String?) -> Unit,
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = if (existingId == null) {
                repository.addSale(date, billNo, buyerName, qtyKg, rate)
            } else {
                repository.updateSale(existingId, date, billNo, buyerName, qtyKg, rate)
            }
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    val savedMonth = date.trim().take(7)
                    if (savedMonth.matches(Regex("^\\d{4}-(0[1-9]|1[0-2])$")) && savedMonth != _selectedMonthKey.value) {
                        _selectedMonthKey.value = savedMonth
                    }
                    _snackbarEvents.tryEmit(
                        if (existingId == null) "Invoice $billNo added." else "Invoice $billNo updated."
                    )
                    onComplete(true, null)
                },
                onFailure = { error ->
                    val msg = error.message ?: "Failed to save invoice."
                    onComplete(false, msg)
                },
            )
        }
    }

    fun deleteSale(entry: SaleEntry, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteSale(entry.id)
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _snackbarEvents.tryEmit("Invoice ${entry.billNo} deleted.")
                    onComplete(true)
                },
                onFailure = { error ->
                    _snackbarEvents.tryEmit(error.message ?: "Unable to delete invoice.")
                    onComplete(false)
                },
            )
        }
    }

    fun saveProfile(
        businessName: String,
        gstin: String,
        address: String,
        defaultRate: Double,
        billPrefix: String,
        onComplete: (Boolean, String?) -> Unit,
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.saveSellerProfile(
                existingProfile = sellerProfile.value,
                businessName = businessName,
                gstin = gstin,
                address = address,
                defaultRate = defaultRate,
                billPrefix = billPrefix,
            )
            _isSaving.value = false
            result.fold(
                onSuccess = {
                    _snackbarEvents.tryEmit("Seller profile saved.")
                    onComplete(true, null)
                },
                onFailure = { error ->
                    onComplete(false, error.message ?: "Failed to save profile.")
                },
            )
        }
    }

    fun notifyMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    private companion object {
        const val TAG = "SalesViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
