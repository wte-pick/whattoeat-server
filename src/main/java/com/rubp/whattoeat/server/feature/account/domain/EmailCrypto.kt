package com.rubp.whattoeat.server.feature.account.domain

import com.rubp.whattoeat.server.core.crypto.AesGcmCipher
import com.rubp.whattoeat.server.core.crypto.HmacSha256
import com.rubp.whattoeat.server.core.crypto.KeyFileReader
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
    private val encryptionCipher: AesGcmCipher
    private val hmacSha256: HmacSha256

    init {
        val encryptionKeyBytes = readKey(encryptionKeyLocation, "encryption")
        val hmacKeyBytes = readKey(hmacKeyLocation, "HMAC")
        if (encryptionKeyBytes.contentEquals(hmacKeyBytes)) {
            throw IllegalStateException("Account email encryption and HMAC require distinct keys")
        }

        encryptionCipher = AesGcmCipher(encryptionKeyBytes)
        hmacSha256 = HmacSha256(hmacKeyBytes)
    }

    fun encrypt(email: String): ByteArray {
        return encryptionCipher.encrypt(email.trim().toByteArray(StandardCharsets.UTF_8))
    }

    fun hmac(email: String): ByteArray {
        return hmacSha256.compute(email.trim().lowercase(Locale.ROOT).toByteArray(StandardCharsets.UTF_8))
    }

    private fun readKey(location: Resource, purpose: String): ByteArray {
        val key = try {
            KeyFileReader.readBase64(location)
        } catch (exception: IllegalStateException) {
            throw IllegalStateException("Failed to read account email $purpose key", exception)
        }

        if (key.size != AesGcmCipher.KEY_LENGTH_BYTES) {
            throw IllegalStateException("Account email $purpose key must contain ${AesGcmCipher.KEY_LENGTH_BYTES} bytes")
        }
        return key
    }
}
