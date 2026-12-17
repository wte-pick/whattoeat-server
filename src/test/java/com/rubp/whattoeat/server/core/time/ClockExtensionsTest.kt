package com.rubp.whattoeat.server.core.time

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

class ClockExtensionsTest {
    private val shanghaiZone = ZoneId.of("Asia/Shanghai")

    @Test
    fun durationUntilNextDay_shouldReturnRemainingTimeUntilNextLocalMidnight() {
        val now = Instant.parse("2026-01-01T10:00:00Z")
        val clock = Clock.fixed(now, shanghaiZone)

        assertEquals(Duration.ofHours(6), durationUntilNextDay(now, shanghaiZone))
        assertEquals(Duration.ofHours(6), clock.durationUntilNextDay())
    }

    @Test
    fun durationUntilNextDay_shouldClampToAtLeastOneSecondBeforeMidnight() {
        val now = Instant.parse("2026-01-01T15:59:59.500Z")

        assertEquals(Duration.ofSeconds(1), durationUntilNextDay(now, shanghaiZone))
    }

    @Test
    fun durationUntilNextDay_shouldUseTargetZoneDateAcrossUtcDateBoundary() {
        val now = Instant.parse("2026-01-01T16:30:00Z")

        assertEquals(Duration.ofHours(23).plusMinutes(30), durationUntilNextDay(now, shanghaiZone))
    }
}
