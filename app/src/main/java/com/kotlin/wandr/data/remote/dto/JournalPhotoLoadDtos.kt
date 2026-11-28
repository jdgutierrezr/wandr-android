package com.kotlin.wandr.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class JournalPhotoSourceDto(
    val source: String? = null,
    @SerialName("photo_size") val photoSize: String? = null,
    val loads: Int = 0,
    @SerialName("avg_ms") val avgMs: Int? = null,
    @SerialName("p95_ms") val p95Ms: Int? = null,
    @SerialName("share_pct") val sharePct: Double = 0.0,
)

@Serializable
data class JournalPhotoLoadDayDto(
    val day: String,
    val loads: Int = 0,
    @SerialName("avg_ms") val avgMs: Int? = null,
    @SerialName("cache_pct") val cachePct: Double = 0.0,
)
