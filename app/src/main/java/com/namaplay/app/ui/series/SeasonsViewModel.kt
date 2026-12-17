package com.namaplay.app.ui.series

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.namaplay.app.R
import com.namaplay.app.data.model.Season
import com.namaplay.app.data.model.EpisodeQualityLinks
import com.namaplay.app.data.repository.EpisodeLinkGroups
import com.namaplay.app.data.repository.SeasonsRepository
import com.namaplay.app.utils.LanguageUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SeasonsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SeasonsRepository(application)
    
    var seasons by mutableStateOf<List<Season>>(emptyList())
        private set
    
    var isLoading by mutableStateOf(false)
        private set
    
    var errorMessage by mutableStateOf<String?>(null)
        private set

    // Distinguishes a successfully fetched (possibly empty) response from initial state/error.
    var loadedSeriesId by mutableStateOf<Int?>(null)
        private set
    
    fun episodeLinksByQuality(season: Season): List<EpisodeQualityLinks> =
        EpisodeLinkGroups.forSeason(season)

    private var loadJob: Job? = null
    private var requestId = 0L

    fun loadSeasons(seriesId: Int, description: String? = null) {
        // A slower earlier request must not overwrite a newer series:
        // cancel it and ignore any result that is not the latest.
        loadJob?.cancel()
        val id = ++requestId
        // Round 65, item 2: reloading the same series keeps its
        // seasons visible (and on failure); only a different
        // series resets, so its predecessor's seasons never show.
        if (loadedSeriesId != seriesId) {
            loadedSeriesId = null
            seasons = emptyList()
        }
        loadJob = viewModelScope.launch {
            try {
                isLoading = true
                errorMessage = null

                val result = repository.getSeasons(seriesId, description)
                if (id != requestId) return@launch
                seasons = result
                loadedSeriesId = seriesId
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                if (id == requestId) {
                    errorMessage = LanguageUtils.getLocalizedString(
                        getApplication(), R.string.error_check_connection
                    )
                }
            } finally {
                // Only the current job may clear the spinner; a stale
                // job finishing late must not hide a newer load.
                if (id == requestId && currentCoroutineContext().isActive) {
                    isLoading = false
                }
            }
        }
    }
}