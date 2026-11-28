package com.kotlin.wandr.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class SponsoredQuest(
    val id: String,
    val questId: String,
    val title: String,
    val description: String,
    val sponsorName: String,
    val duration: Int,
    val rating: Double,
    val category: String,
)

@Serializable
data class ActiveUser(
    val userId: String,
    val name: String,
    val completedQuests: Int,
    val hasTriedSponsoredQuest: Boolean,
    val sponsoredQuests: List<SponsoredQuest>,
) {
    val isEligible: Boolean
        get() = completedQuests >= 5 && !hasTriedSponsoredQuest
}
