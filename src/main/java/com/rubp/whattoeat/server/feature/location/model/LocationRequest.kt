package com.rubp.whattoeat.server.feature.location.model

import com.rubp.whattoeat.server.core.validation.CleanText
import com.rubp.whattoeat.server.core.validation.DisplaySize

class LocationRequest(name: String) {
    @DisplaySize(min = 1, max = 40) @CleanText val name: String = name.trim()
}
