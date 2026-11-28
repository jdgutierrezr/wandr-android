package com.kotlin.wandr.domain

import com.kotlin.wandr.domain.model.ActivityInsights
import com.kotlin.wandr.domain.model.CommonValue
import com.kotlin.wandr.domain.model.GroupSummary
import com.kotlin.wandr.domain.model.UserActivity
import java.time.Duration
import java.time.Instant
import kotlin.math.roundToInt

/** A user is inactive after this time without opening the app. */
private val INACTIVE_AFTER: Duration = Duration.ofDays(14)

/** BQ9. A user who never opened the app also counts as inactive. */
fun calculateActivityInsights(users: List<UserActivity>, now: Instant): ActivityInsights {
    val limit = now.minus(INACTIVE_AFTER)
    val (inactive, active) = users.partition { it.lastOpened == null || it.lastOpened.isBefore(limit) }
    return ActivityInsights(summarize(inactive), summarize(active), now.toEpochMilli())
}

private fun summarize(group: List<UserActivity>) = GroupSummary(
    users = group.size,
    ageRange = mostCommon(group.mapNotNull { it.ageRange }),
    occupation = mostCommon(group.mapNotNull { it.occupation }),
    notificationsOffPercent = percent(group.count { !it.notificationsEnabled }, group.size),
    topCategory = mostCommon(group.mapNotNull { it.topCategory }),
    neverFinishedPercent = percent(group.count { it.completedQuests == 0 }, group.size),
    abandonMorePercent = percent(group.count { it.abandonedQuests > it.completedQuests }, group.size),
    averageCompleted = group.map { it.completedQuests }.averageOrZero(),
)

/** Ties are broken by name. The percentage is over the users that have a value. */
private fun mostCommon(values: List<String>): CommonValue? {
    val counts = values.groupingBy { it }.eachCount()
    val top = counts.entries.minWithOrNull(
        compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key },
    ) ?: return null
    return CommonValue(top.key, percent(top.value, values.size))
}

private fun percent(part: Int, total: Int): Int =
    if (total == 0) 0 else (part * 100.0 / total).roundToInt()

private fun List<Int>.averageOrZero(): Double = if (isEmpty()) 0.0 else average()
