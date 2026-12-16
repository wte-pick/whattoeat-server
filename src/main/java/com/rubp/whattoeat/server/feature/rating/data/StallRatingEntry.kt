package com.rubp.whattoeat.server.feature.rating.data

import jakarta.persistence.CheckConstraint
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import org.hibernate.annotations.ColumnDefault
import java.time.Instant

@Entity
@Table(
    name = "stall_rating",
    indexes = [
        Index(
            name = "idx_stall_rating_stall_id_created_at_id_commenter_id_score",
            columnList = "stall_id, created_at DESC, id DESC, commenter_id, score"
        ),
        Index(
            name = "idx_stall_rating_stall_id_hot_score_helpful_count_created_at_id",
            columnList = "stall_id, hot_score DESC, helpful_count DESC, created_at DESC, id DESC"
        ),
        Index(
            name = "idx_stall_rating_commenter_id",
            columnList = "commenter_id"
        )
    ],
    check = [
        CheckConstraint(name = "ck_stall_rating_score", constraint = "score in (0, 0.5, 1, 1.5, 2, 2.5, 3, 3.5, 4, 4.5, 5)"),
        CheckConstraint(name = "ck_stall_rating_helpful_count", constraint = "helpful_count >= 0"),
        CheckConstraint(name = "ck_stall_rating_unhelpful_count", constraint = "unhelpful_count >= 0")
    ],
)
class StallRatingEntry(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @Column(name = "stall_id", nullable = false, updatable = false)
    var stallId: Long,

    @Column(name = "commenter_id", nullable = false, updatable = false)
    var commenterId: Long,

    @Column(nullable = false)
    var score: Double,

    @Column(length = 1000)
    var comment: String? = null,

    @Column(nullable = false)
    @ColumnDefault("false")
    var anonymous: Boolean = false,

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant,

    @Column(name = "helpful_count", nullable = false)
    @ColumnDefault("0")
    var helpfulCount: Long = 0,

    @Column(name = "unhelpful_count", nullable = false)
    @ColumnDefault("0")
    var unhelpfulCount: Long = 0,

    @Column(name = "hot_score", nullable = false)
    @ColumnDefault("0")
    var hotScore: Double = 0.0
)
