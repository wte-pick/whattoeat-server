package com.rubp.whattoeat.server.feature.location.model

import com.rubp.whattoeat.server.core.json.JsonId

data class LocationResponse(
    @JsonId val id: Long,
    val name: String
)
