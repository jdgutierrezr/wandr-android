package com.kotlin.wandr.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A completed or abandoned row of `quest_completions`. */
@Serializable
data class StatsCompletionDto(
    @SerialName("quest_id") val questId: String,
    val status: String,
    @SerialName("completed_at") val completedAt: String? = null,
)

@Serializable
data class StatsQuestDto(
    val id: String,
    @SerialName("place_id") val placeId: String,
)

@Serializable
data class StatsPlaceDto(
    val id: String,
    val category: String,
    val latitude: Double,
    val longitude: Double,
)
