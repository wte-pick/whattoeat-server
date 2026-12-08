package com.rubp.whattoeat.server.core.codec

import com.rubp.whattoeat.server.core.crypto.AesGcmCipher
import org.springframework.beans.factory.annotation.Value
import org.springframework.core.io.Resource
import org.springframework.stereotype.Component
import tools.jackson.core.JacksonException
import tools.jackson.databind.json.JsonMapper
import java.nio.charset.StandardCharsets

@Component
class CursorCodec(
    @Value($$"${app.cursor.encryption-key-location}") encryptionKeyLocation: Resource,
    private val jsonMapper: JsonMapper
) {
    private val cipher: AesGcmCipher = AesGcmCipher.fromBase64Resource(encryptionKeyLocation)

    fun encode(payload: Any, scope: String): String {
        require(scope.isNotBlank()) { "Cursor scope must not be blank" }
        val plaintext = jsonMapper.writeValueAsBytes(payload)
        val ciphertext = cipher.encrypt(plaintext, scope.toByteArray(StandardCharsets.UTF_8))
        return Base64UrlCodec.encode(ciphertext)
    }

    fun <T: Any> decode(cursor: String, scope: String, type: Class<T>): T {
        require(scope.isNotBlank()) { "Cursor scope must not be blank" }
        if (cursor.isBlank()) throw InvalidCursorException()

        return try {
            val ciphertext = Base64UrlCodec.decode(cursor)
            val plaintext = cipher.decrypt(ciphertext, scope.toByteArray(StandardCharsets.UTF_8))
            jsonMapper.readValue(plaintext, type) ?: throw InvalidCursorException()
        } catch (_: IllegalArgumentException) {
            throw InvalidCursorException()
        } catch (_: JacksonException) {
            throw InvalidCursorException()
        }
    }

}
