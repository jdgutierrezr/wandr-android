package com.kotlin.wandr.data.remote.datasource

import com.kotlin.wandr.data.remote.dto.JournalCompletionDto
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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

    /**
     * One request for every photo that is not on the phone yet. If one path is broken the
     * whole batch fails, so then each photo is signed on its own, in parallel.
     */
    suspend fun signedUrls(paths: List<String>): Map<String, String> {
        if (paths.isEmpty()) return emptyMap()
        val bucket = supabase.storage.from(QUEST_PHOTOS_BUCKET)
        runCatching { bucket.createSignedUrls(1.hours, paths) }.getOrNull()?.let { signed ->
            return signed.associate { it.path to it.signedURL }
        }
        return coroutineScope {
            paths.map { path ->
                async { runCatching { path to bucket.createSignedUrl(path, 1.hours) }.getOrNull() }
            }.awaitAll().filterNotNull().toMap()
        }
    }

    private companion object {
        const val QUEST_PHOTOS_BUCKET = "quest-photos"
    }
}
