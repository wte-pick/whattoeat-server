package com.rubp.whattoeat.server.feature.rating.model

import com.fasterxml.jackson.annotation.JsonIgnore
import com.rubp.whattoeat.server.core.text.normalizeName
import com.rubp.whattoeat.server.core.validation.CleanText
import com.rubp.whattoeat.server.core.validation.DisplaySize
import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.Size

class SubmitRatingRequest(
    val score: Double,
    comment: String? = null,
    val anonymous: Boolean = false,
    dishIds: List<Long> = emptyList(),
    newDishes: List<String> = emptyList()
) {

    @Size(max = 1000)
    val comment: String? = comment?.trim()?.ifEmpty { null }

    val dishIds: List<Long> = dishIds.distinct()

    val newDishes: List<@DisplaySize(min = 1, max = 40) @CleanText String> =
        newDishes.map { it.trim() }.distinctBy(String::normalizeName)

    @JsonIgnore
    @AssertTrue
    fun isScoreValid(): Boolean = score in VALID_SCORES

    @JsonIgnore
    @AssertTrue
    fun isDishCountValid(): Boolean = dishIds.size + newDishes.size <= MAX_DISH_COUNT

    private companion object {
        private val VALID_SCORES = setOf(0.0, 0.5, 1.0, 1.5, 2.0, 2.5, 3.0, 3.5, 4.0, 4.5, 5.0)
        private const val MAX_DISH_COUNT = 10
    }
}
