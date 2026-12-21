package com.rubp.whattoeat.server.testsupport

import com.rubp.whattoeat.server.feature.stall.data.StallEntry
import com.rubp.whattoeat.server.feature.stall.data.StallSlotEntry
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager

fun TestEntityManager.persistStall(locationId: Long, slot: Int, name: String): Long {
    val stall = persist(StallEntry(name = name, locationId = locationId, active = true))
    persist(StallSlotEntry(stall.id, slot, locationId, stall.active))
    return stall.id
}
