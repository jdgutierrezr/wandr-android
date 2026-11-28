package com.kotlin.wandr.core.event

import com.kotlin.wandr.core.di.ApplicationScope
import com.kotlin.wandr.data.local.MyStatsCache
import com.kotlin.wandr.data.local.WandrDatabase
import com.kotlin.wandr.data.repository.PhotoJournalRepository
import com.kotlin.wandr.data.repository.ProfileRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CacheInvalidator @Inject constructor(
    private val eventBus: AppEventBus,
    private val profileRepository: ProfileRepository,
    private val database: WandrDatabase,
    private val photoJournal: PhotoJournalRepository,
    private val myStatsCache: MyStatsCache,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val started = AtomicBoolean(false)

    fun start() {
        if (!started.compareAndSet(false, true)) return

        eventBus.subscribe<AppEvent.QuestCompleted>()
            .onEach { profileRepository.refreshAll() }
            .launchIn(scope)

        eventBus.subscribe<AppEvent.SignedOut>()
            .onEach {
                withContext(Dispatchers.IO) { database.clearAllTables() }
                // the photos are private: nothing stays after logging out
                photoJournal.clear()
                myStatsCache.clear()
            }
            .launchIn(scope)
    }
}
