package com.rubp.whattoeat.server.feature.stall.model

import com.rubp.whattoeat.server.core.validation.CleanText
import com.rubp.whattoeat.server.core.validation.DisplaySize
import jakarta.validation.constraints.Min

class CreateStallRequest(
    @field:Min(1) val slot: Int,
    name: String,
    val locationId: Long
) {
    @DisplaySize(min = 1, max = 40) @CleanText val name: String = name.trim()
}
