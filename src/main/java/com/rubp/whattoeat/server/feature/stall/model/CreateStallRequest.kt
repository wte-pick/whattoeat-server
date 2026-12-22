package com.rubp.whattoeat.server.feature.stall.model

import com.rubp.whattoeat.server.core.validation.CleanText
import com.rubp.whattoeat.server.core.validation.DisplaySize
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size

class CreateStallRequest(
    @field:Size(min = 1, max = 10) val slots: Set<@NotNull @Min(1) Int>,
    name: String,
    val locationId: Long
) {
    @DisplaySize(min = 1, max = 40) @CleanText val name: String = name.trim()
}
