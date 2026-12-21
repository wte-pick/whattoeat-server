package com.rubp.whattoeat.server.feature.stall.data

import jakarta.persistence.CheckConstraint
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.JoinColumn
import jakarta.persistence.JoinTable
import jakarta.persistence.ManyToMany
import jakarta.persistence.OneToMany
import jakarta.persistence.OrderBy
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import org.hibernate.annotations.ColumnDefault

@Entity
@Table(
    name = "stall",
    indexes = [Index(name = "idx_stall_location_id_slot_id", columnList = "location_id, slot, id")],
    uniqueConstraints = [
        UniqueConstraint(name = "uk_stall_id_location_id_active", columnNames = ["id", "location_id", "active"])
    ],
    check = [
        CheckConstraint(name = "ck_stall_slot", constraint = "slot >= 1"),
        CheckConstraint(name = "ck_stall_rating_count", constraint = "rating_count >= 0"),
        CheckConstraint(
            name = "ck_stall_average_score",
            constraint = "average_score is null or (average_score >= 0 and average_score <= 5)"
        )
    ]
)
class StallEntry(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @Column(nullable = false)
    var slot: Int,

    @Column(nullable = false, length = 200)
    var name: String,

    @Column(name = "location_id", nullable = false)
    var locationId: Long,

    @Column(nullable = false)
    var active: Boolean
) {
    @Column(name = "average_score", insertable = false, updatable = false)
    var averageScore: Double? = null

    @Column(name = "rating_count", nullable = false, insertable = false, updatable = false)
    @ColumnDefault("0")
    var ratingCount: Long = 0

    @OneToMany(fetch = FetchType.EAGER)
    @JoinColumn(name = "stall_id", insertable = false, updatable = false)
    @OrderBy("slot ASC")
    var slots: MutableList<StallSlotEntry> = mutableListOf()

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "stall_category_link",
        joinColumns = [JoinColumn(name = "stall_id", nullable = false)],
        inverseJoinColumns = [JoinColumn(name = "category_id", nullable = false)],
        indexes = [
            Index(name = "idx_stall_category_link_category_id", columnList = "category_id")
        ],
    )
    var categories: MutableSet<StallCategoryEntry> = mutableSetOf()
}
