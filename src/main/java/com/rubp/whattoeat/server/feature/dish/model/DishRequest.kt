package com.rubp.whattoeat.server.feature.dish.model

import com.rubp.whattoeat.server.core.validation.CleanText
import com.rubp.whattoeat.server.core.validation.DisplaySize

class DishRequest(name: String) {
    @DisplaySize(min = 1, max = 40) @CleanText val name: String = name.trim()
}
