package com.rubp.whattoeat.server.feature.account.domain

data class AuthenticatedAccount(
    val accountId: Long,
    val role: Role
)
