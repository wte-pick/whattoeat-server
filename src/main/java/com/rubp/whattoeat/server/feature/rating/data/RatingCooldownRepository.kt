package com.rubp.whattoeat.server.feature.rating.data

import org.springframework.beans.factory.annotation.Value
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.data.redis.core.types.Expiration
import org.springframework.stereotype.Repository
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

@Repository
class RatingCooldownRepository(
    private val redis: StringRedisTemplate,
    @Value($$"${app.time-zone}") timeZone: String
) {
    private val zoneId = ZoneId.of(timeZone)
    private val valueOps = redis.opsForValue()

    fun tryStartCooldown(commenterId: Long, stallId: Long, now: Instant): Boolean {
        val date = now.atZone(zoneId).toLocalDate()
        val nextDayStart = date.plusDays(1).atStartOfDay(zoneId).toInstant()
        val expiration = Expiration.unixTimestamp(nextDayStart.epochSecond, TimeUnit.SECONDS)
        return valueOps.setIfAbsent(key(commenterId, stallId, date), "", expiration) == true
    }

    fun clearCooldown(commenterId: Long, stallId: Long, at: Instant) {
        val date = at.atZone(zoneId).toLocalDate()
        redis.delete(key(commenterId, stallId, date))
    }

    private fun key(commenterId: Long, stallId: Long, date: LocalDate): String {
        return "$KEY_PREFIX$commenterId:$stallId:$date"
    }

    companion object {
        private const val KEY_PREFIX = "rating:cooldown:"
    }
}
