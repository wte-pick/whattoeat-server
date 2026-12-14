package com.rubp.whattoeat.server.testsupport

import com.rubp.whattoeat.server.feature.dish.data.DishEntry
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager

fun TestEntityManager.persistDish(stallId: Long, name: String): Long =
    persist(DishEntry(name = name, stallId = stallId)).id
