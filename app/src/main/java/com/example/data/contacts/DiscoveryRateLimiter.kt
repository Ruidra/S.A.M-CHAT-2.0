package com.example.data.contacts

import kotlin.math.ceil

class DiscoveryRateLimiter(
    private val maxRequestsPerWindow: Int = 12,
    private val windowMillis: Long = 60_000L,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private val timestamps = ArrayDeque<Long>()

    @Synchronized
    fun checkAndRecord(): RateLimitDecision {
        val now = clock()
        while (timestamps.isNotEmpty() && now - timestamps.first() >= windowMillis) {
            timestamps.removeFirst()
        }
        if (timestamps.size >= maxRequestsPerWindow) {
            val oldest = timestamps.first()
            val waitMs = (windowMillis - (now - oldest)).coerceAtLeast(1000L)
            val waitSec = ceil(waitMs / 1000.0).toInt()
            return RateLimitDecision.Blocked(waitSeconds = waitSec)
        }
        timestamps.addLast(now)
        return RateLimitDecision.Allowed
    }
}

sealed interface RateLimitDecision {
    data object Allowed : RateLimitDecision
    data class Blocked(val waitSeconds: Int) : RateLimitDecision
}
