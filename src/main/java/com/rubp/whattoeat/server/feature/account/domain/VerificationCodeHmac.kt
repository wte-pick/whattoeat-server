package com.rubp.whattoeat.server.feature.account.domain

import com.rubp.whattoeat.server.core.codec.Base64UrlCodec
import com.rubp.whattoeat.server.core.crypto.HmacSha256
import org.springframework.beans.factory.annotation.Value
import org.springframework.core.io.Resource
import org.springframework.stereotype.Component
import java.nio.charset.StandardCharsets

@Component
class VerificationCodeHmac(
    @Value($$"${account.email.hmac-key-location}") hmacKeyLocation: Resource
) {
    private val hmacSha256: HmacSha256 = HmacSha256.fromBase64Resource(hmacKeyLocation)

    fun compute(sessionCode: ByteArray, verificationCode: String): ByteArray {
        return hmacSha256.compute(format(sessionCode, verificationCode))
    }

    fun verify(sessionCode: ByteArray, verificationCode: String, expected: ByteArray): Boolean {
        return hmacSha256.verify(format(sessionCode, verificationCode), expected)
    }

    private fun format(sessionCode: ByteArray, verificationCode: String): ByteArray {
        return "verification-code:${Base64UrlCodec.encode(sessionCode)}:$verificationCode"
            .toByteArray(StandardCharsets.UTF_8)
    }
}
