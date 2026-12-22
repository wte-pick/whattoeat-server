package com.rubp.whattoeat.server.testsupport

import com.rubp.whattoeat.server.core.config.TimeConfig
import com.rubp.whattoeat.server.core.id.Snowflake
import org.junit.jupiter.api.Tag
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles
import java.lang.annotation.Inherited

@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@Inherited
@Tag("integration")
@DataJpaTest(showSql = false)
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(Snowflake::class, TimeConfig::class)
annotation class RepositoryIntegrationTest
