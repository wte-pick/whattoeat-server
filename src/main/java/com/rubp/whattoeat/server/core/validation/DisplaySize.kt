package com.rubp.whattoeat.server.core.validation

import jakarta.validation.Constraint
import jakarta.validation.ConstraintValidator
import jakarta.validation.ConstraintValidatorContext
import jakarta.validation.Payload
import java.text.BreakIterator
import java.util.Locale
import kotlin.reflect.KClass


/**
 * 按字素算字符数，ASCII 算 1，其余算 2；
 *
 * 限制一个字素最多 10 码点
 */
@MustBeDocumented
@Constraint(validatedBy = [DisplaySize.DisplaySizeValidator::class])
@Target(AnnotationTarget.FIELD, AnnotationTarget.TYPE)
@Retention(AnnotationRetention.RUNTIME)
annotation class DisplaySize(
    val message: String = "display size must be between {min} and {max}",
    val groups: Array<KClass<*>> = [],
    val payload: Array<KClass<out Payload>> = [],
    val min: Int = 0,
    val max: Int = Int.MAX_VALUE,
) {
    class DisplaySizeValidator : ConstraintValidator<DisplaySize, String> {

        private var min: Int = 0
        private var max: Int = Int.MAX_VALUE

        override fun initialize(constraintAnnotation: DisplaySize) {
            min = constraintAnnotation.min
            max = constraintAnnotation.max
            require(min in 0..max) {
                "Display size limits must satisfy 0 <= min <= max"
            }
        }

        override fun isValid(value: String?, context: ConstraintValidatorContext?): Boolean {
            if (value == null) return true

            var size = 0L

            val iterator = BreakIterator.getCharacterInstance(Locale.ROOT)
            iterator.setText(value)

            var start = iterator.first()
            var end = iterator.next()

            while (end != BreakIterator.DONE) {
                if (value.codePointCount(start, end) > MAX_CODE_POINTS_PER_GRAPHEME) return false
                size += if (end - start == 1 && value[start].code <= 0x7F) 1 else 2
                if (size > max) return false
                start = end
                end = iterator.next()
            }

            return size >= min
        }

        private companion object {
            private const val MAX_CODE_POINTS_PER_GRAPHEME = 10
        }
    }
}


