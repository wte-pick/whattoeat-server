package com.rubp.whattoeat.server.feature.auth.domain

import com.rubp.whattoeat.server.core.codec.Base64UrlCodec
import com.rubp.whattoeat.server.core.crypto.HmacSha256
import org.springframework.beans.factory.annotation.Value
import org.springframework.core.io.Resource
import org.springframework.stereotype.Component

@Component
class VerificationCodeHmac(
    @Value($$"${account.email.hmac-key-location}") hmacKeyLocation: Resource
) {
    private val hmacSha256: HmacSha256 = HmacSha256.fromBase64Resource(hmacKeyLocation)

    fun computeForRegistration(sessionCode: ByteArray, verificationCode: String): ByteArray {
        return hmacSha256.compute(format(REGISTER_PREFIX, sessionCode, verificationCode))
    }

    fun verifyForRegistration(sessionCode: ByteArray, verificationCode: String, expected: ByteArray): Boolean {
        return hmacSha256.verify(format(REGISTER_PREFIX, sessionCode, verificationCode), expected)
    }

    fun computeForLogin(emailHmac: ByteArray, verificationCode: String): ByteArray {
        return hmacSha256.compute(format(LOGIN_PREFIX, emailHmac, verificationCode))
    }

    private fun format(prefix: String, context: ByteArray, verificationCode: String): ByteArray {
        return "$prefix:${Base64UrlCodec.encode(context)}:$verificationCode"
            .toByteArray()
    }

    companion object {
        private const val REGISTER_PREFIX = "auth:register:verification-code"
        private const val LOGIN_PREFIX = "auth:login:verification-code"
    }
}
