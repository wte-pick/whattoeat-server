package com.rubp.whattoeat.server.feature.auth.data

import com.rubp.whattoeat.server.core.codec.Base64UrlCodec
import com.rubp.whattoeat.server.testsupport.RedisContainerConfig
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

@Tag("integration")
@SpringJUnitConfig(RedisContainerConfig::class)
class EmailRateLimitRepositoryIntegrationTest @Autowired constructor(
    private val redis: StringRedisTemplate
) {
    private val email = ByteArray(32) { 1 }
    private val otherEmail = ByteArray(32) { 2 }
    private val repository = EmailRateLimitRepository(
        redis,
        cooldown = Duration.ofSeconds(1),
        dailyLimit = 2,
        globalDailyLimit = 3,
        clock = Clock.fixed(Instant.parse("2026-01-01T15:59:00Z"), ZoneId.of("Asia/Shanghai"))
    )

    @Test
    fun tryStartCooldown_shouldBlockOnlySameEmailUntilExpiry() {
        assertTrue(repository.tryStartCooldown(email))
        assertFalse(repository.tryStartCooldown(email))
        assertTrue(repository.tryStartCooldown(otherEmail))

        await().atMost(Duration.ofSeconds(5)).until { repository.tryStartCooldown(email) }
    }

    @Test
    fun tryConsumeDailyLimit_shouldLimitEachEmailUntilLocalMidnight() {
        assertTrue(repository.tryConsumeDailyLimit(email))
        assertTrue(repository.tryConsumeDailyLimit(email))
        assertFalse(repository.tryConsumeDailyLimit(email))
        assertTrue(repository.tryConsumeDailyLimit(otherEmail))

        val key = "auth:email:daily-limit:${Base64UrlCodec.encode(email)}"
        assertTrue(redis.getExpire(key) in 50L..60L)
    }

    @Test
    fun tryConsumeGlobalDailyLimit_shouldEnforceGlobalQuotaUntilLocalMidnight() {
        repeat(3) { assertTrue(repository.tryConsumeGlobalDailyLimit()) }
        assertFalse(repository.tryConsumeGlobalDailyLimit())

        assertTrue(redis.getExpire("auth:email:global-daily-limit") in 50L..60L)
    }
}
