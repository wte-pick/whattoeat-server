package com.rubp.whattoeat.server.feature.rating.data

import jakarta.persistence.Column
import jakarta.persistence.Entity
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

@Entity
@Table(
    name = "dish_rating",
    uniqueConstraints = [
        UniqueConstraint(name = "uk_dish_rating_dish_id_stall_rating_id", columnNames = ["dish_id", "stall_rating_id"])
    ],
    indexes = [
        Index(name = "idx_dish_rating_stall_rating_id_dish_id", columnList = "stall_rating_id, dish_id")
    ]
)
class DishRatingEntry(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "stall_rating_id", nullable = false, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    var stallRating: StallRatingEntry,

    @Column(name = "dish_id", nullable = false, updatable = false)
    var dishId: Long
)
