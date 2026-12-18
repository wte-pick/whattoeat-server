package com.rubp.whattoeat.server.feature.location.model

import com.rubp.whattoeat.server.core.json.JsonStringId

data class CampusResponse(
    @JsonStringId val id: Long,
    val name: String
)
