package com.madaimmo.backend.security

import java.util.concurrent.ConcurrentHashMap

class RateLimitExceededException(
    message: String,
    val retryAfterSeconds: Long
) : RuntimeException(message)

data class RateLimitPolicy(
    val name: String,
    val maxRequests: Int,
    val windowMillis: Long
)

class SlidingWindowRateLimiter(
    private val timeProvider: () -> Long = System::currentTimeMillis
) {
    private val buckets = ConcurrentHashMap<String, ArrayDeque<Long>>()

    fun checkOrThrow(clientIp: String, policy: RateLimitPolicy) {
        if (policy.maxRequests <= 0 || policy.windowMillis <= 0L) return
        val now = timeProvider()
        val cutoff = now - policy.windowMillis
        val key = "${policy.name}:$clientIp"
        val queue = buckets.computeIfAbsent(key) { ArrayDeque() }

        synchronized(queue) {
            while (queue.isNotEmpty() && queue.first() <= cutoff) {
                queue.removeFirst()
            }
            if (queue.size >= policy.maxRequests) {
                val oldest = queue.first()
                val retryAfterMs = (oldest + policy.windowMillis - now).coerceAtLeast(1000L)
                val retryAfterSec = (retryAfterMs + 999L) / 1000L
                throw RateLimitExceededException(
                    message = "Trop de tentatives effectuées. Veuillez réessayer dans $retryAfterSec secondes.",
                    retryAfterSeconds = retryAfterSec
                )
            }
            queue.addLast(now)
        }
    }

    fun clear() {
        buckets.clear()
    }
}
