package com.mse.expensesplit.data

import java.time.Clock
import java.time.Instant

enum class ShareStatus {
    UNPAID,
    PAID,
    OVERDUE
}

/**
 * One member's portion of an expense. The payer has no share: they already paid.
 * [paid] is stored; OVERDUE is derived from it and the deadline.
 */
data class ExpenseShare(
    val expenseId: String,
    val memberId: String,
    val amount: Long,
    val paid: Boolean = false
)

data class TrackedExpense(
    val expense: Expense,
    val dueAt: Instant,
    val shares: List<ExpenseShare>
)

fun shareStatus(share: ExpenseShare, dueAt: Instant, clock: Clock): ShareStatus = when {
    share.paid -> ShareStatus.PAID
    !clock.instant().isBefore(dueAt) -> ShareStatus.OVERDUE
    else -> ShareStatus.UNPAID
}

fun splitShares(expense: Expense): List<ExpenseShare> {
    val debtors = expense.participantIds.filter { it != expense.paidById }
    if (debtors.isEmpty()) return emptyList()
    val base = expense.amount / expense.participantIds.size
    var remainder = expense.amount % expense.participantIds.size
    val amounts = expense.participantIds.associateWith {
        val share = base + if (remainder > 0) {
            remainder -= 1
            1L
        } else {
            0L
        }
        share
    }
    return debtors.map { memberId ->
        ExpenseShare(expenseId = expense.id, memberId = memberId, amount = amounts.getValue(memberId))
    }
}
