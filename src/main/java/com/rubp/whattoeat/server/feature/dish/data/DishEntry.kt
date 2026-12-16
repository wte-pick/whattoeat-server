package com.rubp.whattoeat.server.feature.dish.data

import jakarta.persistence.CheckConstraint
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import org.hibernate.annotations.ColumnDefault

@Entity
@Table(
    name = "dish",
    uniqueConstraints = [UniqueConstraint(name = "uk_dish_stall_id_name", columnNames = ["stall_id", "name"])],
    check = [
        CheckConstraint(name = "ck_dish_rating_count", constraint = "rating_count >= 0"),
        CheckConstraint(
            name = "ck_dish_average_score",
            constraint = "average_score is null or (average_score >= 0 and average_score <= 5)"
        )
    ]
)
class DishEntry(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @Column(nullable = false, length = 200)
    var name: String,

    @Column(name = "stall_id", nullable = false)
    var stallId: Long
) {
    @Column(name = "average_score", insertable = false, updatable = false)
    var averageScore: Double? = null

    @Column(name = "rating_count", nullable = false, insertable = false, updatable = false)
    @ColumnDefault("0")
    var ratingCount: Long = 0
}
