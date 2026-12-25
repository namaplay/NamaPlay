package com.namaplay.app

import com.namaplay.app.data.repository.IptvRepository
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LiveTvLoadingRound122Test {
    private fun source(path: String): String {
        val candidates = listOf(File(path), File("../$path"), File("app/$path"))
        return candidates.first { it.exists() }.readText()
    }

    @Test fun staleCacheIsNotFresh() {
        assertFalse(
            IptvRepository.cacheFresh(
                1_000L, 1_000L + IptvRepository.CACHE_TTL_MS
            )
        )
    }

    @Test fun playlistFetchIsSharedAndStaleCacheReturnsImmediately() {
        val repo = source(
            "app/src/main/java/com/namaplay/app/data/repository/IptvRepository.kt"
        )
        assertTrue(repo.contains("private val inFlight"))
        assertTrue(repo.contains("SupervisorJob() + Dispatchers.IO"))
        assertTrue(repo.contains("startFetch(playlistUrl)\n            return cached.second"))
        assertTrue(repo.contains("return startFetch(playlistUrl).await()"))
    }

    @Test fun filterReselectAndGenerationGuard() {
        val vm = source(
            "app/src/main/java/com/namaplay/app/ui/tv/LiveTvViewModel.kt"
        )
        assertTrue(vm.contains("selectedCountry == country"))
        assertTrue(vm.contains("selectedCategory == category"))
        assertTrue(vm.contains("val generation = ++loadGeneration"))
        assertTrue(vm.contains("generation != loadGeneration"))
        // Loading is set synchronously before launching.
        assertTrue(
            vm.indexOf("isLoading = true") <
                vm.indexOf("loadJob = viewModelScope.launch")
        )
    }
}
