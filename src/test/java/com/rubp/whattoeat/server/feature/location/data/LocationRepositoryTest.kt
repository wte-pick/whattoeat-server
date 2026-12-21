package com.rubp.whattoeat.server.feature.location.data

import com.rubp.whattoeat.server.core.data.isForeignKeyViolation
import com.rubp.whattoeat.server.core.data.isUniqueViolation
import com.rubp.whattoeat.server.feature.location.domain.BuildingKind
import com.rubp.whattoeat.server.testsupport.MySqlContainerConfig
import com.rubp.whattoeat.server.testsupport.PostgresContainerConfig
import com.rubp.whattoeat.server.testsupport.RepositoryIntegrationTest
import com.rubp.whattoeat.server.testsupport.persistStall
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException

@RepositoryIntegrationTest
abstract class LocationRepositoryTest {

    @Autowired
    private lateinit var entityManager: TestEntityManager

    @Autowired
    private lateinit var campusRepository: CampusRepository

    @Autowired
    private lateinit var buildingRepository: BuildingRepository

    @Autowired
    private lateinit var locationRepository: LocationRepository

    @Test
    fun deleteCampus_shouldRejectWhenBuildingExists() {
        val campus = entityManager.persistAndFlush(CampusEntry(name = "东校区"))
        entityManager.persistAndFlush(
            BuildingEntry(
                campus = campus,
                name = "一食堂",
                kind = BuildingKind.CANTEEN,
                ordinal = 0
            )
        )
        val campusId = entityManager.getId(campus) as Long
        entityManager.flush()
        entityManager.clear()

        val exception = assertThrows(DataIntegrityViolationException::class.java) {
            campusRepository.deleteById(campusId)
            campusRepository.flush()
        }
        assertTrue(exception.isForeignKeyViolation())
    }

    @Test
    fun deleteBuilding_shouldRejectWhenLocationExists() {
        val campus = entityManager.persistAndFlush(CampusEntry(name = "东校区"))
        val building = entityManager.persistAndFlush(
            BuildingEntry(
                campus = campus,
                name = "一食堂",
                kind = BuildingKind.CANTEEN,
                ordinal = 0
            )
        )
        entityManager.persistAndFlush(
            LocationEntry(
                building = building,
                name = "一楼",
                ordinal = 0
            )
        )
        val buildingId = entityManager.getId(building) as Long
        entityManager.flush()
        entityManager.clear()

        val exception = assertThrows(DataIntegrityViolationException::class.java) {
            buildingRepository.deleteById(buildingId)
            buildingRepository.flush()
        }
        assertTrue(exception.isForeignKeyViolation())
    }

    @Test
    fun deleteLocation_shouldRejectWhenStallExists() {
        val campus = entityManager.persistAndFlush(CampusEntry(name = "东校区"))
        val building = entityManager.persistAndFlush(
            BuildingEntry(
                campus = campus,
                name = "一食堂",
                kind = BuildingKind.CANTEEN,
                ordinal = 0
            )
        )
        val location = entityManager.persistAndFlush(
            LocationEntry(
                building = building,
                name = "一楼",
                ordinal = 0
            )
        )
        val locationId = entityManager.getId(location) as Long
        entityManager.persistStall(locationId, 1, "在营档口")
        entityManager.flush()
        entityManager.clear()

        val exception = assertThrows(DataIntegrityViolationException::class.java) {
            locationRepository.deleteById(locationId)
            locationRepository.flush()
        }
        assertTrue(exception.isForeignKeyViolation())
    }

    @Test
    fun campus_shouldRejectCaseInsensitiveDuplicateName() {
        entityManager.persistAndFlush(CampusEntry(name = "Main Campus"))

        val exception = assertThrows(DataIntegrityViolationException::class.java) {
            campusRepository.saveAndFlush(CampusEntry(name = "main campus"))
        }
        assertTrue(exception.isUniqueViolation())
    }

    @Test
    fun building_shouldRejectCaseInsensitiveDuplicateNameInSameCampus() {
        val campus = entityManager.persistAndFlush(CampusEntry(name = "Main Campus"))
        entityManager.persistAndFlush(
            BuildingEntry(campus = campus, name = "East Canteen", kind = BuildingKind.CANTEEN, ordinal = 0)
        )

        val exception = assertThrows(DataIntegrityViolationException::class.java) {
            buildingRepository.saveAndFlush(
                BuildingEntry(campus = campus, name = "east canteen", kind = BuildingKind.CANTEEN, ordinal = 1)
            )
        }
        assertTrue(exception.isUniqueViolation())
    }

    @Test
    fun location_shouldRejectCaseInsensitiveDuplicateNameInSameBuilding() {
        val campus = entityManager.persistAndFlush(CampusEntry(name = "Main Campus"))
        val building = entityManager.persistAndFlush(
            BuildingEntry(campus = campus, name = "East Canteen", kind = BuildingKind.CANTEEN, ordinal = 0)
        )
        entityManager.persistAndFlush(LocationEntry(building = building, name = "Floor A", ordinal = 0))

        val exception = assertThrows(DataIntegrityViolationException::class.java) {
            locationRepository.saveAndFlush(LocationEntry(building = building, name = "floor a", ordinal = 1))
        }
        assertTrue(exception.isUniqueViolation())
    }

    @Test
    fun renameAndKindOnlyUpdate_shouldKeepNormalizedNameInSync() {
        val campus = entityManager.persistAndFlush(CampusEntry(name = "Main Campus"))
        val building = entityManager.persistAndFlush(
            BuildingEntry(campus = campus, name = "East Canteen", kind = BuildingKind.CANTEEN, ordinal = 0)
        )
        val location = entityManager.persistAndFlush(LocationEntry(building = building, name = "Floor A", ordinal = 0))

        assertEquals(1, campusRepository.updateNameById(campus.id, "main campus"))
        assertEquals(1, buildingRepository.updateById(building.id, null, BuildingKind.OTHER.name))
        entityManager.clear()

        val updatedCampus = campusRepository.findById(campus.id).orElseThrow()
        assertEquals("main campus", updatedCampus.name)
        assertEquals("main campus", updatedCampus.normalizedName)

        val kindOnlyBuilding = buildingRepository.findById(building.id).orElseThrow()
        assertEquals("East Canteen", kindOnlyBuilding.name)
        assertEquals("east canteen", kindOnlyBuilding.normalizedName)
        assertEquals(BuildingKind.OTHER, kindOnlyBuilding.kind)

        assertEquals(1, buildingRepository.updateById(building.id, "EAST canteen", null))
        assertEquals(1, locationRepository.updateNameById(location.id, "floor a"))
        entityManager.clear()

        val renamedBuilding = buildingRepository.findById(building.id).orElseThrow()
        assertEquals("EAST canteen", renamedBuilding.name)
        assertEquals("east canteen", renamedBuilding.normalizedName)
        assertEquals(BuildingKind.OTHER, renamedBuilding.kind)

        val renamedLocation = locationRepository.findById(location.id).orElseThrow()
        assertEquals("floor a", renamedLocation.name)
        assertEquals("floor a", renamedLocation.normalizedName)
    }
}

@Import(MySqlContainerConfig::class)
class MySqlLocationRepositoryTest : LocationRepositoryTest()

@Import(PostgresContainerConfig::class)
class PostgresLocationRepositoryTest : LocationRepositoryTest()
