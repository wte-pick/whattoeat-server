package com.rubp.whattoeat.server.core.config

import com.rubp.whattoeat.server.core.error.ErrorResponseFactory
import com.rubp.whattoeat.server.core.i18n.Language
import org.springframework.context.MessageSource
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.support.ResourceBundleMessageSource
import org.springframework.web.servlet.LocaleResolver
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver
import java.nio.charset.StandardCharsets

@Configuration
class I18nConfig : WebMvcConfigurer {
    @Bean
    fun localeResolver(): LocaleResolver {
        val resolver = AcceptHeaderLocaleResolver()
        resolver.setDefaultLocale(Language.DEFAULT.locale)
        resolver.supportedLocales = Language.entries.map { it.locale }
        return resolver
    }

    @Bean
    fun messageSource(): MessageSource {
        return ResourceBundleMessageSource().apply {
            setBasenames("i18n/messages")
            setDefaultEncoding(StandardCharsets.UTF_8.name())
            setFallbackToSystemLocale(false)
        }
    }

    @Bean
    fun errorResponseFactory(
        messageSource: MessageSource,
        localeResolver: LocaleResolver
    ): ErrorResponseFactory {
        return ErrorResponseFactory(messageSource, localeResolver)
    }
}