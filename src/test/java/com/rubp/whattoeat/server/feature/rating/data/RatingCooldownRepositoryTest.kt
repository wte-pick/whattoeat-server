package com.rubp.whattoeat.server.feature.rating.data

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.data.redis.core.ValueOperations
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

class RatingCooldownRepositoryTest {
    private val redis = mock(StringRedisTemplate::class.java)
    @Suppress("UNCHECKED_CAST")
    private val valueOps = mock(ValueOperations::class.java) as ValueOperations<String, String>
    private val now = Instant.parse("2026-01-01T16:30:00Z")
    private val clock = Clock.fixed(now, ZoneId.of("Asia/Shanghai"))
    private val repository = run {
        `when`(redis.opsForValue()).thenReturn(valueOps)
        RatingCooldownRepository(redis, clock)
    }

    @Test
    fun tryStartCooldown_shouldUseLocalDateKeyAndRemainingDayTtl() {
        val expectedKey = "rating:cooldown:10:20:2026-01-02"
        val expectedTtl = Duration.ofHours(23).plusMinutes(30)
        `when`(valueOps.setIfAbsent(expectedKey, "", expectedTtl)).thenReturn(true, false, null)

        assertTrue(repository.tryStartCooldown(10L, 20L, now))
        assertFalse(repository.tryStartCooldown(10L, 20L, now))
        assertFalse(repository.tryStartCooldown(10L, 20L, now))
        verify(valueOps, times(3)).setIfAbsent(expectedKey, "", expectedTtl)
    }

    @Test
    fun clearCooldown_shouldDeleteLocalDateKey() {
        repository.clearCooldown(10L, 20L, now)

        verify(redis).delete("rating:cooldown:10:20:2026-01-02")
    }
}
