package com.sukisu.ultra.media

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.media.MediaPlayer
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.sukisu.ultra.data.repository.SettingsRepositoryImpl
import com.sukisu.ultra.ui.UiMode
import com.sukisu.ultra.ui.viewmodel.MainActivityViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Main-process, foreground-only player. All player operations run on the main thread. */
object MusicManager : DefaultLifecycleObserver {
    private var initialized = false
    private var player: MediaPlayer? = null
    private var prepared = false
    private var requested = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var progressJob: Job? = null
    private val playingState = MutableStateFlow(false)
    private val positionState = MutableStateFlow(0)
    private val durationState = MutableStateFlow(0)
    private val errorState = MutableStateFlow(false)
    val isPlaying = playingState.asStateFlow()
    val currentPosition = positionState.asStateFlow()
    val duration = durationState.asStateFlow()
    val hasError = errorState.asStateFlow()

    private val foreground: Boolean
        get() = ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)

    // Music plays in the Material interface only, like the wallpaper: Miuix mode stays plain.
    // Only playback is gated; MusicConfig is never written here, so switching back to Material
    // brings the music back with the saved settings.
    private val settings by lazy { SettingsRepositoryImpl() }
    private var materialUi = true
    private val uiModeListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == null || key == UI_MODE_KEY) syncUiMode()
    }

    fun init(context: Context) {
        if (initialized || Application.getProcessName() != context.packageName) return
        initialized = true
        // Read before the lifecycle observer below can start playback.
        materialUi = isMaterialUi()
        context.applicationContext
            .getSharedPreferences(MainActivityViewModel.SETTINGS_PREFS, Context.MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(uiModeListener)
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    private fun isMaterialUi(): Boolean =
        runCatching { UiMode.fromValue(settings.uiMode) == UiMode.Material }.getOrDefault(true)

    /** The interface mode switches live, without an activity restart. */
    private fun syncUiMode() {
        val material = isMaterialUi()
        if (material == materialUi) return
        materialUi = material
        if (!material) {
            // Paused like a trip to the background: the request and the position are kept.
            suspendPlayback()
        } else if (foreground) {
            onStart(ProcessLifecycleOwner.get())
        }
    }

    fun play() {
        if (!MusicConfig.isMusicEnabled || !materialUi) return
        requested = true
        errorState.value = false
        if (player == null) prepare() else if (prepared && foreground) start()
    }

    private fun prepare() {
        if (!initialized) return
        val file = MusicConfig.getMusicFile(com.sukisu.ultra.ksuApp) ?: return
        val current = MediaPlayer()
        player = current
        runCatching {
            current.setDataSource(file.path)
            current.setVolume(MusicConfig.volume, MusicConfig.volume)
            current.isLooping = MusicConfig.isLoopingEnabled
            current.setOnPreparedListener {
                if (player === it) {
                    prepared = true
                    durationState.value = it.duration
                    if (requested && foreground && materialUi && MusicConfig.isMusicEnabled) start()
                }
            }
            current.setOnCompletionListener {
                if (!it.isLooping) {
                    requested = false
                    playingState.value = false
                    positionState.value = 0
                    progressJob?.cancel()
                }
            }
            current.setOnErrorListener { _, _, _ -> fail(); true }
            current.prepareAsync()
        }.onFailure { fail(it) }
    }

    private fun start() {
        runCatching {
            player?.start()
            playingState.value = true
            progressJob?.cancel()
            progressJob = scope.launch {
                while (isActive) {
                    positionState.value = runCatching { player?.currentPosition ?: 0 }.getOrDefault(0)
                    delay(500)
                }
            }
        }.onFailure { fail(it) }
    }

    fun pause() {
        requested = false
        suspendPlayback()
    }

    private fun suspendPlayback() {
        progressJob?.cancel()
        if (prepared) runCatching { if (player?.isPlaying == true) player?.pause() }
        playingState.value = false
    }

    fun toggle() {
        // Nothing plays in Miuix mode; leave a pending request alone for the switch back.
        if (!materialUi) return
        if (requested) pause() else play()
    }

    fun seekTo(position: Int) {
        if (!prepared) return
        val target = position.coerceIn(0, durationState.value)
        runCatching { player?.seekTo(target); positionState.value = target }
    }

    fun stop() {
        progressJob?.cancel()
        val old = player
        player = null
        prepared = false
        requested = false
        runCatching { old?.release() }
        playingState.value = false
        positionState.value = 0
        durationState.value = 0
    }

    fun updateVolume(volume: Float) { runCatching { player?.setVolume(volume, volume) } }
    fun updateLooping(looping: Boolean) { runCatching { player?.isLooping = looping } }

    fun reload() {
        val wasRequested = requested
        val resume = wasRequested || MusicConfig.isAutoPlayEnabled
        stop()
        if (!MusicConfig.isMusicEnabled || !resume) return
        if (!materialUi) {
            // Keep the request, so the music comes back with the Material interface.
            requested = wasRequested
            return
        }
        if (foreground) play()
    }

    private fun fail(error: Throwable? = null) {
        Log.w("MusicManager", "Unable to play background music", error)
        stop()
        errorState.value = true
    }

    override fun onStart(owner: LifecycleOwner) {
        if (MusicConfig.isMusicEnabled && (requested || MusicConfig.isAutoPlayEnabled)) play()
    }

    override fun onStop(owner: LifecycleOwner) { suspendPlayback() }

    private const val UI_MODE_KEY = "ui_mode"
}
