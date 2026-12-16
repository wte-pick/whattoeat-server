package com.rubp.whattoeat.server.feature.stall.model

import com.rubp.whattoeat.server.core.validation.CleanText
import com.rubp.whattoeat.server.core.validation.DisplaySize
import jakarta.validation.constraints.Min

class UpdateStallRequest(
    @field:Min(1) val slot: Int? = null,
    name: String? = null,
    val locationId: Long? = null
) {
    @DisplaySize(min = 1, max = 40) @CleanText val name: String? = name?.trim()

    init {
        if (slot == null && this.name == null && locationId == null) {
            throw IllegalArgumentException("至少提供一个要修改的字段")
        }
    }
}
