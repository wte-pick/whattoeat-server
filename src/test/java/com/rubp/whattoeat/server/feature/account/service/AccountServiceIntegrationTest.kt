package com.rubp.whattoeat.server.feature.account.service

import com.rubp.whattoeat.server.feature.account.data.AccountRepository
import com.rubp.whattoeat.server.feature.account.domain.EmailCrypto
import com.rubp.whattoeat.server.feature.account.exception.EmailAlreadyRegisteredException
import com.rubp.whattoeat.server.testsupport.MySqlContainerConfig
import com.rubp.whattoeat.server.testsupport.PostgresContainerConfig
import com.rubp.whattoeat.server.testsupport.RepositoryIntegrationTest
import com.rubp.whattoeat.server.testsupport.persistAccount
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.context.annotation.Import
import org.springframework.security.crypto.password.PasswordEncoder
import java.time.Instant

@RepositoryIntegrationTest
abstract class AccountServiceIntegrationTest {

    @Autowired
    private lateinit var entityManager: TestEntityManager

    @Autowired
    private lateinit var accountRepository: AccountRepository

    @Test
    fun createRegisteredAccount_shouldRejectDuplicateEmailBeforeReturning() {
        val service = AccountService(accountRepository, mock(EmailCrypto::class.java), mock(PasswordEncoder::class.java))
        val emailHmac = ByteArray(32) { 1 }
        entityManager.persistAccount("existing", emailHmac)
        entityManager.flush()

        assertThrows(EmailAlreadyRegisteredException::class.java) {
            service.createRegisteredAccount("new", "hash", ByteArray(32), emailHmac, Instant.EPOCH)
        }
    }
}

@Import(MySqlContainerConfig::class)
class MySqlAccountServiceIntegrationTest : AccountServiceIntegrationTest()

@Import(PostgresContainerConfig::class)
class PostgresAccountServiceIntegrationTest : AccountServiceIntegrationTest()
