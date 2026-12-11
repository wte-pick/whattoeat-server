package com.rubp.whattoeat.server.feature.account.domain

import com.rubp.whattoeat.server.core.crypto.AesGcmCipher
import com.rubp.whattoeat.server.core.crypto.HmacSha256
import org.springframework.beans.factory.annotation.Value
import org.springframework.core.io.Resource
import org.springframework.stereotype.Component
import java.nio.charset.StandardCharsets
import java.util.Locale

@Component
class EmailCrypto(
    @Value($$"${account.email.encryption-key-location}") encryptionKeyLocation: Resource,
    @Value($$"${account.email.hmac-key-location}") hmacKeyLocation: Resource
) {
    private val encryptionCipher: AesGcmCipher = AesGcmCipher.fromBase64Resource(encryptionKeyLocation)
    private val hmacSha256: HmacSha256 = HmacSha256.fromBase64Resource(hmacKeyLocation)


    fun encrypt(email: String): ByteArray {
        return encryptionCipher.encrypt(email.trim().toByteArray(StandardCharsets.UTF_8))
    }

    fun hmac(email: String): ByteArray {
        return hmacSha256.compute(email.trim().lowercase(Locale.ROOT).toByteArray(StandardCharsets.UTF_8))
    }
}
