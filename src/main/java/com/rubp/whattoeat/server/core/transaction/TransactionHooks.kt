package com.rubp.whattoeat.server.core.transaction

import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager

fun onTransactionCommitted(action: () -> Unit) {
    check(TransactionSynchronizationManager.isSynchronizationActive()) {
        "onTransactionCommitted requires an active transaction"
    }
    TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
        override fun afterCommit() = action()
    })
}

fun onTransactionRolledBack(action: () -> Unit) {
    check(TransactionSynchronizationManager.isSynchronizationActive()) {
        "onTransactionRolledBack requires an active transaction"
    }
    TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
        override fun afterCompletion(status: Int) {
            if (status == TransactionSynchronization.STATUS_ROLLED_BACK) {
                action()
            }
        }
    })
}
