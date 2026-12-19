package com.rubp.whattoeat.server.feature.account.model

import com.rubp.whattoeat.server.core.json.JsonId

data class AccountBrief(
    @JsonId val id: Long,
    val name: String
)
