package com.rubp.whattoeat.server.core.id

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.security.SecureRandom
import java.time.Clock
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.max

@Component
class Snowflake(
    @param:Value($$"${app.snowflake.node-id}") private val nodeId: Long,
    private val clock: Clock
) {
    init {
        require(nodeId in 0..MAX_NODE_ID) {
            "APP_SNOWFLAKE_NODE_ID must be in 0 and $MAX_NODE_ID"
        }
    }

    private val lock = ReentrantLock()
    private val random = SecureRandom()
    private var lastTimestamp = 0L
    private var lastSequenceId = 0L

    fun nextId(): Long = lock.withLock {
        val now = clock.millis()
        check(now >= EPOCH_MILLIS) { "System time is earlier than the Snowflake epoch" }

        val timestamp = max(now - EPOCH_MILLIS, lastTimestamp)
        check(timestamp <= MAX_TIMESTAMP) { "Snowflake timestamp overflow" }

        if (timestamp > lastTimestamp) {
            lastTimestamp = timestamp
            lastSequenceId = random.nextLong(INITIAL_SEQUENCE_ID_BOUND)
        }

        check(lastSequenceId < MAX_SEQUENCE_ID) { "Snowflake sequence id overflow" }
        val sequenceId = ++lastSequenceId

        return sequenceId or (nodeId shl NODE_ID_SHIFT) or (timestamp shl TIMESTAMP_SHIFT)
    }

    companion object {
        private const val SEQUENCE_ID_BITS = 18
        private const val NODE_ID_BITS = 4
        private const val TIMESTAMP_BITS = 41

        private const val NODE_ID_SHIFT = SEQUENCE_ID_BITS
        private const val TIMESTAMP_SHIFT = SEQUENCE_ID_BITS + NODE_ID_BITS

        private const val MAX_SEQUENCE_ID = (1L shl SEQUENCE_ID_BITS) - 1
        private const val MAX_NODE_ID = (1L shl NODE_ID_BITS) - 1
        private const val MAX_TIMESTAMP = (1L shl TIMESTAMP_BITS) - 1

        private const val INITIAL_SEQUENCE_ID_BOUND = 1L shl (SEQUENCE_ID_BITS - 1)

        /**
         * 等于 Instant.parse("2026-01-01T00:00:00Z").toEpochMilli()
         */
        private const val EPOCH_MILLIS = 1767225600000L
    }
}
