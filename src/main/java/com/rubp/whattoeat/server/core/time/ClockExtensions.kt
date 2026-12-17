package com.rubp.whattoeat.server.core.time

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

fun Clock.durationUntilNextDay(): Duration = durationUntilNextDay(instant(), zone)

fun durationUntilNextDay(now: Instant, zoneId: ZoneId): Duration {
    val current = now.atZone(zoneId)
    val startOfTomorrow = current.toLocalDate().plusDays(1).atStartOfDay(zoneId)
    val remaining = Duration.between(current, startOfTomorrow)
    return if (remaining < Duration.ofSeconds(1)) Duration.ofSeconds(1) else remaining
}
