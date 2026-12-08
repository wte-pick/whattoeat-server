package com.rubp.whattoeat.server.feature.rating.controller

import com.rubp.whattoeat.server.feature.rating.service.RatingAdminService
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/admin")
class RatingAdminController(
    private val ratingAdminService: RatingAdminService
) {
    @DeleteMapping("/ratings/{ratingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteRating(@PathVariable("ratingId") ratingId: Long) {
        ratingAdminService.deleteRating(ratingId)
    }
}
