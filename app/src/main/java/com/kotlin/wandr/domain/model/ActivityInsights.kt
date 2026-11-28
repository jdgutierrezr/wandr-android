package com.kotlin.wandr.domain.model

import kotlinx.serialization.Serializable
import java.time.Instant

/** What we know about one user, without names or emails. */
data class UserActivity(
    val lastOpened: Instant?,
    val ageRange: String?,
    val occupation: String?,
    val notificationsEnabled: Boolean,
    val completedQuests: Int,
    val abandonedQuests: Int,
    val topCategory: String?,
)

/** The most common value of a group and the percentage of users that have it. */
@Serializable
data class CommonValue(val value: String, val percent: Int)

@Serializable
data class GroupSummary(
    val users: Int,
    val ageRange: CommonValue?,
    val occupation: CommonValue?,
    val notificationsOffPercent: Int,
    val topCategory: CommonValue?,
    val neverFinishedPercent: Int,
    /** Users that abandoned more quests than they completed. */
    val abandonMorePercent: Int,
    val averageCompleted: Double,
)

/** BQ9 report: inactive users compared with active ones. Also saved to show it offline. */
@Serializable
data class ActivityInsights(
    val inactive: GroupSummary,
    val active: GroupSummary,
    val calculatedAtMillis: Long,
)
