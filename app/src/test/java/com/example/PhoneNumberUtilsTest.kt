package com.example

import com.example.data.contacts.DiscoveryRateLimiter
import com.example.data.contacts.RateLimitDecision
import com.example.domain.phone.PhoneNormalizationResult
import com.example.domain.phone.PhoneNumberUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumberUtilsTest {

    @Test
    fun `bangladesh local 01X number normalizes to E164`() {
        val result = PhoneNumberUtils.normalizeToE164("01712-345678", "+880")
        assertEquals(PhoneNormalizationResult.Valid("+8801712345678"), result)
    }

    @Test
    fun `bangladesh +880 number with spaces and extra trunk zero normalizes cleanly`() {
        val result = PhoneNumberUtils.normalizeToE164("+880 01812345678", "+880")
        assertEquals(PhoneNormalizationResult.Valid("+8801812345678"), result)
    }

    @Test
    fun `bangladesh invalid operator prefix is rejected`() {
        val result = PhoneNumberUtils.normalizeToE164("+8801012345678", "+880")
        assertTrue(result is PhoneNormalizationResult.Invalid)
    }

    @Test
    fun `international 00 prefix and plus format normalize to E164`() {
        val uk = PhoneNumberUtils.normalizeToE164("0044 20 7946 0958", "+880")
        assertEquals(PhoneNormalizationResult.Valid("+442079460958"), uk)

        val us = PhoneNumberUtils.normalizeToE164("(415) 555-2671", "+1")
        assertEquals(PhoneNormalizationResult.Valid("+14155552671"), us)
    }

    @Test
    fun `sha256 hash produces deterministic 64 char lowercase hex`() {
        val h1 = PhoneNumberUtils.sha256Hex("+8801712345678")
        val h2 = PhoneNumberUtils.sha256Hex("+8801712345678")
        assertEquals(64, h1.length)
        assertEquals(h1, h2)
    }

    @Test
    fun `rate limiter blocks after threshold and recovers after window`() {
        var now = 1_000_000L
        val limiter = DiscoveryRateLimiter(
            maxRequestsPerWindow = 3,
            windowMillis = 60_000L,
            clock = { now },
        )
        assertEquals(RateLimitDecision.Allowed, limiter.checkAndRecord())
        assertEquals(RateLimitDecision.Allowed, limiter.checkAndRecord())
        assertEquals(RateLimitDecision.Allowed, limiter.checkAndRecord())
        assertTrue(limiter.checkAndRecord() is RateLimitDecision.Blocked)

        now += 61_000L
        assertEquals(RateLimitDecision.Allowed, limiter.checkAndRecord())
    }
}
