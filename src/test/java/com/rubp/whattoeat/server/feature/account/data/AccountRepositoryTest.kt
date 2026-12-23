package com.rubp.whattoeat.server.feature.account.data

import com.rubp.whattoeat.server.core.id.Snowflake
import com.rubp.whattoeat.server.feature.account.domain.AccountStatus
import com.rubp.whattoeat.server.feature.account.domain.Role
import com.rubp.whattoeat.server.testsupport.MySqlContainerConfig
import com.rubp.whattoeat.server.testsupport.PostgresContainerConfig
import com.rubp.whattoeat.server.testsupport.RepositoryIntegrationTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.context.annotation.Import
import java.time.Instant

@RepositoryIntegrationTest
abstract class AccountRepositoryTest {

    @Autowired
    private lateinit var entityManager: TestEntityManager

    @Autowired
    private lateinit var accountRepository: AccountRepository

    @Autowired
    private lateinit var snowflake: Snowflake

    @Test
    fun save_shouldAssignSnowflakeIdBeforeFlush() {
        val account = newAccount()
        assertEquals(0L, account.id)

        val before = snowflake.nextId()
        val saved = accountRepository.save(account)
        val after = snowflake.nextId()

        assertTrue(saved.id in (before + 1)..<after) {
            "Expected account ID ${saved.id} to fall between Snowflake IDs $before and $after"
        }
        assertEquals(saved.id, account.id)
    }

    @Test
    fun save_shouldPersistGeneratedId() {
        val account = newAccount()
        val id = accountRepository.save(account).id
        entityManager.flush()
        entityManager.clear()

        val reloaded = accountRepository.findByEmailHmac(account.emailHmac).orElseThrow()
        assertEquals(id, reloaded.id)
        assertEquals(account.nickname, reloaded.nickname)
    }

    @Test
    fun save_shouldGenerateDistinctIdsForNewAccounts() {
        val first = accountRepository.save(newAccount(1))
        val second = accountRepository.save(newAccount(2))
        entityManager.flush()
        entityManager.clear()

        assertTrue(first.id < second.id)
        assertEquals(first.nickname, accountRepository.findById(first.id).orElseThrow().nickname)
        assertEquals(second.nickname, accountRepository.findById(second.id).orElseThrow().nickname)
    }

    @Test
    fun save_shouldPreserveIdWhenUpdatingDetachedAccount() {
        val account = accountRepository.save(newAccount())
        val id = account.id
        entityManager.flush()
        entityManager.clear()

        account.disable()
        val updated = accountRepository.save(account)
        entityManager.flush()
        entityManager.clear()

        assertEquals(id, updated.id)
        assertEquals(AccountStatus.DISABLED, accountRepository.findById(id).orElseThrow().status)
    }

    @Test
    fun findByIdForUpdate_shouldLoadAccountAndPersistRoleUpdate() {
        val account = accountRepository.save(newAccount())
        val id = account.id
        entityManager.flush()
        entityManager.clear()

        val lockedAccount = accountRepository.findByIdForUpdate(id).orElseThrow()
        assertEquals(Role.USER, lockedAccount.role)
        lockedAccount.role = Role.ADMIN

        entityManager.flush()
        entityManager.clear()

        val modifiedAccount = accountRepository.findById(id).orElseThrow()
        assertEquals(Role.ADMIN, modifiedAccount.role)
    }

    private fun newAccount(index: Int = 1) = AccountEntry(
        nickname = "user$index",
        passwordHash = "hash",
        emailCiphertext = ByteArray(32),
        emailHmac = ByteArray(32) { index.toByte() },
        role = Role.USER,
        status = AccountStatus.ACTIVE,
        createdAt = Instant.EPOCH
    )
}

@Import(MySqlContainerConfig::class)
class MySqlAccountRepositoryTest : AccountRepositoryTest()

@Import(PostgresContainerConfig::class)
class PostgresAccountRepositoryTest : AccountRepositoryTest()
