package com.rubp.whattoeat.server.core.security

import org.springframework.security.oauth2.jwt.Jwt

fun Jwt.requireUserId(): Long =
    subject?.toLongOrNull() ?: throw IllegalStateException()
