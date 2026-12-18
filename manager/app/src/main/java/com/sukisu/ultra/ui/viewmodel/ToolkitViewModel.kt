package com.sukisu.ultra.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sukisu.ultra.Natives
import com.sukisu.ultra.R
import com.sukisu.ultra.ksuApp
import com.sukisu.ultra.ui.util.ToolkitBenchResult
import com.sukisu.ultra.ui.util.ToolkitHelper
import com.sukisu.ultra.ui.util.ToolkitRootUnavailable
import com.sukisu.ultra.ui.util.ToolkitStatus
import com.sukisu.ultra.ui.util.execKsud
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class ToolkitUiState(
    val status: ToolkitStatus? = null,
    val refreshing: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
)

internal data class ToolkitBenchUiState(
    val stable: Boolean = false,
    val running: Boolean = false,
    val result: ToolkitBenchResult? = null,
    val error: String? = null,
)

internal class ToolkitViewModel : ViewModel() {
    private val state = MutableStateFlow(ToolkitUiState())
    val uiState = state.asStateFlow()
    private val benchState = MutableStateFlow(ToolkitBenchUiState())
    val benchUiState = benchState.asStateFlow()
    private val errors = MutableSharedFlow<String>()
    val mutationErrors = errors.asSharedFlow()

    fun refresh() {
        update()
    }

    fun setFlags(flags: Int) = update { ToolkitHelper.setFlags(flags) }

    fun resetFlags() = update { ToolkitHelper.resetFlags() }

    /** Same call and persistence as the Kernel umount switch in Settings. */
    fun setKernelUmount(enabled: Boolean) = update {
        withContext(Dispatchers.IO) {
            check(Natives.setKernelUmountEnabled(enabled)) { ksuApp.getString(R.string.toolkit_unsupported) }
            execKsud("feature save", true)
            execKsud("feature rebase kernel_umount", true)
        }
    }

    fun setBenchMode(stable: Boolean) {
        benchState.update { if (it.running) it else it.copy(stable = stable) }
    }

    fun runBench() {
        val current = benchState.value
        if (current.running) return
        benchState.value = current.copy(running = true, error = null)
        viewModelScope.launch {
            try {
                val result = ToolkitHelper.bench(current.stable)
                benchState.update { it.copy(running = false, result = result) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                benchState.update { it.copy(running = false, error = message(e)) }
            }
        }
    }

    private fun message(e: Exception): String =
        if (e is ToolkitRootUnavailable) ksuApp.getString(R.string.toolkit_root_unavailable)
        else e.localizedMessage ?: e.toString()

    private fun update(mutation: (suspend () -> Unit)? = null): Boolean {
        val current = state.value
        if (current.busy || current.refreshing) return false
        state.value = current.copy(refreshing = mutation == null, busy = mutation != null, error = null)
        viewModelScope.launch {
            try {
                if (mutation != null) {
                    try {
                        mutation()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: ToolkitRootUnavailable) {
                        throw e
                    } catch (e: Exception) {
                        errors.emit(message(e))
                    }
                }
                state.value = ToolkitUiState(status = ToolkitHelper.status())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val loaded = state.value.status != null
                state.value = if (loaded) {
                    state.value.copy(refreshing = false, busy = false)
                } else {
                    ToolkitUiState(error = message(e))
                }
                if (loaded) errors.emit(message(e))
            }
        }
        return true
    }
}
