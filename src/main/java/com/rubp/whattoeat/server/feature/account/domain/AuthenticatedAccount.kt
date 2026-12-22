package com.rubp.whattoeat.server.feature.account.domain

data class AuthenticatedAccount(
    val id: Long,
    val role: Role
)
