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
import jakarta.persistence.UniqueConstraint
import java.time.Instant

@Entity
@Table(
    name = "account",
    uniqueConstraints = [
        UniqueConstraint(name = AccountEntry.EMAIL_HMAC_UNIQUE_CONSTRAINT, columnNames = ["email_hmac"])
    ]
)
class AccountEntry(
    @Column(nullable = false, length = 100)
    var nickname: String,

    @Column(name = "password_hash", nullable = false, length = 255)
    var passwordHash: String,

    emailCiphertext: ByteArray,
    emailHmac: ByteArray,
    role: Role,
    status: AccountStatus,
    createdAt: Instant
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0
        protected set

    @Column(name = "email_ciphertext", nullable = false, length = 282)
    var emailCiphertext: ByteArray = emailCiphertext
        protected set

    @Column(name = "email_hmac", nullable = false, length = 32)
    var emailHmac: ByteArray = emailHmac
        protected set

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    var role: Role = role
        protected set

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    var status: AccountStatus = status
        protected set

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant = createdAt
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

    companion object {
        const val EMAIL_HMAC_UNIQUE_CONSTRAINT = "uk_account_email_hmac"
    }
}
