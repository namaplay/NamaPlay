package com.namaplay.app.ui.home

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.namaplay.app.data.model.HomeSlide
import com.namaplay.app.data.repository.HomeBannerRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch

class HomeBannerViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = HomeBannerRepository(application)

    var slides by mutableStateOf<List<HomeSlide>>(emptyList())
        private set
    var isLoading by mutableStateOf(true)
        private set
    var hasError by mutableStateOf(false)
        private set

    private var loadJob: Job? = null

    init { load() }

    fun load() {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            val self = currentCoroutineContext()[Job]
            isLoading = true
            hasError = false
            try {
                val result = repository.latest()
                if (loadJob === self) slides = result
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Round 65, item 2: a failed refresh keeps the
                // slides already showing; error only with none.
                if (loadJob === self) hasError = slides.isEmpty()
            } finally {
                if (loadJob === self) isLoading = false
            }
        }
    }
}
