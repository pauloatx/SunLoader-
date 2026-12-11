package com.sunloader.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

sealed interface Phase {
    data object Idle : Phase
    data class Working(val done: Int, val total: Int, val name: String) : Phase
    data class Done(val where: String) : Phase
    data class Failed(val message: String) : Phase
}

/** Estado único do download, compartilhado entre o serviço (escreve) e a UI (lê). */
object DownloadHub {
    private val _phase = MutableStateFlow<Phase>(Phase.Idle)
    val phase: StateFlow<Phase> = _phase

    val busy get() = _phase.value is Phase.Working
    fun set(p: Phase) { _phase.value = p }
    fun clearResult() { if (!busy) _phase.value = Phase.Idle }
}
