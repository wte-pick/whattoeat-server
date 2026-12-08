package com.rubp.whattoeat.server.feature.account.domain

import com.rubp.whattoeat.server.core.codec.Base64UrlCodec
import com.rubp.whattoeat.server.core.crypto.AesGcmCipher
import com.rubp.whattoeat.server.core.crypto.KeyFileReader
import org.springframework.beans.factory.annotation.Value
import org.springframework.core.io.Resource
import org.springframework.stereotype.Component
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

@Component
class AccountEmailCrypto(
    @Value($$"${account.email.encryption-key-location}") encryptionKeyLocation: Resource,
    @Value($$"${account.email.hmac-key-location}") hmacKeyLocation: Resource
) {
    private val encryptionCipher: AesGcmCipher
    private val hmacKey: SecretKeySpec

    init {
        val encryptionKeyBytes = readKey(encryptionKeyLocation, "encryption")
        val hmacKeyBytes = readKey(hmacKeyLocation, "HMAC")
        if (encryptionKeyBytes.contentEquals(hmacKeyBytes)) {
            throw IllegalStateException("Account email encryption and HMAC require distinct keys")
        }

        encryptionCipher = AesGcmCipher(encryptionKeyBytes)
        hmacKey = SecretKeySpec(hmacKeyBytes, HMAC_ALGORITHM)
    }

    fun encrypt(email: String): ByteArray {
        return encryptionCipher.encrypt(email.trim().toByteArray(StandardCharsets.UTF_8))
    }

    fun hmac(email: String): ByteArray {
        return hmac(email.trim().lowercase(Locale.ROOT).toByteArray(StandardCharsets.UTF_8))
    }

    fun hmacVerificationCode(sessionCode: ByteArray, verificationCode: String): ByteArray {
        val input = "verification-code:${Base64UrlCodec.encode(sessionCode)}:$verificationCode"
        return hmac(input.toByteArray(StandardCharsets.UTF_8))
    }

    private fun hmac(input: ByteArray): ByteArray {
        return try {
            val mac = Mac.getInstance(HMAC_ALGORITHM)
            mac.init(hmacKey)
            mac.doFinal(input)
        } catch (exception: GeneralSecurityException) {
            throw IllegalStateException("Failed to calculate account email HMAC", exception)
        }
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

    private companion object {
        private const val HMAC_ALGORITHM = "HmacSHA256"
    }
}
