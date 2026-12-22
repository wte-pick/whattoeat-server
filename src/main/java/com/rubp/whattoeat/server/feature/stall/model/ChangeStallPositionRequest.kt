package com.rubp.whattoeat.server.feature.stall.model

import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size

data class ChangeStallPositionRequest(
    val locationId: Long,
    @field:Size(min = 1, max = 10) val slots: Set<@NotNull @Min(1) Int>
)
