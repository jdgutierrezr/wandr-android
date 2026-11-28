package com.kotlin.wandr.data.repository

import com.kotlin.wandr.core.error.safeCall
import com.kotlin.wandr.data.remote.dto.JournalPhotoLoadDayDto
import com.kotlin.wandr.data.remote.dto.JournalPhotoSourceDto
import com.kotlin.wandr.domain.model.JournalPhotoLoadDay
import com.kotlin.wandr.domain.model.JournalPhotoLoadReport
import com.kotlin.wandr.domain.model.JournalPhotoSource
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JournalPhotoLoadRepository @Inject constructor(
    private val supabase: SupabaseClient,
) {
    suspend fun report(): Result<JournalPhotoLoadReport> = safeCall {
        coroutineScope {
            val sources = async { supabase.postgrest.rpc("get_journal_photo_load").decodeList<JournalPhotoSourceDto>() }
            val days = async { supabase.postgrest.rpc("get_journal_photo_load_daily").decodeList<JournalPhotoLoadDayDto>() }
            JournalPhotoLoadReport(
                sources = sources.await().map { it.toDomain() },
                days = days.await().map { it.toDomain() }.sortedByDescending { it.day },
            )
        }
    }
}

internal fun JournalPhotoSourceDto.toDomain() = JournalPhotoSource(
    source = source ?: "unknown",
    size = photoSize ?: "unknown",
    loads = loads,
    avgMs = avgMs,
    p95Ms = p95Ms,
    sharePct = sharePct,
)

internal fun JournalPhotoLoadDayDto.toDomain() = JournalPhotoLoadDay(
    day = LocalDate.parse(day.take(10)),
    loads = loads,
    avgMs = avgMs,
    cachePct = cachePct,
)
