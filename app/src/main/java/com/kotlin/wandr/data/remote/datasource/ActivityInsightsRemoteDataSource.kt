package com.kotlin.wandr.data.remote.datasource

import com.kotlin.wandr.data.remote.dto.Bq9HistoryDto
import com.kotlin.wandr.data.remote.dto.Bq9LastOpenDto
import com.kotlin.wandr.data.remote.dto.Bq9ProfileDto
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import javax.inject.Inject
import javax.inject.Singleton

/** BQ9: the functions of `bq9_activity_insights.sql`. */
@Singleton
class ActivityInsightsRemoteDataSource @Inject constructor(
    private val supabase: SupabaseClient,
) {
    /** Saves "now" as the last time the logged-in user opened the app. */
    suspend fun touchLastOpened() {
        supabase.requireUserId()
        supabase.postgrest.rpc("touch_last_opened")
    }

    suspend fun profiles(): List<Bq9ProfileDto> =
        supabase.postgrest.rpc("bq9_user_profiles").decodeList()

    suspend fun lastOpens(): List<Bq9LastOpenDto> =
        supabase.postgrest.rpc("bq9_user_last_open").decodeList()

    suspend fun questHistory(): List<Bq9HistoryDto> =
        supabase.postgrest.rpc("bq9_user_quest_history").decodeList()
}
