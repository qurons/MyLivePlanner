package uz.mylive.planner.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Read models for screens that show server data directly (not part of the offline sync set).
// Money comes as JSON numbers and is read into exact minor units (MinorUnitsSerializer); dates as ISO strings ("2027-05-01", "2026-12-18T09:00:00Z").

@Serializable
data class CategoryDto(val id: String, val name: String, val type: String = "EXPENSE")

@Serializable
data class BudgetDto(
    val id: String,
    val categoryId: String,
    val periodMonth: String,
    @SerialName("limitAmount") @Serializable(with = MinorUnitsSerializer::class) val limitMinor: Long,
    val currency: String = "UZS",
)

@Serializable
data class RemoteTransactionDto(
    val id: String,
    val type: String,
    @SerialName("amount") @Serializable(with = MinorUnitsSerializer::class) val amountMinor: Long,
    /** The amount in the user's base currency, converted by the server at the day's rate. */
    @SerialName("amountBase") @Serializable(with = MinorUnitsSerializer::class) val amountBaseMinor: Long? = null,
    val currency: String? = null,
    val categoryId: String? = null,
    val occurredAt: String? = null,
)

@Serializable
data class SavingsGoalDto(
    val id: String,
    val title: String,
    @SerialName("targetAmount") @Serializable(with = MinorUnitsSerializer::class) val targetMinor: Long,
    @SerialName("currentAmount") @Serializable(with = MinorUnitsSerializer::class) val currentMinor: Long = 0L,
    val currency: String = "UZS",
    val dueDate: String? = null,
)

/**
 * `GET /finance/summary`: the server's figures for a period, all in the user's base [currency]
 * (other currencies converted at the Central Bank rate). [dailySafeSpendMinor] is 0 when no budget
 * is set for the month.
 */
@Serializable
data class FinanceSummaryDto(
    val currency: String,
    @SerialName("totalIncome") @Serializable(with = MinorUnitsSerializer::class) val incomeMinor: Long = 0L,
    @SerialName("totalExpense") @Serializable(with = MinorUnitsSerializer::class) val expenseMinor: Long = 0L,
    @SerialName("totalBalance") @Serializable(with = MinorUnitsSerializer::class) val balanceMinor: Long = 0L,
    @SerialName("monthlyBudgetLimit") @Serializable(with = MinorUnitsSerializer::class) val budgetLimitMinor: Long = 0L,
    @SerialName("monthlyBudgetRemaining") @Serializable(with = MinorUnitsSerializer::class) val budgetRemainingMinor: Long = 0L,
    @SerialName("dailySafeSpend") @Serializable(with = MinorUnitsSerializer::class) val dailySafeSpendMinor: Long = 0L,
)

@Serializable
data class LifeAreaDto(val id: String, val code: String? = null, val name: String, val sortOrder: Int = 0)

@Serializable
data class LifeWheelScoreDto(val areaId: String, val score: Int, val assessedAt: String? = null)

@Serializable
data class VisionDto(val id: String, val areaId: String? = null, val statement: String, val horizonYear: Int)

@Serializable
data class OdysseyPlanDto(
    val id: String,
    val variant: Int,
    val title: String,
    val resources: Int = 50,
    val likeability: Int = 50,
    val confidence: Int = 50,
    val coherence: Int = 50,
    val chosen: Boolean = false,
)

@kotlinx.serialization.Serializable
data class CalendarFeedDto(val url: String, val webcalUrl: String)
