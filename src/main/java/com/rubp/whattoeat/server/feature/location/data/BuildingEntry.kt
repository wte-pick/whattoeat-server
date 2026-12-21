package com.rubp.whattoeat.server.feature.location.data

import com.rubp.whattoeat.server.core.text.normalizeName
import com.rubp.whattoeat.server.feature.location.domain.BuildingKind
import jakarta.persistence.CheckConstraint
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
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
    name = "building",
    uniqueConstraints = [UniqueConstraint(name = "uk_building_campus_id_normalized_name", columnNames = ["campus_id", "normalized_name"])],
    check = [CheckConstraint(name = "ck_building_ordinal", constraint = "ordinal >= 0")]
)
class BuildingEntry(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long = 0,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "campus_id", nullable = false)
    var campus: CampusEntry,

    name: String,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    var kind: BuildingKind,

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
