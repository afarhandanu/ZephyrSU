package com.sukisu.ultra.ui.kernelFlash

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.sukisu.ultra.ui.kernelFlash.state.FlashState

/**
 * Process-death guard for the AnyKernel3 kernel flash.
 *
 * The live session sits in the process-lifetime [KernelFlashStateHolder], so
 * returning from recents in the same process re-attaches to it and
 * `tryStartFlashing` refuses a second run. But if the process dies while the
 * app is in the background, the back stack restores straight onto the kernel
 * flash screen with an empty holder, and a fresh state would flash the
 * kernel again. This ViewModel mirrors the session's identity, status and
 * log into [SavedStateHandle] (like FlashViewModel does for module flash):
 * a restored screen for the same zip/slot/KPM choice shows the finished
 * result, or an interrupted failure if the process died mid-flash, instead
 * of flashing again. Deliberately leaving the screen clears the mirror, so
 * back-and-re-enter with the same zip flashes normally.
 */
class KernelFlashViewModel(
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    /** Restored result for [fingerprint], or null if this flash never started. */
    fun restoredState(fingerprint: String): FlashState? {
        if (savedStateHandle.get<String>(KEY_FINGERPRINT) != fingerprint) return null
        val status = savedStateHandle.get<String>(KEY_STATUS) ?: return null
        val logText: String = savedStateHandle[KEY_LOGS] ?: ""
        val logs = if (logText.isEmpty()) emptyList() else logText.split("\n")
        return when (status) {
            STATUS_COMPLETED -> FlashState(isCompleted = true, progress = 1f, logs = logs)
            STATUS_ERROR -> FlashState(
                logs = logs,
                // Never empty: an empty error reads as "not started" to
                // tryStartFlashing and would flash again.
                error = savedStateHandle.get<String>(KEY_ERROR)?.takeIf { it.isNotEmpty() }
                    ?: "Flash failed. Please save and check the log.",
            )

            else -> FlashState(
                logs = logs,
                error = "Flash interrupted: the app process ended before flashing " +
                    "finished. Please check the result and save the log.",
            )
        }
    }

    fun markStarted(fingerprint: String) {
        savedStateHandle[KEY_FINGERPRINT] = fingerprint
        savedStateHandle[KEY_STATUS] = STATUS_STARTED
        savedStateHandle[KEY_LOGS] = ""
        savedStateHandle[KEY_ERROR] = ""
    }

    /** Mirrors the live session; only for the flash that [markStarted] claimed. */
    fun persist(fingerprint: String, state: FlashState) {
        if (savedStateHandle.get<String>(KEY_FINGERPRINT) != fingerprint) return
        if (!state.isFlashing && !state.isCompleted && state.error.isEmpty()) return
        savedStateHandle[KEY_LOGS] = state.logs.joinToString("\n")
        savedStateHandle[KEY_ERROR] = state.error
        savedStateHandle[KEY_STATUS] = when {
            state.isCompleted -> STATUS_COMPLETED
            state.error.isNotEmpty() -> STATUS_ERROR
            else -> STATUS_STARTED
        }
    }

    /** The screen was deliberately left; the next visit flashes normally. */
    fun leave() {
        savedStateHandle.remove<String>(KEY_FINGERPRINT)
        savedStateHandle.remove<String>(KEY_STATUS)
        savedStateHandle.remove<String>(KEY_LOGS)
        savedStateHandle.remove<String>(KEY_ERROR)
    }

    private companion object {
        const val KEY_FINGERPRINT = "kernel_flash_fingerprint"
        const val KEY_STATUS = "kernel_flash_status"
        const val KEY_LOGS = "kernel_flash_logs"
        const val KEY_ERROR = "kernel_flash_error"
        const val STATUS_STARTED = "started"
        const val STATUS_COMPLETED = "completed"
        const val STATUS_ERROR = "error"
    }
}
