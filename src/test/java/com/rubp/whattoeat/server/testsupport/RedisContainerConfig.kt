package com.rubp.whattoeat.server.testsupport

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.data.redis.connection.RedisConnectionFactory
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory
import org.springframework.data.redis.core.StringRedisTemplate
import org.testcontainers.containers.GenericContainer

@TestConfiguration(proxyBeanMethods = false)
class RedisContainerConfig {
    @Bean(initMethod = "start", destroyMethod = "stop")
    fun redisContainer(): GenericContainer<*> =
        GenericContainer<Nothing>("redis:8.2").apply { addExposedPort(6379) }

    @Bean
    fun redisConnectionFactory(redisContainer: GenericContainer<*>) =
        LettuceConnectionFactory(redisContainer.host, redisContainer.getMappedPort(6379))

    @Bean
    fun stringRedisTemplate(connectionFactory: RedisConnectionFactory) =
        StringRedisTemplate(connectionFactory)
}
