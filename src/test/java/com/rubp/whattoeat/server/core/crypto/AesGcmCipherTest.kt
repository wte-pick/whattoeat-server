package com.rubp.whattoeat.server.core.crypto

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.core.io.ByteArrayResource
import java.nio.charset.StandardCharsets
import java.util.Base64
import kotlin.experimental.xor

class AesGcmCipherTest {
    private val key = ByteArray(AesGcmCipher.KEY_LENGTH_BYTES) { it.toByte() }
    private val cipher = AesGcmCipher(key)

    @Test
    fun encryptAndDecrypt_shouldRoundTripWithRandomIvAndAad() {
        val message = "user@example.com".toByteArray(StandardCharsets.UTF_8)
        val aad = "rating:12:HOT".toByteArray(StandardCharsets.UTF_8)

        assertArrayEquals(message, cipher.decrypt(cipher.encrypt(message)))
        assertArrayEquals(message, cipher.decrypt(cipher.encrypt(message, aad), aad))
        assertArrayEquals(ByteArray(0), cipher.decrypt(cipher.encrypt(ByteArray(0), aad), aad))
        assertFalse(cipher.encrypt(message).contentEquals(cipher.encrypt(message)))
    }

    @Test
    fun decrypt_shouldRejectInvalidPayloadWrongKeyAndWrongAad() {
        val message = "secret".toByteArray(StandardCharsets.UTF_8)
        val aadA = "scope:a".toByteArray(StandardCharsets.UTF_8)
        val aadB = "scope:b".toByteArray(StandardCharsets.UTF_8)
        val encrypted = cipher.encrypt(message)
        val encryptedWithAad = cipher.encrypt(message, aadA)
        val tampered = encrypted.copyOf().apply { this[lastIndex] = this[lastIndex] xor 1 }
        val otherCipher = AesGcmCipher(ByteArray(AesGcmCipher.KEY_LENGTH_BYTES) { (it + 1).toByte() })

        assertThrows(IllegalArgumentException::class.java) { cipher.decrypt(ByteArray(27)) }
        assertThrows(IllegalArgumentException::class.java) { cipher.decrypt(tampered) }
        assertThrows(IllegalArgumentException::class.java) { otherCipher.decrypt(encrypted) }
        assertThrows(IllegalArgumentException::class.java) { cipher.decrypt(encryptedWithAad, aadB) }
        assertThrows(IllegalArgumentException::class.java) { cipher.decrypt(encryptedWithAad) }
        assertThrows(IllegalArgumentException::class.java) { cipher.decrypt(encrypted, aadA) }
    }

    @Test
    fun fromBase64Resource_shouldLoadValidKeyAndRejectWrongLength() {
        val validEncoded = Base64.getEncoder().encodeToString(key).toByteArray(StandardCharsets.US_ASCII)
        val loaded = AesGcmCipher.fromBase64Resource(ByteArrayResource(validEncoded))
        val message = "hello".toByteArray(StandardCharsets.UTF_8)
        assertArrayEquals(message, loaded.decrypt(loaded.encrypt(message)))

        val shortEncoded = Base64.getEncoder().encodeToString(ByteArray(16)).toByteArray(StandardCharsets.US_ASCII)
        assertThrows(IllegalArgumentException::class.java) {
            AesGcmCipher.fromBase64Resource(ByteArrayResource(shortEncoded))
        }
    }
}
