package com.rubp.whattoeat.server.testsupport

import com.rubp.whattoeat.server.feature.account.data.AccountEntry
import com.rubp.whattoeat.server.feature.account.domain.AccountStatus
import com.rubp.whattoeat.server.feature.account.domain.Role
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import java.time.Instant

fun TestEntityManager.persistAccount(nickname: String, emailHmac: ByteArray): Long =
    persist(AccountEntry(nickname, "hash", ByteArray(32), emailHmac, Role.USER, AccountStatus.ACTIVE, Instant.EPOCH)).id
