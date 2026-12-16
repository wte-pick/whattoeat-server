package com.rubp.whattoeat.server.feature.location.data

import com.rubp.whattoeat.server.core.data.isForeignKeyViolation
import com.rubp.whattoeat.server.feature.location.domain.BuildingKind
import com.rubp.whattoeat.server.testsupport.MySqlContainerConfig
import com.rubp.whattoeat.server.testsupport.PostgresContainerConfig
import com.rubp.whattoeat.server.testsupport.persistStall
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.test.context.ActiveProfiles

@Tag("integration")
@DataJpaTest(showSql = false)
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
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
}

@Import(MySqlContainerConfig::class)
class MySqlLocationRepositoryTest : LocationRepositoryTest()

@Import(PostgresContainerConfig::class)
class PostgresLocationRepositoryTest : LocationRepositoryTest()
