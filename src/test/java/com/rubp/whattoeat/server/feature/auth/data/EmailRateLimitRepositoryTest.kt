package com.rubp.whattoeat.server.feature.auth.data

import com.rubp.whattoeat.server.core.codec.Base64UrlCodec
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers
import org.mockito.Mockito.mock
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.data.redis.core.ValueOperations
import org.springframework.data.redis.core.script.DefaultRedisScript
import org.springframework.data.redis.core.script.RedisScript
import java.time.Duration
import java.time.ZoneId

class EmailRateLimitRepositoryTest {
    private val redis = mock(StringRedisTemplate::class.java)
    @Suppress("UNCHECKED_CAST")
    private val valueOps = mock(ValueOperations::class.java) as ValueOperations<String, String>
    private val cooldown = Duration.ofSeconds(60)
    private val dailyLimit = 10
    private val globalDailyLimit = 20
    private val zoneId = ZoneId.of("Asia/Shanghai")
    private val emailHmac = ByteArray(32) { it.toByte() }
    private val dummyScript: RedisScript<Long> = DefaultRedisScript("return 1", Long::class.java)

    private val repository = createRepository()

    @Test
    fun init_shouldRejectNonPositiveSettings() {
        assertThrows(IllegalArgumentException::class.java) { createRepository(cooldown = Duration.ZERO) }
        assertThrows(IllegalArgumentException::class.java) { createRepository(cooldown = Duration.ofSeconds(-1)) }
        assertThrows(IllegalArgumentException::class.java) { createRepository(dailyLimit = 0) }
        assertThrows(IllegalArgumentException::class.java) { createRepository(globalDailyLimit = 0) }
    }

    @Test
    fun tryStartCooldown_shouldUseEncodedKeyAndReturnTrueOnlyWhenCreated() {
        val expectedKey = "auth:email:cooldown:${Base64UrlCodec.encode(emailHmac)}"
        `when`(valueOps.setIfAbsent(expectedKey, "1", cooldown)).thenReturn(true, false, null)

        assertTrue(repository.tryStartCooldown(emailHmac))
        assertFalse(repository.tryStartCooldown(emailHmac))
        assertFalse(repository.tryStartCooldown(emailHmac))
        verify(valueOps, times(3)).setIfAbsent(expectedKey, "1", cooldown)
    }

    @Test
    fun tryConsumeDailyLimit_shouldExecuteScriptWithStringArgs() {
        `when`(
            redis.execute(
                anyValue(dummyScript),
                anyValue(emptyList()),
                anyValue(""),
                anyValue("")
            )
        ).thenReturn(1L, 0L, null)

        assertTrue(repository.tryConsumeDailyLimit(emailHmac))
        assertFalse(repository.tryConsumeDailyLimit(emailHmac))
        assertFalse(repository.tryConsumeDailyLimit(emailHmac))

        @Suppress("UNCHECKED_CAST")
        val keysCaptor = ArgumentCaptor.forClass(List::class.java) as ArgumentCaptor<List<String>>
        val ttlCaptor = ArgumentCaptor.forClass(Any::class.java)
        val limitCaptor = ArgumentCaptor.forClass(Any::class.java)
        verify(redis, times(3)).execute(
            anyValue(dummyScript),
            captureNonNull(keysCaptor, emptyList()),
            captureNonNull(ttlCaptor, ""),
            captureNonNull(limitCaptor, "")
        )

        assertEquals(listOf("auth:email:daily-limit:${Base64UrlCodec.encode(emailHmac)}"), keysCaptor.value)
        assertTrue(ttlCaptor.value is String)
        assertTrue((ttlCaptor.value as String).toLong() >= 1L)
        assertEquals(dailyLimit.toString(), limitCaptor.value)
    }

    @Test
    fun tryConsumeGlobalDailyLimit_shouldExecuteScriptWithGlobalKeyAndStringArgs() {
        `when`(
            redis.execute(
                anyValue(dummyScript),
                anyValue(emptyList()),
                anyValue(""),
                anyValue("")
            )
        ).thenReturn(1L, 0L)

        assertTrue(repository.tryConsumeGlobalDailyLimit())
        assertFalse(repository.tryConsumeGlobalDailyLimit())

        @Suppress("UNCHECKED_CAST")
        val keysCaptor = ArgumentCaptor.forClass(List::class.java) as ArgumentCaptor<List<String>>
        val ttlCaptor = ArgumentCaptor.forClass(Any::class.java)
        val limitCaptor = ArgumentCaptor.forClass(Any::class.java)
        verify(redis, times(2)).execute(
            anyValue(dummyScript),
            captureNonNull(keysCaptor, emptyList()),
            captureNonNull(ttlCaptor, ""),
            captureNonNull(limitCaptor, "")
        )

        assertEquals(listOf("auth:email:global-daily-limit"), keysCaptor.value)
        assertTrue(ttlCaptor.value is String)
        assertTrue((ttlCaptor.value as String).toLong() >= 1L)
        assertEquals(globalDailyLimit.toString(), limitCaptor.value)
    }

    private fun createRepository(
        cooldown: Duration = this.cooldown,
        dailyLimit: Int = this.dailyLimit,
        globalDailyLimit: Int = this.globalDailyLimit
    ): EmailRateLimitRepository {
        `when`(redis.opsForValue()).thenReturn(valueOps)
        return EmailRateLimitRepository(redis, cooldown, dailyLimit, globalDailyLimit, zoneId)
    }

    private fun <T> anyValue(fallback: T): T {
        ArgumentMatchers.any<T>()
        return fallback
    }

    private fun <T> captureNonNull(captor: ArgumentCaptor<T>, fallback: T): T {
        captor.capture()
        return fallback
    }
}
