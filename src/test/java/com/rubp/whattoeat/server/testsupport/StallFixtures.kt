package com.rubp.whattoeat.server.testsupport

import com.rubp.whattoeat.server.feature.stall.data.StallEntry
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager

fun TestEntityManager.persistStall(locationId: Long, slot: Int, name: String): Long =
    persist(StallEntry(slot = slot, name = name, locationId = locationId, active = true)).id
