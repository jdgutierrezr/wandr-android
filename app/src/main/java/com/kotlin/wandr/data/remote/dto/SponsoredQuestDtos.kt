package com.kotlin.wandr.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SponsoredCompletionDto(
    @SerialName("quest_id")
    val questId: String,

    @SerialName("completed_at")
    val completedAt: String? = null,

    val status: String,
)

@Serializable
data class SponsoredUserDto(
    val id: String,
    val name: String,
)

@Serializable
data class SponsoredQuestAttemptDto(
    val id: String,
)

@Serializable
data class SponsoredQuestDto(
    val id: String,

    @SerialName("quest_id")
    val questId: String,

    @SerialName("sponsor_name")
    val sponsorName: String,

    val description: String? = null,

    @SerialName("is_active")
    val isActive: Boolean = true,
)

@Serializable
data class SponsoredQuestDetailDto(
    val id: String,
    val title: String,
    val description: String? = null,

    @SerialName("estimated_duration")
    val estimatedDuration: Int? = null,

    val places: SponsoredQuestPlaceDto? = null,
)

@Serializable
data class SponsoredQuestPlaceDto(
    val name: String? = null,
    val category: String? = null,

    @SerialName("average_rating")
    val averageRating: Double? = null,
)
