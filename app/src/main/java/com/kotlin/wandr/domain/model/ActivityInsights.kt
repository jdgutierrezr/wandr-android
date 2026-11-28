package com.kotlin.wandr.domain.model

import kotlinx.serialization.Serializable
import java.time.Instant

data class UserActivity(
    val lastOpened: Instant?,
    val ageRange: String?,
    val occupation: String?,
    val notificationsEnabled: Boolean,
    val completedQuests: Int,
    val abandonedQuests: Int,
    val topCategory: String?,
)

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
    val abandonMorePercent: Int,
    val averageCompleted: Double,
)

@Serializable
data class ActivityInsights(
    val inactive: GroupSummary,
    val active: GroupSummary,
    val calculatedAtMillis: Long,
)
