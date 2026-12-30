package com.sukisu.ultra.ui.screen.flash

import android.content.Context
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sukisu.ultra.data.repository.ModuleRepositoryImpl
import com.sukisu.ultra.ui.util.ModulePreflash
import com.sukisu.ultra.ui.util.ModulePreflashResult
import com.sukisu.ultra.ui.util.readModuleIdFromZip
import com.sukisu.ultra.ui.util.selectHotInstalledWebUiModuleId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Session state of one flash visit; lives in [FlashViewModel], not in composition. */
data class FlashSessionState(
    val text: String = "",
    val showRebootAction: Boolean = false,
    val flashingStatus: FlashingStatus = FlashingStatus.FLASHING,
    val actionInProgress: Boolean = false,
    val jailbreakWarningPending: Boolean = false,
    val preflashPending: Boolean = false,
    val preflashResults: List<ModulePreflashResult> = emptyList(),
    val isPreflashInspecting: Boolean = false,
    val preflashError: Boolean = false,
    /** Hot-installed module whose WebUI the success action opens, if any. */
    val webUiModuleId: String? = null,
)

/**
 * Owns one flash session so it survives configuration changes.
 *
 * Previously the flash ran in a `LaunchedEffect` keyed only on `enabled`, guarded by
 * `text.isNotEmpty()`: rotating mid-flash cancelled the effect while the saved
 * status stayed FLASHING (stuck until force-stop), and rotating before the first
 * log line re-ran the effect and flashed twice. Here the work runs in
 * [viewModelScope] (the ViewModel is activity-scoped, like ScriptRunViewModel and
 * the kernel-flash state holder), each navigation visit is identified by a
 * saveable token, and a visit starts at most once: rotation re-enters [start]
 * with the same token and is a no-op, while a genuinely new visit resets the
 * session and flashes again. A visit that arrives while another flash is still
 * running (e.g. a second zip shared into the app mid-flash) never starts a
 * concurrent flash; it shows the running session instead.
 *
 * The visit token, started flag, status and log text are mirrored into
 * [SavedStateHandle]: if the process dies mid-flash, the restored session is
 * reported as interrupted/failed instead of silently flashing a second time,
 * and a finished result is still on screen after restoration.
 *
 * The token alone cannot tell a deliberate re-flash from a return to the same
 * screen: it lives in `rememberSaveable`, and a recreation that loses the
 * entry's saveable state (process death or activity recreation while the app
 * sat in recents behind another app) mints a fresh token for the very same
 * visit, which used to look like a new visit and flash again. So the session
 * also records a fingerprint of what it flashed and stays "active" until the
 * screen is deliberately left ([leave], called when the entry leaves the
 * back stack): a start for the same fingerprint while the session is active
 * re-attaches to the running/finished session whatever token it carries,
 * while back-and-re-enter goes through [leave] and flashes normally.
 */
class FlashViewModel(
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val lock = Any()
    private val rawLog = StringBuilder()

    /** Raw stdout+stderr for Save Log; appended under [lock], read via [logSnapshot]. */
    private val logContent = StringBuilder()

    private var sessionVisit: String? = savedStateHandle[KEY_VISIT]
    private val seenVisits = mutableSetOf<String>()
    private var sessionFlashIt: FlashIt? = null
    private var sessionFingerprint: String? = savedStateHandle[KEY_FINGERPRINT]
    private var started: Boolean = savedStateHandle[KEY_STARTED] ?: false
    private var restored: Boolean = sessionVisit != null

    // True from session init until leave(): the user has not deliberately
    // left this flash, so a same-fingerprint start is a return, not a re-flash.
    private var sessionActive: Boolean = restored
    private var interrupted: Boolean = false
    private var appContext: Context? = null
    private var flashJob: Job? = null
    private var preflashJob: Job? = null

    private val _state = MutableStateFlow(restoreState())
    val state: StateFlow<FlashSessionState> = _state.asStateFlow()

    private fun restoreState(): FlashSessionState {
        if (!restored) return FlashSessionState()
        val text: String = savedStateHandle[KEY_TEXT] ?: ""
        val status = (savedStateHandle[KEY_STATUS] as? String)
            ?.let { runCatching { FlashingStatus.valueOf(it) }.getOrNull() }
            ?: FlashingStatus.FLASHING
        rawLog.append(text)
        logContent.append(text)
        if (started && status == FlashingStatus.FLASHING) {
            // The process died while flashing; the outcome is unknown, so do not
            // flash again on restore.
            interrupted = true
            val note = "\nFlash interrupted: the app process ended before flashing finished. " +
                "Please check the result and save the log.\n"
            rawLog.append(note)
            logContent.append(note)
            return FlashSessionState(
                text = replaceUpstreamBanner(rawLog.toString()),
                flashingStatus = FlashingStatus.FAILED,
            )
        }
        return FlashSessionState(
            text = replaceUpstreamBanner(text),
            showRebootAction = savedStateHandle[KEY_SHOW_REBOOT] ?: false,
            flashingStatus = status,
            webUiModuleId = savedStateHandle[KEY_WEBUI_MODULE],
        )
    }

    /**
     * Begins (or re-attaches to) the session for [visit]. Safe to call on every
     * recomposition/rotation: only the first call for a visit has an effect.
     */
    fun start(
        flashIt: FlashIt,
        visit: String,
        needJailbreakWarning: Boolean,
        needModulePreflash: Boolean,
        context: Context,
    ) {
        appContext = context.applicationContext
        val begin: Boolean
        val inspect: Boolean
        synchronized(lock) {
            if (visit in seenVisits) return
            seenVisits += visit
            // FlashIt is a sealed set of data classes/objects, so toString is
            // a stable identity of exactly what would be flashed.
            val fingerprint = flashIt.toString()
            if (interrupted && (sessionFingerprint == null || fingerprint == sessionFingerprint)) {
                // Restored after process death mid-flash: keep showing the
                // interrupted result; a fresh visit (leave and re-enter) flashes.
                interrupted = false
                restored = false
                sessionVisit = visit
                savedStateHandle[KEY_VISIT] = visit
                return
            }
            if (flashJob?.isActive == true) {
                // Another visit's flash is still running; never flash concurrently.
                return
            }
            if (sessionActive && (sessionFingerprint == null || fingerprint == sessionFingerprint) &&
                (started || !restored)
            ) {
                // Return to the same flash (recents, recreation, process-death
                // restore) whose visit token was lost and reminted: keep
                // showing the running/finished session instead of flashing
                // again. A restored session that never got past its gates
                // (started=false) falls through and re-runs its gates, since
                // nothing was flashed yet.
                restored = false
                sessionVisit = visit
                sessionFlashIt = flashIt
                sessionFingerprint = fingerprint
                savedStateHandle[KEY_VISIT] = visit
                savedStateHandle[KEY_FINGERPRINT] = fingerprint
                return
            }
            // New visit, or a restored visit that never got past its gates:
            // (re)initialise the session and its gates.
            restored = false
            interrupted = false
            sessionActive = true
            sessionVisit = visit
            sessionFlashIt = flashIt
            sessionFingerprint = fingerprint
            started = false
            flashJob = null
            preflashJob?.cancel()
            preflashJob = null
            rawLog.setLength(0)
            logContent.setLength(0)
            savedStateHandle[KEY_VISIT] = visit
            savedStateHandle[KEY_FINGERPRINT] = fingerprint
            savedStateHandle[KEY_STARTED] = false
            savedStateHandle[KEY_STATUS] = FlashingStatus.FLASHING.name
            savedStateHandle[KEY_TEXT] = ""
            savedStateHandle[KEY_SHOW_REBOOT] = false
            savedStateHandle.remove<String>(KEY_WEBUI_MODULE)
            _state.value = FlashSessionState(
                jailbreakWarningPending = needJailbreakWarning,
                preflashPending = needModulePreflash,
                isPreflashInspecting = needModulePreflash,
            )
            inspect = needModulePreflash
            begin = !needJailbreakWarning && !needModulePreflash
        }
        if (inspect) inspectPreflash(flashIt, visit, context.applicationContext)
        if (begin) beginFlash()
    }

    fun confirmJailbreakWarning() {
        val begin = synchronized(lock) {
            if (!_state.value.jailbreakWarningPending) return
            _state.update { it.copy(jailbreakWarningPending = false) }
            !_state.value.preflashPending
        }
        if (begin) beginFlash()
    }

    fun confirmPreflash() {
        val begin = synchronized(lock) {
            if (!_state.value.preflashPending) return
            _state.update { it.copy(preflashPending = false) }
            !_state.value.jailbreakWarningPending
        }
        if (begin) beginFlash()
    }

    /** Returns true exactly once, for the reboot double-tap guard. */
    fun tryMarkActionInProgress(): Boolean = synchronized(lock) {
        if (_state.value.actionInProgress) {
            false
        } else {
            _state.update { it.copy(actionInProgress = true) }
            true
        }
    }

    fun logSnapshot(): String = synchronized(lock) { logContent.toString() }

    /**
     * The flash entry deliberately left the back stack (back, swipe-dismiss,
     * replace): the next visit, even for the same zip, is a genuine re-flash.
     * Not called for rotation/recreation or while the entry is merely covered,
     * so returning to the screen keeps showing this session. The mirrored
     * saved state is cleared too, so a process death after leaving cannot
     * resurrect this result over a later deliberate flash of the same zip.
     */
    fun leave() {
        synchronized(lock) {
            if (flashJob?.isActive == true) return
            sessionActive = false
            restored = false
            interrupted = false
            sessionVisit = null
            sessionFlashIt = null
            sessionFingerprint = null
            started = false
            savedStateHandle.remove<String>(KEY_VISIT)
            savedStateHandle.remove<String>(KEY_FINGERPRINT)
            savedStateHandle.remove<Boolean>(KEY_STARTED)
            savedStateHandle.remove<String>(KEY_STATUS)
            savedStateHandle.remove<String>(KEY_TEXT)
            savedStateHandle.remove<Boolean>(KEY_SHOW_REBOOT)
            savedStateHandle.remove<String>(KEY_WEBUI_MODULE)
        }
    }

    private fun inspectPreflash(flashIt: FlashIt, visit: String, context: Context) {
        val modules = flashIt as? FlashIt.FlashModules ?: return
        preflashJob = viewModelScope.launch {
            try {
                val list = withContext(Dispatchers.IO) {
                    modules.uris.map { uri -> ModulePreflash.inspectModuleZip(context, uri) }
                }
                synchronized(lock) {
                    if (sessionVisit != visit) return@synchronized
                    _state.update {
                        if (list.isEmpty()) {
                            it.copy(isPreflashInspecting = false, preflashError = true)
                        } else {
                            it.copy(isPreflashInspecting = false, preflashResults = list)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Log.e(TAG, "Module preflash failed", e)
                synchronized(lock) {
                    if (sessionVisit == visit) {
                        _state.update { it.copy(isPreflashInspecting = false, preflashError = true) }
                    }
                }
            }
        }
    }

    private fun beginFlash() {
        val flashIt: FlashIt
        synchronized(lock) {
            if (started) return
            flashIt = sessionFlashIt ?: return
            started = true
            savedStateHandle[KEY_STARTED] = true
        }
        flashJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                // Capture module ids before installing: a successfully
                // installed ZIP may be auto-deleted, and the WebUI offer
                // below needs to know what was installed.
                val installedModuleIds = if (flashIt is FlashIt.FlashModules) {
                    appContext?.let { context ->
                        flashIt.uris.mapNotNull { readModuleIdFromZip(context, it) }
                    }.orEmpty()
                } else {
                    emptyList()
                }
                // Pre-flash backup snapshot; no-op unless the setting is enabled.
                snapshotBeforeFlash(flashIt, onStdout = ::appendStdout)
                val result = flashIt(flashIt, onStdout = ::appendStdout, onStderr = ::appendStderr)
                // Hot install (success, no reboot needed): offer the last
                // installed module's WebUI instead of only Close, like
                // KernelSU-Next 580930094. Resolved before publishing the
                // success status so the action never flashes Close first.
                val webUiModuleId = if (
                    result.code == 0 && !result.showReboot && installedModuleIds.isNotEmpty()
                ) {
                    ModuleRepositoryImpl().getModules().getOrNull()?.let { modules ->
                        selectHotInstalledWebUiModuleId(installedModuleIds, modules)
                    }
                } else {
                    null
                }
                synchronized(lock) {
                    if (result.code != 0) {
                        appendRawLocked("Error code: ${result.code}.\n ${result.err} Please save and check the log.\n")
                    }
                    if (result.showReboot) {
                        appendRawLocked("\n\n\n")
                        _state.update { it.copy(showRebootAction = true) }
                        savedStateHandle[KEY_SHOW_REBOOT] = true
                    }
                    val status =
                        if (result.code == 0) FlashingStatus.SUCCESS else FlashingStatus.FAILED
                    _state.update { it.copy(flashingStatus = status, webUiModuleId = webUiModuleId) }
                    savedStateHandle[KEY_STATUS] = status.name
                    if (webUiModuleId != null) {
                        savedStateHandle[KEY_WEBUI_MODULE] = webUiModuleId
                    } else {
                        savedStateHandle.remove<String>(KEY_WEBUI_MODULE)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Log.e(TAG, "Flash failed", e)
                synchronized(lock) {
                    appendRawLocked("Error: ${e.message ?: e.toString()}. Please save and check the log.\n")
                    _state.update { it.copy(flashingStatus = FlashingStatus.FAILED) }
                    savedStateHandle[KEY_STATUS] = FlashingStatus.FAILED.name
                }
            }
        }
    }

    private fun appendStdout(line: String) {
        synchronized(lock) {
            logContent.append(line).append("\n")
            val tempText = "$line\n"
            if (tempText.startsWith(CLEAR_SEQUENCE)) {
                rawLog.setLength(0)
                rawLog.append(tempText.substring(CLEAR_SEQUENCE.length))
            } else {
                rawLog.append(tempText)
            }
            publishTextLocked()
        }
    }

    private fun appendStderr(line: String) {
        synchronized(lock) {
            logContent.append(line).append("\n")
        }
    }

    /** Appends already-formatted text to the displayed log; caller holds [lock]. */
    private fun appendRawLocked(text: String) {
        rawLog.append(text)
        publishTextLocked()
    }

    private fun publishTextLocked() {
        val raw = rawLog.toString()
        savedStateHandle[KEY_TEXT] = raw
        _state.update { it.copy(text = replaceUpstreamBanner(raw)) }
    }

    private companion object {
        const val TAG = "FlashViewModel"
        const val CLEAR_SEQUENCE = "\u001B[H\u001B[J"
        const val KEY_VISIT = "flash_visit"
        const val KEY_FINGERPRINT = "flash_fingerprint"
        const val KEY_STARTED = "flash_started"
        const val KEY_STATUS = "flash_status"
        const val KEY_TEXT = "flash_text"
        const val KEY_SHOW_REBOOT = "flash_show_reboot"
        const val KEY_WEBUI_MODULE = "flash_webui_module"
    }
}
