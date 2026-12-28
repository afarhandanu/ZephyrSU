package com.sukisu.ultra.ui.component

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Keeps a streaming log pinned to the bottom only while the user is at (or
 * near) the bottom. Scrolling up to read stops the follow so new lines no
 * longer yank the view back down; scrolling back to the bottom resumes it.
 * Starts following, so a fresh log (and a finished result the user has not
 * scrolled away from) still lands on the latest line.
 */
@Composable
fun LogAutoScrollEffect(scrollState: ScrollState, logText: String) {
    var following by rememberSaveable { mutableStateOf(true) }
    val nearBottomPx = with(LocalDensity.current) { 64.dp.roundToPx() }

    // Track the follow state from scroll movement itself, not from the
    // distance to the bottom when a new line lands: the line grows maxValue
    // first, which would look like the user had scrolled away. Direction
    // separates the user from our own animate-to-bottom (which also reports
    // as scrolling): the animation only ever moves the value down the log,
    // so only an upward move away from the bottom switches following off,
    // and arriving back near the bottom switches it on again.
    LaunchedEffect(scrollState, nearBottomPx) {
        var previousValue = scrollState.value
        snapshotFlow {
            Triple(scrollState.value, scrollState.maxValue, scrollState.isScrollInProgress)
        }.collect { (value, maxValue, scrolling) ->
            if (scrolling) {
                if (maxValue - value <= nearBottomPx) {
                    following = true
                } else if (value < previousValue) {
                    following = false
                }
            }
            previousValue = value
        }
    }

    LaunchedEffect(logText, following) {
        if (following) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }
}
