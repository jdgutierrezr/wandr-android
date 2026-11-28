package com.kotlin.wandr.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class AppNotification(
    val id: String,
    val type: String,
    val content: String?,
    val readStatus: Boolean,
    val createdAt: String,
) {
    val isUnread: Boolean
        get() = !readStatus

    val isSponsoredQuest: Boolean
        get() = type == "sponsored_quest_opportunity"
}
