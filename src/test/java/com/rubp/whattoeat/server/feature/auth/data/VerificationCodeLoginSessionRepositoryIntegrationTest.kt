package com.rubp.whattoeat.server.feature.auth.data

import com.rubp.whattoeat.server.core.codec.Base64UrlCodec
import com.rubp.whattoeat.server.testsupport.RedisContainerConfig
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig
import java.time.Duration
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@Tag("integration")
@SpringJUnitConfig(RedisContainerConfig::class)
class VerificationCodeLoginSessionRepositoryIntegrationTest @Autowired constructor(
    private val redis: StringRedisTemplate
) {
    private val repository = VerificationCodeLoginSessionRepository(redis, Duration.ofMinutes(5))
    private val code = ByteArray(32) { 1 }

    @Test
    fun deleteIfMatches_shouldOnlyConsumeLatestCodeForMatchingEmail() {
        val email = ByteArray(32) { 2 }
        val otherEmail = ByteArray(32) { 3 }
        val newCode = ByteArray(32) { 4 }
        repository.save(email, code)
        repository.save(otherEmail, code)
        repository.save(email, newCode)

        assertFalse(repository.deleteIfMatches(email, code))
        assertTrue(repository.deleteIfMatches(email, newCode))
        assertFalse(repository.deleteIfMatches(email, newCode))
        assertTrue(repository.deleteIfMatches(otherEmail, code))
    }

    @Test
    fun deleteIfMatches_shouldSucceedOnlyOnceForConcurrentRequests() {
        val email = ByteArray(32) { 5 }
        repository.save(email, code)

        val requests = 8
        val barrier = CyclicBarrier(requests)
        Executors.newVirtualThreadPerTaskExecutor().use { executor ->
            val results = List(requests) {
                executor.submit<Boolean> {
                    barrier.await(5, TimeUnit.SECONDS)
                    repository.deleteIfMatches(email, code)
                }
            }
            assertEquals(1, results.count { it.get(5, TimeUnit.SECONDS) })
        }
    }

    @Test
    fun save_shouldExpireCodeAfterTtl() {
        val email = ByteArray(32) { 6 }
        val key = "auth:login:verification-code:${Base64UrlCodec.encode(email)}"
        val shortLived = VerificationCodeLoginSessionRepository(redis, Duration.ofSeconds(1))
        shortLived.save(email, code)

        assertTrue(redis.hasKey(key))
        await().atMost(Duration.ofSeconds(5)).until { !redis.hasKey(key) }
        assertFalse(shortLived.deleteIfMatches(email, code))
    }
}
