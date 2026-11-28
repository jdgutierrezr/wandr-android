package com.kotlin.wandr.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Bq9ProfileDto(
    @SerialName("user_id") val userId: String,
    @SerialName("age_range") val ageRange: String? = null,
    val occupation: String? = null,
    @SerialName("notifications_enabled") val notificationsEnabled: Boolean? = null,
)

@Serializable
data class Bq9LastOpenDto(
    @SerialName("user_id") val userId: String,
    @SerialName("last_opened_epoch") val lastOpenedEpoch: Double? = null,
)

@Serializable
data class Bq9HistoryDto(
    @SerialName("user_id") val userId: String,
    @SerialName("completed_count") val completedCount: Int = 0,
    @SerialName("abandoned_count") val abandonedCount: Int = 0,
    @SerialName("top_category") val topCategory: String? = null,
)
