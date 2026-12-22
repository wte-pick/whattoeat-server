package com.rubp.whattoeat.server.feature.rating.data

import com.rubp.whattoeat.server.core.time.durationUntilNextDay
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Repository
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

@Repository
class RatingCooldownRepository(
    private val redis: StringRedisTemplate,
    private val clock: Clock
) {
    private val valueOps = redis.opsForValue()

    fun tryStartCooldown(commenterId: Long, stallId: Long, now: Instant): Boolean {
        val date = now.atZone(clock.zone).toLocalDate()
        val ttl = durationUntilNextDay(now, clock.zone)
        return valueOps.setIfAbsent(key(commenterId, stallId, date), "", ttl) == true
    }

    fun clearCooldown(commenterId: Long, stallId: Long, at: Instant) {
        val date = at.atZone(clock.zone).toLocalDate()
        redis.delete(key(commenterId, stallId, date))
    }

    private fun key(commenterId: Long, stallId: Long, date: LocalDate): String {
        return "$KEY_PREFIX$commenterId:$stallId:$date"
    }

    companion object {
        private const val KEY_PREFIX = "rating:cooldown:"
    }
}
