package com.rubp.whattoeat.server.core.validation

import jakarta.validation.Constraint
import jakarta.validation.ConstraintValidator
import jakarta.validation.ConstraintValidatorContext
import jakarta.validation.Payload
import kotlin.reflect.KClass

/**
 * 校验文本不包含控制字符、行/段分隔符、孤立代理项、未分配码点、私用区字符
 */
@MustBeDocumented
@Constraint(validatedBy = [CleanText.Validator::class])
@Target(AnnotationTarget.FIELD, AnnotationTarget.TYPE)
@Retention(AnnotationRetention.RUNTIME)
annotation class CleanText(
    val message: String = "contains forbidden characters",
    val groups: Array<KClass<*>> = [],
    val payload: Array<KClass<out Payload>> = [],
) {
    class Validator : ConstraintValidator<CleanText, CharSequence> {

        override fun isValid(value: CharSequence?, context: ConstraintValidatorContext?): Boolean {
            if (value == null) return true

            var index = 0
            while (index < value.length) {
                val codePoint = Character.codePointAt(value, index)
                if (isForbidden(codePoint)) return false
                index += Character.charCount(codePoint)
            }
            return true
        }

        private fun isForbidden(codePoint: Int): Boolean = when (Character.getType(codePoint).toByte()) {
            Character.CONTROL,
            Character.LINE_SEPARATOR,
            Character.PARAGRAPH_SEPARATOR,
            Character.SURROGATE,
            Character.UNASSIGNED,
            Character.PRIVATE_USE -> true
            else -> false
        }
    }
}
