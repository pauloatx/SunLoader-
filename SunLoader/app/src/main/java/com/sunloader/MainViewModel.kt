package com.sunloader

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sunloader.core.DownloadHub
import com.sunloader.core.NativeBridge
import com.sunloader.core.Phase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class UiState(val url: String = "", val phase: Phase = Phase.Idle) {
    val busy get() = phase is Phase.Working
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val url = MutableStateFlow("")

    val state: StateFlow<UiState> = combine(url, DownloadHub.phase, ::UiState)
        .stateIn(viewModelScope, SharingStarted.Eagerly, UiState())

    fun onUrl(value: String) {
        url.value = value
        DownloadHub.clearResult()
    }

    fun download() {
        val link = url.value.trim()
        if (link.isEmpty() || DownloadHub.busy) return
        DownloadHub.set(Phase.Working(0, 0, ""))
        runCatching { DownloadService.start(getApplication(), link) }
            .onFailure { DownloadHub.set(Phase.Failed("Não foi possível iniciar o download.")) }
    }

    fun cancel() = NativeBridge.cancel()
}
