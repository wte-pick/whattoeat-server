package com.rubp.whattoeat.server.feature.location.model

import com.rubp.whattoeat.server.core.validation.CleanText
import com.rubp.whattoeat.server.core.validation.DisplaySize
import com.rubp.whattoeat.server.feature.location.domain.BuildingKind

class UpdateBuildingRequest(
    name: String? = null,
    val kind: BuildingKind? = null
) {
    @DisplaySize(min = 1, max = 40) @CleanText val name: String? = name?.trim()

    init {
        if (this.name == null && kind == null) {
            throw IllegalArgumentException("至少提供一个要修改的字段")
        }
    }
}
