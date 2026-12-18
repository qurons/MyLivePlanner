package uz.mylive.planner.core.network

import kotlinx.serialization.Serializable

// Read models for screens that show server data directly (not part of the offline sync set).
// Money comes as JSON numbers; dates as ISO strings ("2027-05-01", "2026-12-18T09:00:00Z").

@Serializable
data class CategoryDto(val id: String, val name: String, val type: String = "EXPENSE")

@Serializable
data class BudgetDto(val id: String, val categoryId: String, val periodMonth: String, val limitAmount: Double, val currency: String = "UZS")

@Serializable
data class RemoteTransactionDto(
    val id: String,
    val type: String,
    val amount: Double,
    val amountBase: Double? = null,
    val categoryId: String? = null,
    val occurredAt: String? = null,
)

@Serializable
data class SavingsGoalDto(
    val id: String,
    val title: String,
    val targetAmount: Double,
    val currentAmount: Double = 0.0,
    val currency: String = "UZS",
    val dueDate: String? = null,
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
