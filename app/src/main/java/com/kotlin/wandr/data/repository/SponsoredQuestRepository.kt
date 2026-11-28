package com.kotlin.wandr.data.repository

import com.kotlin.wandr.core.error.safeCall
import com.kotlin.wandr.data.local.SponsoredQuestCache
import com.kotlin.wandr.data.remote.datasource.SponsoredQuestRemoteDataSource
import com.kotlin.wandr.domain.model.ActiveUser
import com.kotlin.wandr.domain.model.SponsoredQuest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

enum class SponsoredQuestDataSource {
    NETWORK,
    MEMORY_CACHE,
    LOCAL_STORAGE,
}

data class SponsoredQuestResult(
    val user: ActiveUser,
    val source: SponsoredQuestDataSource,
) {
    val isSaved: Boolean
        get() = source == SponsoredQuestDataSource.LOCAL_STORAGE
}

interface SponsoredQuestRepository {

    suspend fun fetchCurrentUserActivity(
        forceRefresh: Boolean = false,
    ): Result<SponsoredQuestResult>

    suspend fun clearCache()
}

@Singleton
class SponsoredQuestRepositoryImpl @Inject constructor(
    private val remote: SponsoredQuestRemoteDataSource,
    private val cache: SponsoredQuestCache,
    private val clock: Clock,
) : SponsoredQuestRepository {

    override suspend fun fetchCurrentUserActivity(
        forceRefresh: Boolean,
    ): Result<SponsoredQuestResult> = safeCall {

        val userId = remote.currentUserId()

        // 1. Check memory cache.
        if (!forceRefresh) {

            cache.readMemory(userId)?.let { cached ->

                return@safeCall SponsoredQuestResult(
                    user = cached,
                    source = SponsoredQuestDataSource.MEMORY_CACHE,
                )
            }
        }

        // 2. Request fresh data from Supabase.
        val fresh = safeCall {
            downloadUserActivity(userId)
        }

        fresh.getOrNull()?.let { user ->

            check(remote.currentUserId() == userId) {
                "User session changed."
            }

            cache.write(user)

            return@safeCall SponsoredQuestResult(
                user = user,
                source = SponsoredQuestDataSource.NETWORK,
            )
        }

        // 3. Fall back to local storage.
        check(remote.currentUserId() == userId) {
            "User session changed."
        }

        cache.readLocal(userId)?.let { saved ->

            return@safeCall SponsoredQuestResult(
                user = saved,
                source = SponsoredQuestDataSource.LOCAL_STORAGE,
            )
        }

        // 4. No available data.
        throw fresh.exceptionOrNull()
            ?: IllegalStateException(
                "Could not load sponsored quest opportunities."
            )
    }

    override suspend fun clearCache() {
        cache.clear(remote.currentUserId())
    }

    private suspend fun downloadUserActivity(
        userId: String,
    ): ActiveUser = coroutineScope {

        val zone = ZoneId.of("America/Bogota")

        val startOfMonth = clock.instant()
            .atZone(zone)
            .toLocalDate()
            .withDayOfMonth(1)
            .atStartOfDay(zone)
            .toInstant()

        val completionsDeferred = async {
            remote.fetchMonthlyCompletions(
                userId,
                startOfMonth,
            )
        }

        val userDeferred = async {
            remote.fetchUser(userId)
        }

        val attemptsDeferred = async {
            remote.hasSponsoredQuestAttempts(userId)
        }

        val completions = completionsDeferred.await()
        val user = userDeferred.await()
        val hasTriedSponsoredQuest = attemptsDeferred.await()

        val completedQuests = completions.size

        val isEligible =
            completedQuests >= 5 && !hasTriedSponsoredQuest

        val recommendations = if (isEligible) {

            val sponsoredQuests =
                remote.fetchActiveSponsoredQuests()

            val questDetails = remote.fetchQuestDetails(
                sponsoredQuests.map { it.questId }.distinct()
            )

            withContext(Dispatchers.Default) {

                val detailsById =
                    questDetails.associateBy { it.id }

                sponsoredQuests.mapNotNull { sponsored ->

                    val quest =
                        detailsById[sponsored.questId]
                            ?: return@mapNotNull null

                    SponsoredQuest(
                        id = sponsored.id,
                        questId = sponsored.questId,
                        title = quest.title,
                        description = quest.description
                            ?: sponsored.description
                            ?: "",
                        sponsorName = sponsored.sponsorName,
                        duration = quest.estimatedDuration ?: 0,
                        rating = quest.places?.averageRating ?: 0.0,
                        category = quest.places?.category ?: "other",
                    )
                }
            }

        } else {
            emptyList()
        }

        ActiveUser(
            userId = userId,
            name = user.name,
            completedQuests = completedQuests,
            hasTriedSponsoredQuest = hasTriedSponsoredQuest,
            sponsoredQuests = recommendations,
        )
    }
}
