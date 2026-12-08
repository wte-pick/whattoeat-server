package com.rubp.whattoeat.server.core.error

import com.rubp.whattoeat.server.core.i18n.Language
import jakarta.servlet.http.HttpServletRequest
import org.jetbrains.annotations.PropertyKey
import org.springframework.context.MessageSource
import org.springframework.context.i18n.LocaleContextHolder
import org.springframework.web.servlet.LocaleResolver
import java.util.Locale

private const val BUNDLE_NAME = "i18n.messages"

class ErrorResponseFactory(
    private val messageSource: MessageSource,
    private val localeResolver: LocaleResolver
) {
    fun create(
        code: String,
        @PropertyKey(resourceBundle = BUNDLE_NAME) messageKey: String,
        vararg args: Any
    ): ErrorResponse {
        return create(LocaleContextHolder.getLocale(), code, messageKey, *args)
    }

    fun create(
        request: HttpServletRequest,
        code: String,
        @PropertyKey(resourceBundle = BUNDLE_NAME) messageKey: String,
        vararg args: Any
    ): ErrorResponse {
        return create(localeResolver.resolveLocale(request), code, messageKey, *args)
    }

    fun create(
        locale: Locale,
        code: String,
        @PropertyKey(resourceBundle = BUNDLE_NAME) messageKey: String,
        vararg args: Any
    ): ErrorResponse {
        val resolvedArgs = if (args.isEmpty()) null else Array(args.size) { formatArg(args[it], locale) }
        val message = messageSource.getMessage(messageKey, resolvedArgs, locale)
        return ErrorResponse(code, message)
    }

    private fun formatArg(arg: Any, locale: Locale): Any {
        if (arg !is Collection<*>) return arg
        val separator = Language.fromLocale(locale).separator
        return arg.joinToString(separator)
    }
}
