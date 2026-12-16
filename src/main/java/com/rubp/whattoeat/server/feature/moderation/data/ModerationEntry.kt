package com.rubp.whattoeat.server.feature.moderation.data

import com.rubp.whattoeat.server.feature.moderation.domain.ModerationOperation
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationStatus
import jakarta.persistence.CheckConstraint
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant

@Entity
@Table(
    name = "moderation",
    indexes = [
        Index(
            name = "idx_moderation_status_resource_type_created_at_id",
            columnList = "status, resource_type, created_at, id"
        ),
        Index(
            name = "idx_moderation_submitter_id_created_at_id",
            columnList = "submitter_id, created_at DESC, id DESC"
        ),
        Index(
            name = "idx_moderation_moderator_id",
            columnList = "moderator_id"
        )
    ],
    check = [
        CheckConstraint(
            name = "ck_moderation_operation_resource_id",
            constraint = """
                (operation = 'UPDATE' AND resource_id IS NOT NULL)
                OR (
                    operation = 'CREATE'
                    AND (
                        (status = 'APPROVED' AND resource_id IS NOT NULL)
                        OR (status <> 'APPROVED' AND resource_id IS NULL)
                    )
                )
            """
        ),
        CheckConstraint(
            name = "ck_moderation_status_fields",
            constraint = """
                (
                    status = 'PENDING'
                    AND moderator_id IS NULL
                    AND moderated_at IS NULL
                    AND reject_reason IS NULL
                )
                OR (
                    status = 'APPROVED'
                    AND moderator_id IS NOT NULL
                    AND moderated_at IS NOT NULL
                    AND reject_reason IS NULL
                )
                OR (
                    status = 'REJECTED'
                    AND moderator_id IS NOT NULL
                    AND moderated_at IS NOT NULL
                )
            """
        )
    ]
)
class ModerationEntry(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var status: ModerationStatus = ModerationStatus.PENDING,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 30)
    var operation: ModerationOperation,

    @Enumerated(EnumType.STRING)
    @Column(name = "resource_type", nullable = false, updatable = false, length = 30)
    var resourceType: ModerationResourceType,

    @Column(name = "resource_id")
    var resourceId: Long? = null,

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, updatable = false)
    var payload: String,

    @Column(name = "reject_reason", length = 300)
    var rejectReason: String? = null,

    @Column(name = "submitter_id", nullable = false, updatable = false)
    var submitterId: Long,

    @Column(name = "moderator_id")
    var moderatorId: Long? = null,

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant,

    @Column(name = "moderated_at")
    var moderatedAt: Instant? = null
)
