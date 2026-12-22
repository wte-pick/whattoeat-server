package com.rubp.whattoeat.server.core.crypto

import org.springframework.core.io.Resource
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class AesGcmCipher(keyBytes: ByteArray) {
    private val keySpec: SecretKeySpec
    private val random = SecureRandom()

    init {
        require(keyBytes.size == KEY_LENGTH_BYTES) {
            "AES-GCM key must contain $KEY_LENGTH_BYTES bytes"
        }
        keySpec = SecretKeySpec(keyBytes, "AES")
    }

    fun encrypt(plaintext: ByteArray, aad: ByteArray? = null): ByteArray {
        val iv = ByteArray(IV_LENGTH_BYTES)
        random.nextBytes(iv)

        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(TAG_LENGTH_BITS, iv))
            if (aad != null && aad.isNotEmpty()) {
                cipher.updateAAD(aad)
            }
            val ciphertextWithTag = cipher.doFinal(plaintext)
            ByteBuffer.allocate(iv.size + ciphertextWithTag.size)
                .put(iv)
                .put(ciphertextWithTag)
                .array()
        } catch (exception: GeneralSecurityException) {
            throw IllegalStateException("Failed to encrypt AES-GCM payload", exception)
        }
    }

    fun decrypt(payload: ByteArray, aad: ByteArray? = null): ByteArray {
        if (payload.size < MIN_PAYLOAD_BYTES) {
            throw IllegalArgumentException("Invalid AES-GCM payload")
        }

        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(TAG_LENGTH_BITS, payload, 0, IV_LENGTH_BYTES))
            if (aad != null && aad.isNotEmpty()) {
                cipher.updateAAD(aad)
            }
            cipher.doFinal(payload, IV_LENGTH_BYTES, payload.size - IV_LENGTH_BYTES)
        } catch (exception: AEADBadTagException) {
            throw IllegalArgumentException("Invalid AES-GCM payload", exception)
        } catch (exception: GeneralSecurityException) {
            throw IllegalStateException("Failed to decrypt AES-GCM payload", exception)
        }
    }

    companion object {
        const val KEY_LENGTH_BYTES = 32
        private const val IV_LENGTH_BYTES = 12
        private const val TAG_LENGTH_BITS = 128
        private const val TAG_LENGTH_BYTES = TAG_LENGTH_BITS / 8
        private const val MIN_PAYLOAD_BYTES = IV_LENGTH_BYTES + TAG_LENGTH_BYTES
        private const val TRANSFORMATION = "AES/GCM/NoPadding"

        fun fromBase64Resource(resource: Resource): AesGcmCipher {
            return AesGcmCipher(KeyFileReader.readBase64(resource))
        }
    }
}
