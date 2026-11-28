package com.kotlin.wandr.domain

import com.kotlin.wandr.domain.model.CategoryShare
import com.kotlin.wandr.domain.model.MonthCount
import com.kotlin.wandr.domain.model.MyStats
import com.kotlin.wandr.domain.model.StatsCompletion
import com.kotlin.wandr.domain.model.StatsPlace
import com.kotlin.wandr.domain.model.TimeSlot
import com.kotlin.wandr.domain.model.TimeSlotShare
import com.kotlin.wandr.domain.model.distanceMetersTo
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

private const val TOP_CATEGORIES = 3
private const val MONTHS_SHOWN = 6

/** Hours and months are always read in Bogota time, the same as on iOS. */
val STATS_ZONE: ZoneId = ZoneId.of("America/Bogota")

/**
 * @param questPlaces id of the place of each quest, by quest id.
 */
fun calculateMyStats(
    completions: List<StatsCompletion>,
    questPlaces: Map<String, String>,
    places: List<StatsPlace>,
    now: Instant,
    zone: ZoneId = STATS_ZONE,
): MyStats {
    val placesById = places.associateBy { it.id }
    val completed = completions.filter { it.isCompleted }
    val abandoned = completions.size - completed.size
    val dates = completed.mapNotNull { it.completedAt?.atZone(zone) }
    // Oldest first, needed for the distance
    val visited = completed
        .sortedBy { it.completedAt }
        .mapNotNull { placesById[questPlaces[it.questId]] }
    val timeSlots = timeSlotShares(dates.map { timeSlotOf(it.hour) })

    return MyStats(
        completed = completed.size,
        abandoned = abandoned,
        completionRate = if (completions.isEmpty()) null else percent(completed.size, completions.size),
        distinctPlaces = visited.distinctBy { it.id }.size,
        topCategories = topCategories(visited),
        mainTimeSlot = if (dates.isEmpty()) null else timeSlots.maxByOrNull { it.percent }?.slot,
        timeSlots = timeSlots,
        months = lastMonths(dates.map { YearMonth.from(it) }, YearMonth.from(now.atZone(zone))),
        distanceKm = distanceKm(visited),
        calculatedAtMillis = now.toEpochMilli(),
    )
}

private fun percent(part: Int, total: Int): Int =
    if (total == 0) 0 else (part * 100.0 / total).roundToInt()

/** Most visited categories first. Ties are sorted by name. */
private fun topCategories(visited: List<StatsPlace>): List<CategoryShare> =
    visited.groupingBy { it.category }.eachCount().entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .take(TOP_CATEGORIES)
        .map { CategoryShare(it.key, percent(it.value, visited.size)) }

private fun timeSlotOf(hour: Int): TimeSlot = when (hour) {
    in 6..11 -> TimeSlot.MORNING
    in 12..17 -> TimeSlot.AFTERNOON
    else -> TimeSlot.NIGHT
}

private fun timeSlotShares(slots: List<TimeSlot>): List<TimeSlotShare> =
    TimeSlot.entries.map { slot -> TimeSlotShare(slot, percent(slots.count { it == slot }, slots.size)) }

/** Months without quests stay with 0, so the chart has no gaps. */
private fun lastMonths(completedMonths: List<YearMonth>, current: YearMonth): List<MonthCount> {
    val countByMonth = completedMonths.groupingBy { it }.eachCount()
    return (MONTHS_SHOWN - 1 downTo 0).map { monthsAgo ->
        val month = current.minusMonths(monthsAgo.toLong())
        MonthCount(month.toString(), countByMonth[month] ?: 0)
    }
}

private fun distanceKm(visited: List<StatsPlace>): Double =
    visited.zipWithNext { from, to -> from.location.distanceMetersTo(to.location) }.sum() / 1_000
