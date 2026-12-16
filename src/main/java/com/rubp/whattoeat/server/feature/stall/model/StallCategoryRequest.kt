package com.rubp.whattoeat.server.feature.stall.model

import com.rubp.whattoeat.server.core.validation.CleanText
import com.rubp.whattoeat.server.core.validation.DisplaySize

class StallCategoryRequest(name: String) {
    @DisplaySize(min = 1, max = 20) @CleanText val name: String = name.trim()
}
