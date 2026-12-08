package com.rubp.whattoeat.server.core.model

data class CursorPageResponse<T>(
    val items: List<T>,
    val endCursor: String?,
    val hasMore: Boolean
)
