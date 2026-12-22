package com.rubp.whattoeat.server.feature.rating.exception

class RatingDishAlreadyExistsException(
    val dishNames: List<String>
) : RuntimeException()
