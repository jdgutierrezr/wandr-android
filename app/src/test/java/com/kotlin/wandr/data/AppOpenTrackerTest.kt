package com.kotlin.wandr.data

import com.kotlin.wandr.core.network.ConnectivityObserver
import com.kotlin.wandr.data.local.PendingOpenStore
import com.kotlin.wandr.data.remote.datasource.ActivityInsightsRemoteDataSource
import com.kotlin.wandr.data.repository.AppOpenTracker
import com.kotlin.wandr.data.repository.AuthRepository
import com.kotlin.wandr.domain.model.SessionState
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class AppOpenTrackerTest {

    private class FakeStore(override var isPending: Boolean = false) : PendingOpenStore

    private class FakeConnectivity(online: Boolean) : ConnectivityObserver {
        override val status = MutableStateFlow(online)
    }

    private val remote = mockk<ActivityInsightsRemoteDataSource>(relaxUnitFun = true)
    private val store = FakeStore()
    private val auth = mockk<AuthRepository> {
        every { sessionState } returns MutableStateFlow(SessionState.SignedIn("u1"))
    }

    @Test
    fun `an open without internet is kept and sent when the connection returns`() =
        runTest(UnconfinedTestDispatcher()) {
            val connectivity = FakeConnectivity(online = false)
            val tracker = AppOpenTracker(remote, store, connectivity, auth, backgroundScope)
            tracker.start()

            tracker.onAppOpened()
            assertTrue(store.isPending)
            coVerify(exactly = 0) { remote.touchLastOpened() }

            connectivity.status.value = true

            coVerify(exactly = 1) { remote.touchLastOpened() }
            assertFalse(store.isPending)
        }

    @Test
    fun `if sending fails the open stays pending`() = runTest(UnconfinedTestDispatcher()) {
        coEvery { remote.touchLastOpened() } throws IOException("offline")
        val tracker = AppOpenTracker(remote, store, FakeConnectivity(online = true), auth, backgroundScope)

        tracker.onAppOpened()

        assertTrue(store.isPending)
    }
}
