package com.rubp.whattoeat.server.feature.stall.data

import com.rubp.whattoeat.server.core.text.normalizeName
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

@Entity
@Table(
    name = "stall_category",
    uniqueConstraints = [UniqueConstraint(name = "uk_stall_category_normalized_name", columnNames = ["normalized_name"])]
)
class StallCategoryEntry(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    name: String
) {
    @Column(nullable = false, length = 100)
    var name: String = name
        set(value) {
            field = value
            normalizedName = value.normalizeName()
        }

    @Column(name = "normalized_name", nullable = false, length = 100)
    var normalizedName: String = name.normalizeName()
        protected set
}
