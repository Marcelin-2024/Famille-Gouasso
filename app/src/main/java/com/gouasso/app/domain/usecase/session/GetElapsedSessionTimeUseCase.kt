package com.gouasso.app.domain.usecase.session

import javax.inject.Inject

class GetElapsedSessionTimeUseCase @Inject constructor() {

    operator fun invoke(
        startedAtEpochMs: Long,
        currentTimeEpochMs: Long = System.currentTimeMillis()
    ): Long {
        if (startedAtEpochMs <= 0L) return 0L
        return (currentTimeEpochMs - startedAtEpochMs).coerceAtLeast(0L)
    }

    fun formatElapsed(elapsedMillis: Long): String {
        val totalSeconds = (elapsedMillis / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format("%02d:%02d:%02d", hours, minutes, seconds)
    }
}
