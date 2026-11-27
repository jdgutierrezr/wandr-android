package com.kotlin.wandr.data.remote.datasource

import com.kotlin.wandr.data.remote.dto.StatsCompletionDto
import com.kotlin.wandr.data.remote.dto.StatsPlaceDto
import com.kotlin.wandr.data.remote.dto.StatsQuestDto
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import javax.inject.Inject
import javax.inject.Singleton

/** The three independent queries behind "My stats". */
@Singleton
class MyStatsRemoteDataSource @Inject constructor(
    private val supabase: SupabaseClient,
) {
    /** The user filter is needed: the security rules also let us read the rows of friends. */
    suspend fun finishedCompletions(): List<StatsCompletionDto> =
        supabase.from("quest_completions")
            .select(Columns.raw("quest_id, status, completed_at")) {
                filter {
                    eq("user_id", supabase.requireUserId())
                    isIn("status", listOf("completed", "abandoned"))
                }
            }
            .decodeList()

    suspend fun quests(): List<StatsQuestDto> =
        supabase.from("quests")
            .select(Columns.raw("id, place_id"))
            .decodeList()

    suspend fun places(): List<StatsPlaceDto> =
        supabase.from("places")
            .select(Columns.raw("id, category, latitude, longitude"))
            .decodeList()
}
