package com.rubp.whattoeat.server.testsupport

import com.rubp.whattoeat.server.feature.account.data.AccountEntry
import com.rubp.whattoeat.server.feature.account.domain.AccountStatus
import com.rubp.whattoeat.server.feature.account.domain.Role
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import java.time.Instant

fun TestEntityManager.persistAccount(
    nickname: String,
    emailHmac: ByteArray,
    role: Role = Role.USER
): Long = persist(
    AccountEntry(nickname, "hash", ByteArray(32), emailHmac, role, AccountStatus.ACTIVE, Instant.EPOCH)
).id

fun TestEntityManager.deleteAccount(accountId: Long) {
    find(AccountEntry::class.java, accountId)?.let(::remove)
}
