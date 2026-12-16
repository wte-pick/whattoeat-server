package com.rubp.whattoeat.server.feature.dish.data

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
    uniqueConstraints = [UniqueConstraint(columnNames = ["stall_id", "name"])]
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
