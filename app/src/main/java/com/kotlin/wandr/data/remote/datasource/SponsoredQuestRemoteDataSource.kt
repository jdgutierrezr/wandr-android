package com.kotlin.wandr.data.remote.datasource

import com.kotlin.wandr.data.remote.dto.SponsoredCompletionDto
import com.kotlin.wandr.data.remote.dto.SponsoredUserDto
import com.kotlin.wandr.data.remote.dto.SponsoredQuestAttemptDto
import com.kotlin.wandr.data.remote.dto.SponsoredQuestDto
import com.kotlin.wandr.data.remote.dto.SponsoredQuestDetailDto
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SponsoredQuestRemoteDataSource @Inject constructor(
    private val supabase: SupabaseClient,
) {

    fun currentUserId(): String =
        supabase.requireUserId()

    suspend fun fetchMonthlyCompletions(
        userId: String,
        startOfMonth: Instant,
    ): List<SponsoredCompletionDto> =
        supabase.from("quest_completions")
            .select(
                Columns.raw("quest_id, completed_at, status")
            ) {
                filter {
                    eq("user_id", userId)
                    eq("status", "completed")
                    gte("completed_at", startOfMonth.toString())
                }
            }
            .decodeList()

    suspend fun fetchUser(
        userId: String,
    ): SponsoredUserDto =
        supabase.from("users")
            .select(Columns.raw("id, name")) {
                filter {
                    eq("id", userId)
                }
            }
            .decodeSingle()

    suspend fun hasSponsoredQuestAttempts(
        userId: String,
    ): Boolean =
        supabase.from("sponsored_quest_attempts")
            .select(Columns.raw("id")) {
                filter {
                    eq("user_id", userId)
                }
                limit(1)
            }
            .decodeList<SponsoredQuestAttemptDto>()
            .isNotEmpty()

    suspend fun fetchActiveSponsoredQuests():
            List<SponsoredQuestDto> =
        supabase.from("sponsored_quests")
            .select(
                Columns.raw(
                    "id, quest_id, sponsor_name, description, is_active"
                )
            ) {
                filter {
                    eq("is_active", true)
                }
            }
            .decodeList()

    suspend fun fetchQuestDetails(
        questIds: List<String>,
    ): List<SponsoredQuestDetailDto> {

        if (questIds.isEmpty()) return emptyList()

        return supabase.from("quests")
            .select(
                Columns.raw(
                    """
                    id,
                    title,
                    description,
                    estimated_duration,
                    places (
                        name,
                        category,
                        average_rating
                    )
                    """.trimIndent()
                )
            ) {
                filter {
                    isIn("id", questIds)
                }
            }
            .decodeList()
    }
}
