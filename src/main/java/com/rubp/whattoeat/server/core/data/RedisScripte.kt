package com.rubp.whattoeat.server.core.data

import org.springframework.data.redis.core.script.DefaultRedisScript

val compareAndDeleteScript = DefaultRedisScript("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                redis.call('DEL', KEYS[1])
                return 1
            end
            return 0
        """.trimIndent(),
    Long::class.java
)