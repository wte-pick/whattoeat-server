package com.rubp.whattoeat.server.feature.location.model

import com.rubp.whattoeat.server.core.json.JsonId

data class CampusTreeResponse(
    @JsonId val id: Long,
    val name: String,
    val buildings: List<BuildingTreeResponse>
)
