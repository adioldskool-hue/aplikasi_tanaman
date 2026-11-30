package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PlantStatus(val label: String) {
    HEALTHY("Sehat"),
    NEEDS_CARE("Perlu Rawat"),
    OVERDUE("Terlewat");

    companion object {
        fun fromRaw(raw: String?): PlantStatus =
            entries.firstOrNull { it.name == raw } ?: HEALTHY
    }
}

enum class ConditionStatus(val label: String) {
    HEALTHY("Sehat"),
    NEEDS_ATTENTION("Perlu Perhatian"),
    CRITICAL("Kritis");

    companion object {
        fun fromRaw(raw: String?): ConditionStatus =
            entries.firstOrNull { it.name == raw } ?: HEALTHY
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val role: String = "staff",
    val zone: String = "Semua Zona",
    val totalChecks: Long = 0L,
    val onTimeChecks: Long = 0L,
    val overdueChecks: Long = 0L,
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Plant(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val assignedUserId: String = "",
    val assignedUserName: String = "",
    val barcode: String = "",
    val name: String = "",
    val species: String = "",
    val zone: String = "",
    val careIntervalHours: Long = 24L,
    val checklistTemplates: List<String> = emptyList(),
    val nextDueAtEpochMs: Long = 0L,
    val status: String = PlantStatus.HEALTHY.name,
    @ServerTimestamp val lastCheckedAt: Timestamp? = null,
    val lastCheckedByUid: String? = null,
    val lastCheckedByName: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun effectiveStatus(nowMs: Long): PlantStatus {
        val base = PlantStatus.fromRaw(status)
        return when {
            nextDueAtEpochMs > 0L && nowMs > nextDueAtEpochMs -> PlantStatus.OVERDUE
            base == PlantStatus.NEEDS_CARE -> PlantStatus.NEEDS_CARE
            nextDueAtEpochMs > 0L && (nextDueAtEpochMs - nowMs) <= 2L * 3_600_000L -> PlantStatus.NEEDS_CARE
            else -> PlantStatus.HEALTHY
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CheckLog(
    @DocumentId val id: String = "",
    val plantId: String = "",
    val plantName: String = "",
    val plantBarcode: String = "",
    val plantZone: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val completedTasks: List<String> = emptyList(),
    val totalTasksCount: Long = 0L,
    val completedTasksCount: Long = 0L,
    val conditionStatus: String = ConditionStatus.HEALTHY.name,
    val wasOverdue: Boolean = false,
    val notes: String? = null,
    val checkedAtEpochMs: Long = 0L,
    val dayKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class PlantUiItem(
    val plant: Plant,
    val hasPendingSync: Boolean
)

data class CheckLogUiItem(
    val log: CheckLog,
    val hasPendingSync: Boolean
)

data class WriteOutcome(
    val queuedOffline: Boolean,
    val message: String
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DailyProductivityStat(
    val dayKey: String,
    val shortLabel: String,
    val onTimeCount: Int,
    val overdueCount: Int
) {
    val total: Int get() = onTimeCount + overdueCount
}

data class EmployeePerformanceStat(
    val userId: String,
    val displayName: String,
    val zone: String,
    val role: String,
    val totalChecks: Int,
    val onTimeChecks: Int,
    val overdueChecks: Int,
    val todayChecks: Int
) {
    val compliancePercent: Int
        get() = if (totalChecks == 0) 100 else ((onTimeChecks * 100f) / totalChecks).toInt().coerceIn(0, 100)
}

data class ZoneStat(
    val zone: String,
    val plantCount: Int,
    val overdueCount: Int,
    val todayChecks: Int
)

data class AnalyticsSummary(
    val todayChecks: Int = 0,
    val todayOnTimePercent: Int = 100,
    val overduePlantsCount: Int = 0,
    val dueSoonPlantsCount: Int = 0,
    val healthyPlantsCount: Int = 0,
    val averageTaskCompletionPercent: Int = 100,
    val last7Days: List<DailyProductivityStat> = emptyList(),
    val employeeStats: List<EmployeePerformanceStat> = emptyList(),
    val zoneStats: List<ZoneStat> = emptyList()
)
