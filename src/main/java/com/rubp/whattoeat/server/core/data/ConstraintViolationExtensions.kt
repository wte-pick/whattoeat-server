package com.rubp.whattoeat.server.core.data

import org.hibernate.exception.ConstraintViolationException
import org.hibernate.exception.ConstraintViolationException.ConstraintKind

private fun Throwable.causes(): Sequence<Throwable> =
    generateSequence(this) { it.cause }

fun Throwable.isUniqueViolation(): Boolean =
    causes().any {
        it is ConstraintViolationException && it.kind == ConstraintKind.UNIQUE
    }

fun Throwable.isUniqueViolation(constraintName: String): Boolean {
    return causes().any {
        it is ConstraintViolationException
                && it.kind == ConstraintKind.UNIQUE
                && it.constraintName?.substringAfterLast('.')?.equals(constraintName, ignoreCase = true) == true
    }
}

fun Throwable.isForeignKeyViolation(): Boolean =
    causes().any {
        it is ConstraintViolationException
                && (it.kind == ConstraintKind.FOREIGN_KEY || it.sqlState == "23001")
    } // Postgres 删除外键违反 ON DELETE RESTRICT 时，返回的状态码23001没被映射成ConstraintKind.FOREIGN_KEY，因此需要留这个状态码的判断
