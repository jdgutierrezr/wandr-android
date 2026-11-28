package com.kotlin.wandr.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class JournalCompletionDto(
    @SerialName("quest_id") val questId: String,
    @SerialName("completed_at") val completedAt: String? = null,
    val quests: JournalQuestDto? = null,
    @SerialName("quest_objective_completions") val proofs: List<JournalProofDto> = emptyList(),
)

@Serializable
data class JournalQuestDto(
    val title: String,
    val places: JournalPlaceDto? = null,
)

@Serializable
data class JournalPlaceDto(
    val name: String? = null,
    val category: String? = null,
)

@Serializable
data class JournalProofDto(
    @SerialName("objective_id") val objectiveId: String,
    @SerialName("proof_photo") val proofPhoto: String? = null,
    @SerialName("completed_at") val completedAt: String? = null,
)
