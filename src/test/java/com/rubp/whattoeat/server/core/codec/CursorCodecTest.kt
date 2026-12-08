package com.rubp.whattoeat.server.core.codec

import com.rubp.whattoeat.server.core.crypto.AesGcmCipher
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.core.io.ByteArrayResource
import tools.jackson.databind.json.JsonMapper
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.Base64

class CursorCodecTest {
    private val jsonMapper = JsonMapper.builder().findAndAddModules().build()
    private val key = ByteArray(AesGcmCipher.KEY_LENGTH_BYTES) { it.toByte() }
    private val codec = CursorCodec(base64Resource(key), jsonMapper)

    @Test
    fun encodeAndDecode_shouldRoundTripPayloadAndPreservePrecision() {
        val payload = SampleCursor(
            hotScore = 0.685314159265359,
            helpfulCount = 42L,
            createdAt = Instant.parse("2026-12-08T06:00:00.123456Z"),
            id = 999L
        )

        val encoded = codec.encode(payload, "rating:12:HOT")
        val decoded = codec.decode(encoded, "rating:12:HOT", SampleCursor::class.java)

        assertEquals(payload, decoded)
    }

    @Test
    fun decode_shouldRejectWrongScopeInvalidEncodingTamperingAndSchemaMismatch() {
        val payload = SampleCursor(0.5, 3L, Instant.parse("2026-12-08T06:00:00Z"), 10L)
        val validCursor = codec.encode(payload, "rating:12:HOT")
        val tamperedChars = validCursor.toCharArray().apply {
            this[10] = if (this[10] == 'A') 'B' else 'A'
        }
        val tamperedCursor = String(tamperedChars)
        val wrongSchemaCursor = codec.encode(OtherCursor(id = 10L), "rating:12:HOT")

        assertThrows(InvalidCursorException::class.java) {
            codec.decode(validCursor, "rating:13:HOT", SampleCursor::class.java)
        }
        assertThrows(InvalidCursorException::class.java) {
            codec.decode("   ", "rating:12:HOT", SampleCursor::class.java)
        }
        assertThrows(InvalidCursorException::class.java) {
            codec.decode("not*base64url", "rating:12:HOT", SampleCursor::class.java)
        }
        assertThrows(InvalidCursorException::class.java) {
            codec.decode(tamperedCursor, "rating:12:HOT", SampleCursor::class.java)
        }
        assertThrows(InvalidCursorException::class.java) {
            codec.decode(wrongSchemaCursor, "rating:12:HOT", SampleCursor::class.java)
        }
    }

    @Test
    fun constructor_shouldRejectInvalidKeyLength() {
        assertThrows(IllegalArgumentException::class.java) {
            CursorCodec(base64Resource(ByteArray(16)), jsonMapper)
        }
    }

    private fun base64Resource(keyBytes: ByteArray): ByteArrayResource {
        val encoded = Base64.getEncoder().encodeToString(keyBytes)
        return ByteArrayResource(encoded.toByteArray(StandardCharsets.US_ASCII))
    }

    data class SampleCursor(
        val hotScore: Double,
        val helpfulCount: Long,
        val createdAt: Instant,
        val id: Long
    )

    data class OtherCursor(val id: Long)
}
