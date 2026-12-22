package com.rubp.whattoeat.server.feature.rating.service

import com.rubp.whattoeat.server.core.transaction.onTransactionCommitted
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType
import com.rubp.whattoeat.server.feature.moderation.service.ModerationDismissHandler
import com.rubp.whattoeat.server.feature.rating.data.RatingCooldownRepository
import com.rubp.whattoeat.server.feature.rating.domain.RatingModerationPayload
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.readValue
import java.time.Instant

@Service
class RatingModerationDismissHandler(
    private val ratingCooldownRepository: RatingCooldownRepository,
    private val jsonMapper: JsonMapper
) : ModerationDismissHandler {

    override val resourceType: ModerationResourceType = ModerationResourceType.RATING
    private val log = LoggerFactory.getLogger(RatingModerationDismissHandler::class.java)

    override fun onDismissed(submitterId: Long, createdAt: Instant, payloadJson: String) {
        val stallId = jsonMapper.readValue<RatingModerationPayload>(payloadJson).stallId

        onTransactionCommitted {
            try {
                ratingCooldownRepository.clearCooldown(submitterId, stallId, createdAt)
            } catch (exception: Exception) {
                log.warn("Failed to clear dismissed rating cooldown for submitter {} at stall {}", submitterId, stallId, exception)
            }
        }
    }
}
