package com.kotlin.wandr.domain.model

import java.time.LocalDate

data class JournalPhotoSource(
    val source: String,
    val size: String,
    val loads: Int,
    val avgMs: Int?,
    val p95Ms: Int?,
    val sharePct: Double,
) {
    val isCache get() = source == "memory" || source == "disk"
}

data class JournalPhotoLoadDay(
    val day: LocalDate,
    val loads: Int,
    val avgMs: Int?,
    val cachePct: Double,
)

data class JournalPhotoLoadReport(
    val sources: List<JournalPhotoSource>,
    val days: List<JournalPhotoLoadDay>,
) {
    val thumbnails get() = sources.filter { it.size == "thumbnail" }
    val fullSize get() = sources.filter { it.size == "full" }
    val loads get() = sources.sumOf { it.loads }
    val thumbnailLoads get() = thumbnails.sumOf { it.loads }

    val cachePct: Double?
        get() = if (thumbnailLoads == 0) null else 100.0 * thumbnails.filter { it.isCache }.sumOf { it.loads } / thumbnailLoads

    val avgMs: Int?
        get() = if (thumbnailLoads == 0) null else (thumbnails.sumOf { (it.avgMs ?: 0).toLong() * it.loads } / thumbnailLoads).toInt()
}
