package com.rubp.whattoeat.server.feature.moderation.service

import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType
import java.time.Instant

interface ModerationDismissHandler {
    val resourceType: ModerationResourceType

    fun onDismissed(
        submitterId: Long,
        createdAt: Instant,
        payloadJson: String
    )
}
