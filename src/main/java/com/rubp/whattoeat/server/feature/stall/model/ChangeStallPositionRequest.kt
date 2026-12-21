package com.rubp.whattoeat.server.feature.stall.model

import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.NotNull

data class ChangeStallPositionRequest(
    val locationId: Long,
    @field:NotEmpty val slots: Set<@NotNull @Min(1) Int>
)
