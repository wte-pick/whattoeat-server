package com.rubp.whattoeat.server.feature.account.service

import com.rubp.whattoeat.server.feature.account.data.EmailCoolDownRepository
import com.rubp.whattoeat.server.feature.account.exception.EmailCooldownException
import org.springframework.stereotype.Service

@Service
class EmailCooldownService(
    private val emailCoolDownRepository: EmailCoolDownRepository
) {

    fun startCooldown(emailHmac: ByteArray) {
        if (!emailCoolDownRepository.tryStartCooldown(emailHmac)) {
            throw EmailCooldownException()
        }
    }
}
