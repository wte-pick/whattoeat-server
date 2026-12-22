package com.rubp.whattoeat.server.feature.rating.data

import com.rubp.whattoeat.server.feature.rating.domain.RatingVoteType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import org.hibernate.annotations.OnDelete
import org.hibernate.annotations.OnDeleteAction
import java.time.Instant

@Entity
@Table(
    name = "stall_rating_vote",
    uniqueConstraints = [
        UniqueConstraint(name = "uk_stall_rating_vote_stall_rating_id_voter_id", columnNames = ["stall_rating_id", "voter_id"])
    ],
    indexes = [
        Index(name = "idx_stall_rating_vote_voter_id", columnList = "voter_id")
    ]
)
class StallRatingVoteEntry(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stall_rating_id", nullable = false, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    var stallRating: StallRatingEntry,

    @Column(name = "voter_id", nullable = false, updatable = false)
    var voterId: Long,

    @Enumerated(EnumType.STRING)
    @Column(name = "vote_type", nullable = false, length = 16)
    var voteType: RatingVoteType,

    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: Instant
)
