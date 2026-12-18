package com.rubp.whattoeat.server.feature.location.model

import com.rubp.whattoeat.server.core.json.JsonStringId

data class CampusTreeResponse(
    @JsonStringId val id: Long,
    val name: String,
    val buildings: List<BuildingTreeResponse>
)
