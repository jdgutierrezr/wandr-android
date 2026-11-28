package com.kotlin.wandr.data.remote.datasource

import com.kotlin.wandr.data.remote.dto.JournalCompletionDto
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.storage.storage
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.hours

@Singleton
class PhotoJournalRemoteDataSource @Inject constructor(
    private val supabase: SupabaseClient,
) {
    fun userId(): String = supabase.requireUserId()

    suspend fun completedQuests(): List<JournalCompletionDto> =
        supabase.from("quest_completions")
            .select(
                Columns.raw(
                    "quest_id, completed_at, quests(title, places(name, category)), " +
                        "quest_objective_completions(objective_id, proof_photo, completed_at)"
                )
            ) {
                filter {
                    eq("user_id", supabase.requireUserId())
                    eq("status", "completed")
                }
            }
            .decodeList()

    /** One request for every photo that is not on the phone yet. */
    suspend fun signedUrls(paths: List<String>): Map<String, String> {
        if (paths.isEmpty()) return emptyMap()
        return supabase.storage.from(QUEST_PHOTOS_BUCKET)
            .createSignedUrls(1.hours, paths)
            .associate { it.path to it.signedURL }
    }

    private companion object {
        const val QUEST_PHOTOS_BUCKET = "quest-photos"
    }
}
