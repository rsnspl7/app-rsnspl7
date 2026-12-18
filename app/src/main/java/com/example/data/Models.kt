package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class SellerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessName: String = "",
    val gstin: String = "",
    val address: String = "",
    val defaultRate: Double = 0.0,
    val billPrefix: String = "TL-",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SaleEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val monthKey: String = "",
    val date: String = "",
    val billNo: String = "",
    val buyerName: String = "",
    val qtyKg: Double = 0.0,
    val rate: Double = 0.0,
    val taxableAmount: Double = 0.0,
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class GstBreakdown(
    val qtyKg: Double,
    val rate: Double,
    val taxableAmount: Double,
    val cgstAmount: Double,
    val sgstAmount: Double,
    val totalGst: Double,
    val totalAmount: Double,
)

data class MonthSummary(
    val invoiceCount: Int = 0,
    val totalQtyKg: Double = 0.0,
    val totalTaxable: Double = 0.0,
    val totalCgst: Double = 0.0,
    val totalSgst: Double = 0.0,
    val totalGst: Double = 0.0,
    val grandTotal: Double = 0.0,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
