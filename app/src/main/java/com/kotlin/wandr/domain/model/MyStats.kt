package com.kotlin.wandr.domain.model

import kotlinx.serialization.Serializable
import java.time.Instant

data class StatsCompletion(
    val questId: String,
    val isCompleted: Boolean,
    val completedAt: Instant?,
)

data class StatsPlace(
    val id: String,
    val category: String,
    val location: GeoPoint,
)

@Serializable
enum class TimeSlot { MORNING, AFTERNOON, NIGHT }

@Serializable
data class CategoryShare(val category: String, val percent: Int)

@Serializable
data class TimeSlotShare(val slot: TimeSlot, val percent: Int)

@Serializable
data class MonthCount(val month: String, val completed: Int)

@Serializable
data class MyStats(
    val completed: Int,
    val abandoned: Int,
    val completionRate: Int?,
    val distinctPlaces: Int,
    val topCategories: List<CategoryShare>,
    val mainTimeSlot: TimeSlot?,
    val timeSlots: List<TimeSlotShare>,
    val months: List<MonthCount>,
    val distanceKm: Double,
    val calculatedAtMillis: Long,
)
