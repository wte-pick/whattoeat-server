package com.rubp.whattoeat.server.feature.rating.model

import com.fasterxml.jackson.annotation.JsonIgnore
import jakarta.validation.constraints.AssertTrue
import jakarta.validation.constraints.Size

class SubmitRatingRequest(
    val score: Double,
    comment: String? = null,
    val anonymous: Boolean = false,
    dishIds: List<Long> = emptyList(),
    newDishes: List<String> = emptyList()
) {

    @Size(max = 1000, message = "{rating.comment.too_long}")
    val comment: String? = comment?.trim()?.ifEmpty { null }

    val dishIds: List<Long> = dishIds.distinct()

    val newDishes: List<String> = newDishes.map { it.trim() }.distinct()

    @JsonIgnore
    @AssertTrue(message = "{rating.score.invalid}")
    fun isScoreValid(): Boolean = score in VALID_SCORES

    @JsonIgnore
    @AssertTrue(message = "{rating.new_dishes.invalid_name}")
    fun isNewDishesValid(): Boolean = newDishes.all { it.length in 1..MAX_DISH_NAME_LENGTH }

    @JsonIgnore
    @AssertTrue(message = "{rating.dishes.too_many}")
    fun isDishCountValid(): Boolean = dishIds.size + newDishes.size <= MAX_DISH_COUNT

    private companion object {
        private val VALID_SCORES = setOf(0.0, 0.5, 1.0, 1.5, 2.0, 2.5, 3.0, 3.5, 4.0, 4.5, 5.0)
        private const val MAX_DISH_NAME_LENGTH = 80
        private const val MAX_DISH_COUNT = 10
    }
}
