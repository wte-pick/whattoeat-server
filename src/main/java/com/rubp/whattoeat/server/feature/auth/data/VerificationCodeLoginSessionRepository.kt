package com.rubp.whattoeat.server.feature.auth.data

import com.rubp.whattoeat.server.core.codec.Base64UrlCodec
import com.rubp.whattoeat.server.core.data.compareAndDeleteScript
import org.springframework.beans.factory.annotation.Value
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Repository
import java.time.Duration

@Repository
class VerificationCodeLoginSessionRepository(
    private val redis: StringRedisTemplate,
    @param:Value($$"${auth.login.verification-ttl}") private val ttl: Duration
) {
    private val valueOps = redis.opsForValue()

    init {
        require(ttl.isPositive) {
            "AUTH_LOGIN_VERIFICATION_TTL must be > 0"
        }
    }


    fun save(
        emailHmac: ByteArray,
        verificationCodeHmac: ByteArray
    ) {
        valueOps.set(key(emailHmac), value(verificationCodeHmac), ttl)
    }

    fun deleteIfMatches(
        emailHmac: ByteArray,
        verificationCodeHmac: ByteArray
    ): Boolean {
        return redis.execute(
            compareAndDeleteScript,
            listOf(key(emailHmac)),
            value(verificationCodeHmac)
        ) == 1L
    }


    private fun key(emailHmac: ByteArray): String =
        KEY_PREFIX + Base64UrlCodec.encode(emailHmac)

    private fun value(verificationCodeHmac: ByteArray): String =
        Base64UrlCodec.encode(verificationCodeHmac)

    companion object {
        private const val KEY_PREFIX = "auth:login:verification-code:"
    }
}