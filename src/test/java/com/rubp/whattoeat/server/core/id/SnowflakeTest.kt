package com.rubp.whattoeat.server.core.id

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import java.time.Instant
import java.time.InstantSource
import java.time.ZoneOffset
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class SnowflakeTest {
    private val epoch = Instant.parse("2026-01-01T00:00:00Z")
    private var elapsedMillis = 1_000L
    private val clock = InstantSource { epoch.plusMillis(elapsedMillis) }.withZone(ZoneOffset.UTC)

    @ParameterizedTest
    @ValueSource(longs = [-1L, 16L])
    fun constructor_shouldRejectInvalidNodeId(nodeId: Long) {
        assertThrows(IllegalArgumentException::class.java) { Snowflake(nodeId, clock) }
    }

    @ParameterizedTest
    @ValueSource(longs = [0L, 5L, 15L])
    fun nextId_shouldEncodeTimestampNodeIdAndInitialSequence(nodeId: Long) {
        val id = Snowflake(nodeId, clock).nextId()

        assertEquals(elapsedMillis, id ushr 22)
        assertEquals(nodeId, (id ushr 18) and 0xFL)
        assertTrue((id and MAX_SEQUENCE_ID) in 1L..(1L shl 17))
    }

    @Test
    fun nextId_shouldRejectTimeBeforeEpoch() {
        elapsedMillis = -1L
        val snowflake = Snowflake(0L, clock)

        assertThrows(IllegalStateException::class.java) { snowflake.nextId() }
    }

    @Test
    fun nextId_shouldKeepZeroReservedAtEpoch() {
        elapsedMillis = 0L
        val snowflake = Snowflake(0L, clock)

        assertTrue(snowflake.nextId() in 1L..MAX_SEQUENCE_ID)
    }

    @Test
    fun nextId_shouldAcceptLastTimestampAndRejectOverflow() {
        elapsedMillis = (1L shl 41) - 1
        val snowflake = Snowflake(15L, clock)

        assertEquals(elapsedMillis, snowflake.nextId() ushr 22)
        elapsedMillis++
        assertThrows(IllegalStateException::class.java) { snowflake.nextId() }
    }

    @Test
    fun nextId_shouldIncrementSequenceUntilClockPassesPreviousTimestamp() {
        val snowflake = Snowflake(3L, clock)
        val first = snowflake.nextId()

        assertEquals(first + 1, snowflake.nextId())
        elapsedMillis -= 10
        assertEquals(first + 2, snowflake.nextId())
        elapsedMillis += 10
        assertEquals(first + 3, snowflake.nextId())

        elapsedMillis++
        val next = snowflake.nextId()
        assertEquals(elapsedMillis, next ushr 22)
        assertTrue(next > first + 3)
    }

    @Test
    fun nextId_shouldRejectSequenceOverflowAndRecoverOnNextMillisecond() {
        val snowflake = Snowflake(0L, clock)
        val first = snowflake.nextId()
        val last = first or MAX_SEQUENCE_ID
        var id = first
        repeat((last - first).toInt()) { id = snowflake.nextId() }

        assertEquals(last, id)
        assertThrows(IllegalStateException::class.java) { snowflake.nextId() }
        elapsedMillis++
        assertEquals(elapsedMillis, snowflake.nextId() ushr 22)
    }

    @Test
    fun nextId_shouldGenerateConsecutiveIdsAcrossThreadsInOneMillisecond() {
        val snowflake = Snowflake(7L, clock)
        val threads = 8
        val start = CyclicBarrier(threads)
        val ids = Executors.newFixedThreadPool(threads).use { pool ->
            val tasks = List(threads) {
                pool.submit<LongArray> {
                    start.await(10, TimeUnit.SECONDS)
                    LongArray(1_000) { snowflake.nextId() }
                }
            }
            tasks.flatMap { it.get(10, TimeUnit.SECONDS).asList() }.sorted()
        }

        ids.forEachIndexed { index, id -> assertEquals(ids.first() + index, id) }
    }

    companion object {
        private const val MAX_SEQUENCE_ID = (1L shl 18) - 1
    }
}
