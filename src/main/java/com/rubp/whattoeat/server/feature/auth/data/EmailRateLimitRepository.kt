package com.rubp.whattoeat.server.feature.auth.data

import com.rubp.whattoeat.server.core.codec.Base64UrlCodec
import org.springframework.beans.factory.annotation.Value
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.data.redis.core.script.DefaultRedisScript
import org.springframework.stereotype.Repository
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime

@Repository
class EmailRateLimitRepository(
    private val redis: StringRedisTemplate,
    @param:Value($$"${auth.email.cooldown}") private val cooldown: Duration,
    @Value($$"${auth.email.daily-limit}") dailyLimit: Int,
    @Value($$"${auth.email.global-daily-limit}") globalDailyLimit: Int,
    @param:Value($$"${app.time-zone}") private val zoneId: ZoneId
) {
    private val valueOps = redis.opsForValue()
    private val dailyLimit = dailyLimit.toString()
    private val globalDailyLimit = globalDailyLimit.toString()

    init {
        require(cooldown.isPositive) {
            "AUTH_EMAIL_COOLDOWN must be > 0"
        }
        require(dailyLimit > 0) {
            "AUTH_EMAIL_DAILY_LIMIT must be > 0"
        }
        require(globalDailyLimit > 0) {
            "AUTH_EMAIL_GLOBAL_DAILY_LIMIT must be > 0"
        }
    }

    fun tryStartCooldown(emailHmac: ByteArray): Boolean =
        valueOps.setIfAbsent(cooldownKey(emailHmac), "1", cooldown) == true

    fun tryConsumeDailyLimit(emailHmac: ByteArray): Boolean =
        redis.execute(
            script,
            listOf(dailyLimitKey(emailHmac)),
            secondsUntilNextDay().toString(),
            dailyLimit
        ) == 1L

    fun tryConsumeGlobalDailyLimit(): Boolean =
        redis.execute(
            script,
            listOf(globalDailyLimitKey()),
            secondsUntilNextDay().toString(),
            globalDailyLimit
        ) == 1L

    private fun cooldownKey(emailHmac: ByteArray): String =
        COOLDOWN_KEY_PREFIX + Base64UrlCodec.encode(emailHmac)

    private fun dailyLimitKey(emailHmac: ByteArray): String =
        DAILY_LIMIT_KEY_PREFIX + Base64UrlCodec.encode(emailHmac)

    private fun globalDailyLimitKey(): String =
        GLOBAL_DAILY_LIMIT_KEY

    private fun secondsUntilNextDay(): Long {
        val now = ZonedDateTime.now(zoneId)
        val startOfTomorrow = now.toLocalDate().plusDays(1).atStartOfDay(zoneId)
        return Duration.between(now, startOfTomorrow).seconds.coerceAtLeast(1L)
    }

    companion object {
        private const val COOLDOWN_KEY_PREFIX = "auth:email:cooldown:"
        private const val DAILY_LIMIT_KEY_PREFIX = "auth:email:daily-limit:"
        private const val GLOBAL_DAILY_LIMIT_KEY = "auth:email:global-daily-limit"

        private val script = DefaultRedisScript("""
            local count = redis.call('INCR', KEYS[1])
            local ttl = tonumber(ARGV[1])
            local limit = tonumber(ARGV[2])
            
            if count == 1 then
                redis.call('EXPIRE', KEYS[1], ttl)
            end
            
            return count <= limit and 1 or 0
        """.trimIndent(),
            Long::class.java
        )
    }
}