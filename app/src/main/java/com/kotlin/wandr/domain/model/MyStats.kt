package com.kotlin.wandr.domain.model

import kotlinx.serialization.Serializable
import java.time.Instant

/** A completed or abandoned quest of the user. */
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

/** [month] uses the format yyyy-MM. */
@Serializable
data class MonthCount(val month: String, val completed: Int)

/** Everything the "My stats" screen shows. It is also saved on the phone to show it offline. */
@Serializable
data class MyStats(
    val completed: Int,
    val abandoned: Int,
    /** Null when there are no completed or abandoned quests. */
    val completionRate: Int?,
    val distinctPlaces: Int,
    val topCategories: List<CategoryShare>,
    /** Null when there are no completed quests. */
    val mainTimeSlot: TimeSlot?,
    val timeSlots: List<TimeSlotShare>,
    /** Last 6 months, oldest first. */
    val months: List<MonthCount>,
    /** Straight line between the visited places, in the order they were completed. */
    val distanceKm: Double,
    val calculatedAtMillis: Long,
)
