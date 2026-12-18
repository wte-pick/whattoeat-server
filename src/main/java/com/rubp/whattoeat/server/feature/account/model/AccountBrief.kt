package com.rubp.whattoeat.server.feature.account.model

import com.rubp.whattoeat.server.core.json.JsonStringId

data class AccountBrief(
    @JsonStringId val id: Long,
    val name: String
)
