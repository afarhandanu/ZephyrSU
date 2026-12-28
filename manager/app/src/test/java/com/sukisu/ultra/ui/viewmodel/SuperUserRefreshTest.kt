package com.sukisu.ultra.ui.viewmodel

import com.sukisu.ultra.data.model.AppInfo
import com.sukisu.ultra.data.repository.SuperUserRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class SuperUserRefreshTest {
    @Test(timeout = 5000)
    fun manualRefreshRescansAfterAnOlderRequest() = runBlocking {
        // Empty app lists: AppInfo needs a PackageInfo, which unit tests cannot
        // construct. The user-id list tells the stale and fresh results apart.
        val cached = emptyList<AppInfo>() to listOf(0)
        val updated = emptyList<AppInfo>() to listOf(0, 10)
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val requests = mutableListOf<Boolean>()
        val repo = object : SuperUserRepository {
            override suspend fun getAppList(force: Boolean): Result<Pair<List<AppInfo>, List<Int>>> {
                requests += force
                started.complete(Unit)
                release.await()
                // Simulate a missed package broadcast. Only a forced scan sees the change.
                return Result.success(if (force) updated else cached)
            }

            override suspend fun refreshProfiles(currentApps: List<AppInfo>) = error("Unexpected profile refresh")
        }

        val initial = async { SuperUserViewModel.loadApps(useCache = false, repo = repo) }
        started.await()
        val ordinary = async(start = CoroutineStart.UNDISPATCHED) {
            SuperUserViewModel.loadApps(useCache = false, repo = repo)
        }
        val manual = async(start = CoroutineStart.UNDISPATCHED) {
            SuperUserViewModel.loadApps(useCache = false, repo = repo, force = true)
        }
        release.complete(Unit)

        assertSame(cached, initial.await().getOrThrow())
        assertSame(cached, ordinary.await().getOrThrow())
        assertSame(updated, manual.await().getOrThrow())
        assertEquals(listOf(false, true), requests)
    }
}
