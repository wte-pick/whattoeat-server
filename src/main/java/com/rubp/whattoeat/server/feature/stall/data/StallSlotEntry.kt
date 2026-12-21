package com.rubp.whattoeat.server.feature.stall.data

import jakarta.persistence.CheckConstraint
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.Table
import java.io.Serializable

@Entity
@IdClass(StallSlotEntry.StallSlotId::class)
@Table(
    name = "stall_slot",
    check = [
        CheckConstraint(name = "ck_stall_slot_slot", constraint = "slot >= 1")
    ]
)
class StallSlotEntry(
    @Id
    @Column(name = "stall_id", nullable = false)
    var stallId: Long,

    @Id
    @Column(nullable = false)
    var slot: Int,

    @Column(name = "location_id", nullable = false, updatable = false)
    var locationId: Long,

    @Column(nullable = false, updatable = false)
    var active: Boolean
) {
    data class StallSlotId(
        var stallId: Long = 0,
        var slot: Int = 0
    ) : Serializable
}
