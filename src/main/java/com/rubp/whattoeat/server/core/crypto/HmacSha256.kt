package com.rubp.whattoeat.server.core.crypto

import org.springframework.core.io.Resource
import java.security.GeneralSecurityException
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class HmacSha256(keyBytes: ByteArray) {
    private val keySpec: SecretKeySpec

    init {
        require(keyBytes.size == KEY_LENGTH_BYTES) {
            "HMAC-SHA256 key must contain $KEY_LENGTH_BYTES bytes"
        }
        keySpec = SecretKeySpec(keyBytes, ALGORITHM)
    }

    fun compute(input: ByteArray): ByteArray {
        return try {
            val mac = Mac.getInstance(ALGORITHM)
            mac.init(keySpec)
            mac.doFinal(input)
        } catch (exception: GeneralSecurityException) {
            throw IllegalStateException("Failed to calculate HMAC-SHA256", exception)
        }
    }

    fun verify(input: ByteArray, expected: ByteArray): Boolean {
        return MessageDigest.isEqual(compute(input), expected)
    }

    companion object {
        const val KEY_LENGTH_BYTES = 32
        private const val ALGORITHM = "HmacSHA256"

        fun fromBase64Resource(resource: Resource): HmacSha256 {
            return HmacSha256(KeyFileReader.readBase64(resource))
        }
    }
}
