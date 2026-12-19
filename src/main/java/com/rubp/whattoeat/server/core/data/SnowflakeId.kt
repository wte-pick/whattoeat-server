package com.rubp.whattoeat.server.core.data

import com.rubp.whattoeat.server.core.id.Snowflake
import org.hibernate.annotations.IdGeneratorType
import org.hibernate.engine.spi.SharedSessionContractImplementor
import org.hibernate.generator.BeforeExecutionGenerator
import org.hibernate.generator.EventType
import org.hibernate.generator.EventTypeSets
import java.util.EnumSet

@MustBeDocumented
@IdGeneratorType(SnowflakeId.SnowflakeIdGenerator::class)
@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
annotation class SnowflakeId {

    class SnowflakeIdGenerator(
        private val snowflake: Snowflake
    ): BeforeExecutionGenerator {

        override fun generate(
            session: SharedSessionContractImplementor?,
            owner: Any?,
            currentValue: Any?,
            eventType: EventType?
        ): Long = snowflake.nextId()

        override fun getEventTypes(): EnumSet<EventType> = EventTypeSets.INSERT_ONLY
    }
}
