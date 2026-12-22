package com.rubp.whattoeat.server.feature.rating.exception

import com.rubp.whattoeat.server.core.error.ErrorResponse
import com.rubp.whattoeat.server.core.error.ErrorResponseFactory
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
@Order(0)
class RatingExceptionHandler(
    private val errorResponseFactory: ErrorResponseFactory
) {
    @ExceptionHandler(RatingNotFoundException::class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    fun handleRatingNotFound(): ErrorResponse {
        return errorResponseFactory.create("RATING_NOT_FOUND", "rating.not_found")
    }

    @ExceptionHandler(RatingForbiddenException::class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    fun handleRatingForbidden(): ErrorResponse {
        return errorResponseFactory.create("RATING_FORBIDDEN", "rating.forbidden")
    }

    @ExceptionHandler(RatingCooldownException::class)
    @ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
    fun handleRatingCooldown(): ErrorResponse {
        return errorResponseFactory.create("RATING_COOLDOWN", "rating.cooldown")
    }

    @ExceptionHandler(RatingDishUnavailableException::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun handleRatingDishUnavailable(): ErrorResponse {
        return errorResponseFactory.create("RATING_DISH_UNAVAILABLE", "rating.dish.unavailable")
    }

    @ExceptionHandler(RatingDishAlreadyExistsException::class)
    @ResponseStatus(HttpStatus.CONFLICT)
    fun handleRatingDishAlreadyExists(exception: RatingDishAlreadyExistsException): ErrorResponse {
        return errorResponseFactory.create(
            "RATING_DISH_ALREADY_EXISTS",
            "rating.dish.already_exists",
            exception.dishNames
        )
    }
}
