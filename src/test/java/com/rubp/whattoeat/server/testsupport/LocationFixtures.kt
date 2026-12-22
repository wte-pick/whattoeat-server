package com.rubp.whattoeat.server.testsupport

import com.rubp.whattoeat.server.feature.location.data.BuildingEntry
import com.rubp.whattoeat.server.feature.location.data.CampusEntry
import com.rubp.whattoeat.server.feature.location.data.LocationEntry
import com.rubp.whattoeat.server.feature.location.domain.BuildingKind
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager

fun TestEntityManager.persistLocation(campusName: String = "测试校区"): Long {
    val campus = persist(CampusEntry(name = campusName))
    val building = persist(BuildingEntry(campus = campus, name = "测试食堂", kind = BuildingKind.CANTEEN, ordinal = 1))
    return persist(LocationEntry(building = building, name = "一楼", ordinal = 1)).id
}
