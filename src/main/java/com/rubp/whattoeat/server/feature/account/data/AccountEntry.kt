package com.rubp.whattoeat.server.feature.account.data

import com.rubp.whattoeat.server.feature.account.domain.AccountStatus
import com.rubp.whattoeat.server.feature.account.domain.Role
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "account")
class AccountEntry(
    @Column
    var username: String?,

    @Column(name = "password_hash")
    var passwordHash: String?,

    emailCiphertext: ByteArray,
    emailHmac: ByteArray,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    val role: Role,

    status: AccountStatus,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set

    @Column(name = "email_ciphertext", nullable = false, length = 282)
    var emailCiphertext: ByteArray = emailCiphertext
        protected set

    @Column(name = "email_hmac", nullable = false, unique = true, length = 32)
    var emailHmac: ByteArray = emailHmac
        protected set

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    var status: AccountStatus = status
        protected set

    fun activate() {
        status = AccountStatus.ACTIVE
    }

    fun disable() {
        status = AccountStatus.DISABLED
    }

    fun setEmail(emailCiphertext: ByteArray, emailHmac: ByteArray) {
        this.emailCiphertext = emailCiphertext
        this.emailHmac = emailHmac
    }
}
