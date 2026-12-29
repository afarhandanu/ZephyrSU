package com.sukisu.ultra.data.modulebanner

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.sukisu.ultra.ksuApp

/** Edge the banner gradient fade lands on; the opposite edge stays transparent. */
enum class BannerGradientDirection { BOTTOM, TOP, LEFT, RIGHT }

/**
 * Named banner gradient looks. Applying one writes direction/start/end/midpoint;
 * any manual tweak afterwards moves the selection to [CUSTOM].
 */
enum class BannerGradientPreset { FINA, SOFT, STRONG, LEFT_FADE, NONE, CUSTOM }

/**
 * Shared Compose state keeps settings and cards on the same banner configuration.
 *
 * Ported from FinaSU (Milestone 3.5); package adapted to ZephyrSU. No behaviour change.
 */
object ModuleBannerConfig {
    private const val PREFS_NAME = "module_banner"
    private const val KEY_ENABLED = "banner_enabled"
    private const val KEY_FOLK_ENABLED = "folk_banner_enabled"
    private const val KEY_CUSTOM_OPACITY_ENABLED = "banner_custom_opacity_enabled"
    private const val KEY_CUSTOM_OPACITY = "banner_custom_opacity"
    private const val KEY_API_MODE_ENABLED = "banner_api_mode_enabled"
    private const val KEY_API_SOURCE = "banner_api_source"
    private const val KEY_LEGACY_API_SOURCE = "folk_banner_api_source"
    private const val KEY_GRADIENT_ENABLED = "banner_gradient_enabled"
    private const val KEY_GRADIENT_PRESET = "banner_gradient_preset"
    private const val KEY_GRADIENT_DIRECTION = "banner_gradient_direction"
    private const val KEY_GRADIENT_START_ALPHA = "banner_gradient_start_alpha"
    private const val KEY_GRADIENT_END_ALPHA = "banner_gradient_end_alpha"
    private const val KEY_GRADIENT_MIDPOINT = "banner_gradient_midpoint"

    private val prefs get() = ksuApp.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Master switch for every module banner source. */
    var enabled by mutableStateOf(true)
        private set

    /** Gates all banner sources while retaining their nested settings. */
    var folkEnabled by mutableStateOf(true)
        private set

    var customOpacityEnabled by mutableStateOf(true)
        private set

    var customOpacity by mutableFloatStateOf(1f)
        private set

    var apiModeEnabled by mutableStateOf(false)
        private set

    var apiSource by mutableStateOf("")
        private set

    /** Scrim gradient over the banner image; defaults match FinaSU's bottom fade. */
    var gradientEnabled by mutableStateOf(true)
        private set

    var gradientPreset by mutableStateOf(BannerGradientPreset.FINA)
        private set

    var gradientDirection by mutableStateOf(BannerGradientDirection.BOTTOM)
        private set

    /** Scrim alpha at the edge opposite [gradientDirection] (the transparent side by default). */
    var gradientStartAlpha by mutableFloatStateOf(0f)
        private set

    /**
     * Scrim alpha at the [gradientDirection] edge without wallpaper. Over wallpaper both
     * alphas scale by 0.5/0.8, so the Fina default (0.8) lands at FinaSU's 0.5 there.
     */
    var gradientEndAlpha by mutableFloatStateOf(0.8f)
        private set

    /** Position (0..1) where the fade reaches halfway between start and end alpha. */
    var gradientMidpoint by mutableFloatStateOf(0.5f)
        private set

    /** Bumped to force banner consumers to re-read (cache cleared, image edited). */
    var reloadKey by mutableIntStateOf(0)
        private set

    val effectiveApiSource: String get() = apiSource.trim()

    val policy: BannerPolicy
        get() = BannerPolicy(enabled, folkEnabled, apiModeEnabled, effectiveApiSource)

    private var loaded = false

    fun loadOnce() {
        if (loaded) return
        load()
        loaded = true
    }

    fun load() {
        val p = prefs
        enabled = p.getBoolean(KEY_ENABLED, true)
        folkEnabled = p.getBoolean(KEY_FOLK_ENABLED, true)
        customOpacityEnabled = p.getBoolean(KEY_CUSTOM_OPACITY_ENABLED, true)
        customOpacity = p.getFloat(KEY_CUSTOM_OPACITY, 1f)
        apiModeEnabled = p.getBoolean(KEY_API_MODE_ENABLED, false)
        apiSource = p.getString(KEY_API_SOURCE, null)
            ?: p.getString(KEY_LEGACY_API_SOURCE, "").orEmpty()
        gradientEnabled = p.getBoolean(KEY_GRADIENT_ENABLED, true)
        gradientPreset = runCatching {
            BannerGradientPreset.valueOf(p.getString(KEY_GRADIENT_PRESET, null).orEmpty())
        }.getOrDefault(BannerGradientPreset.FINA)
        gradientDirection = runCatching {
            BannerGradientDirection.valueOf(p.getString(KEY_GRADIENT_DIRECTION, null).orEmpty())
        }.getOrDefault(BannerGradientDirection.BOTTOM)
        gradientStartAlpha = p.getFloat(KEY_GRADIENT_START_ALPHA, 0f).coerceIn(0f, 1f)
        gradientEndAlpha = p.getFloat(KEY_GRADIENT_END_ALPHA, 0.8f).coerceIn(0f, 1f)
        gradientMidpoint = p.getFloat(KEY_GRADIENT_MIDPOINT, 0.5f).coerceIn(0.05f, 0.95f)
    }

    // Waiting for disk prevents a completed edit from reverting after abrupt process death.
    private fun save(durable: Boolean = false) = prefs.edit(commit = durable) {
        putBoolean(KEY_ENABLED, enabled)
        putBoolean(KEY_FOLK_ENABLED, folkEnabled)
        putBoolean(KEY_CUSTOM_OPACITY_ENABLED, customOpacityEnabled)
        putFloat(KEY_CUSTOM_OPACITY, customOpacity)
        putBoolean(KEY_API_MODE_ENABLED, apiModeEnabled)
        putString(KEY_API_SOURCE, apiSource)
        putBoolean(KEY_GRADIENT_ENABLED, gradientEnabled)
        putString(KEY_GRADIENT_PRESET, gradientPreset.name)
        putString(KEY_GRADIENT_DIRECTION, gradientDirection.name)
        putFloat(KEY_GRADIENT_START_ALPHA, gradientStartAlpha)
        putFloat(KEY_GRADIENT_END_ALPHA, gradientEndAlpha)
        putFloat(KEY_GRADIENT_MIDPOINT, gradientMidpoint)
    }

    fun updateEnabled(value: Boolean) {
        enabled = value
        save(durable = true)
    }

    fun updateFolkEnabled(value: Boolean) {
        folkEnabled = value
        save(durable = true)
    }

    fun updateCustomOpacityEnabled(value: Boolean) {
        customOpacityEnabled = value
        save(durable = true)
    }

    /** Live edit while a slider gesture is in flight; cards repaint, prefs are untouched. */
    fun editCustomOpacity(value: Float) {
        customOpacity = value.coerceIn(0f, 1f)
    }

    // Debounce and disposal also flush edits when scrolling cancels the slider's finish callback.
    fun persist() {
        save(durable = true)
    }

    fun updateApiModeEnabled(value: Boolean) {
        apiModeEnabled = value
        save(durable = true)
    }

    fun updateApiSource(value: String) {
        apiSource = value
        save(durable = true)
    }

    fun requestReload() {
        reloadKey++
    }

    /** Applies a named look; [BannerGradientPreset.CUSTOM] only relabels, values stay. */
    fun applyGradientPreset(preset: BannerGradientPreset) {
        gradientPreset = preset
        when (preset) {
            BannerGradientPreset.FINA -> setGradient(true, BannerGradientDirection.BOTTOM, 0f, 0.8f, 0.5f)
            BannerGradientPreset.SOFT -> setGradient(true, BannerGradientDirection.BOTTOM, 0f, 0.45f, 0.5f)
            BannerGradientPreset.STRONG -> setGradient(true, BannerGradientDirection.BOTTOM, 0.1f, 1f, 0.5f)
            BannerGradientPreset.LEFT_FADE -> setGradient(true, BannerGradientDirection.LEFT, 0.15f, 0.85f, 0.5f)
            BannerGradientPreset.NONE -> gradientEnabled = false
            BannerGradientPreset.CUSTOM -> Unit
        }
        save(durable = true)
    }

    private fun setGradient(
        enabled: Boolean,
        direction: BannerGradientDirection,
        startAlpha: Float,
        endAlpha: Float,
        midpoint: Float,
    ) {
        gradientEnabled = enabled
        gradientDirection = direction
        gradientStartAlpha = startAlpha
        gradientEndAlpha = endAlpha
        gradientMidpoint = midpoint
    }

    // Manual gradient edits move the preset selection to Custom.
    fun updateGradientEnabled(value: Boolean) {
        gradientEnabled = value
        gradientPreset = BannerGradientPreset.CUSTOM
        save(durable = true)
    }

    fun updateGradientDirection(value: BannerGradientDirection) {
        gradientDirection = value
        gradientPreset = BannerGradientPreset.CUSTOM
        save(durable = true)
    }

    /** Live slider edits; cards repaint, prefs flush via [persist] on release. */
    fun editGradientStartAlpha(value: Float) {
        gradientStartAlpha = value.coerceIn(0f, 1f)
        gradientPreset = BannerGradientPreset.CUSTOM
    }

    fun editGradientEndAlpha(value: Float) {
        gradientEndAlpha = value.coerceIn(0f, 1f)
        gradientPreset = BannerGradientPreset.CUSTOM
    }

    fun editGradientMidpoint(value: Float) {
        gradientMidpoint = value.coerceIn(0.05f, 0.95f)
        gradientPreset = BannerGradientPreset.CUSTOM
    }
}
