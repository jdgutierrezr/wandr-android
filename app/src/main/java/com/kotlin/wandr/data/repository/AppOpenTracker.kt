package com.kotlin.wandr.data.repository

import com.kotlin.wandr.core.di.ApplicationScope
import com.kotlin.wandr.core.error.safeCall
import com.kotlin.wandr.core.network.ConnectivityObserver
import com.kotlin.wandr.data.local.PendingOpenStore
import com.kotlin.wandr.data.remote.datasource.ActivityInsightsRemoteDataSource
import com.kotlin.wandr.domain.model.SessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * BQ9 needs the last time each user opened the app. Eventual connectivity: the open is saved on
 * the phone first and sent when there is internet and a session.
 */
@Singleton
class AppOpenTracker @Inject constructor(
    private val remote: ActivityInsightsRemoteDataSource,
    private val store: PendingOpenStore,
    private val connectivity: ConnectivityObserver,
    private val auth: AuthRepository,
    @ApplicationScope private val scope: CoroutineScope,
) {
    /** Stops two sends at the same time. */
    private val mutex = Mutex()

    /** Retries when the connection returns or the user logs in. */
    fun start() {
        combine(connectivity.status, auth.sessionState) { online, session ->
            online && session is SessionState.SignedIn
        }
            .filter { it }
            .onEach { sendPending() }
            .launchIn(scope)
    }

    fun onAppOpened() {
        store.isPending = true
        scope.launch { sendPending() }
    }

    suspend fun sendPending() = mutex.withLock {
        if (store.isPending && connectivity.isOnline()) {
            safeCall { remote.touchLastOpened() }.onSuccess { store.isPending = false }
        }
    }
}
