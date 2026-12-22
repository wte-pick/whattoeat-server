package com.rubp.whattoeat.server.feature.location.data

import com.rubp.whattoeat.server.core.text.normalizeName
import jakarta.persistence.CheckConstraint
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint

@Entity
@Table(
    name = "location",
    uniqueConstraints = [UniqueConstraint(name = "uk_location_building_id_normalized_name", columnNames = ["building_id", "normalized_name"])],
    check = [CheckConstraint(name = "ck_location_ordinal", constraint = "ordinal >= 0")]
)
class LocationEntry(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "building_id", nullable = false)
    var building: BuildingEntry,

    name: String,

    @Column(nullable = false)
    var ordinal: Int
) {
    @Column(nullable = false, length = 200)
    var name: String = name
        set(value) {
            field = value
            normalizedName = value.normalizeName()
        }

    @Column(name = "normalized_name", nullable = false, length = 200)
    var normalizedName: String = name.normalizeName()
        protected set
}
