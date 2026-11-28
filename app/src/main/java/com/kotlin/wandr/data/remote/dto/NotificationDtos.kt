
package com.kotlin.wandr.data.remote.dto

import com.kotlin.wandr.domain.model.AppNotification
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class NotificationDto(
    val id: String,

    @SerialName("user_id")
    val userId: String,

    val type: String,

    val content: String? = null,

    @SerialName("read_status")
    val readStatus: Boolean = false,

    @SerialName("created_at")
    val createdAt: String,
) {
    fun toDomain(): AppNotification =
        AppNotification(
            id = id,
            type = type,
            content = content,
            readStatus = readStatus,
            createdAt = createdAt,
        )
}

@Serializable
data class NotificationReadUpdateDto(
    @SerialName("read_status")
    val readStatus: Boolean = true,
)

