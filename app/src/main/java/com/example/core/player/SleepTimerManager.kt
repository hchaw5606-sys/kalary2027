package com.example.core.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Lifecycle-aware sleep timer that counts down every second and triggers an expiry callback
 * to stop media playback cleanly.
 */
class SleepTimerManager(private val scope: CoroutineScope) {
    private val _remainingSeconds = MutableStateFlow(0L)
    val remainingSeconds: StateFlow<Long> = _remainingSeconds.asStateFlow()

    private var timerJob: Job? = null
    private var onExpireCallback: (() -> Unit)? = null

    fun setOnExpire(callback: () -> Unit) {
        onExpireCallback = callback
    }

    fun start(minutes: Int) {
        cancel()
        if (minutes <= 0) return
        val totalSeconds = minutes * 60L
        _remainingSeconds.value = totalSeconds
        timerJob = scope.launch {
            var remaining = totalSeconds
            while (remaining > 0L) {
                delay(1000L)
                remaining -= 1L
                _remainingSeconds.value = remaining
            }
            onExpireCallback?.invoke()
        }
    }

    fun cancel() {
        timerJob?.cancel()
        timerJob = null
        _remainingSeconds.value = 0L
    }

    val isActive: Boolean get() = _remainingSeconds.value > 0L
}
