package com.mse.expensesplit.data

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import java.time.Clock
import java.time.Instant
import androidx.compose.runtime.mutableStateMapOf

/**
 * A named group of people sharing expenses, e.g. a trip or a flat-share.
 */
data class Group(
    val id: String,
    val name: String,
    val members: List<Member>,
    val expenses: List<Expense>
)

/**
 * In-memory storage for the app. Screens read from it, the expense form
 * writes to it, and the settlement result comes from [SettlementCalculator].
 */
object GroupStore {

    private val groups: SnapshotStateList<Group> = mutableStateListOf()
    private val tracked = mutableStateMapOf<String, TrackedExpense>()

    fun allGroups(): List<Group> = groups

    fun groupById(id: String): Group? = groups.firstOrNull { it.id == id }

    fun createGroup(name: String): Group {
        val group = Group(id = java.util.UUID.randomUUID().toString(), name = name, members = emptyList(), expenses = emptyList())
        groups.add(group)
        return group
    }

    fun addMember(groupId: String, name: String): Member {
        val member = Member(name = name)
        updateGroup(groupId) { it.copy(members = it.members + member) }
        return member
    }

    fun addExpense(groupId: String, expense: Expense) {
        updateGroup(groupId) { it.copy(expenses = it.expenses + expense) }
    }

    fun recordExpense(groupId: String, expense: Expense, dueAt: Instant) {
        val recorded = expense.copy().also { it.dueAt = dueAt }
        tracked[key(groupId, expense.id)] = TrackedExpense(recorded, dueAt, splitShares(recorded))
        updateGroup(groupId) { group ->
            val without = group.expenses.filterNot { it.id == expense.id }
            group.copy(expenses = without + recorded)
        }
    }

    fun sharesOf(groupId: String, expenseId: String): List<ExpenseShare> =
        tracked[key(groupId, expenseId)]?.shares.orEmpty()

    fun markSharePaid(groupId: String, expenseId: String, memberId: String) {
        val current = tracked[key(groupId, expenseId)] ?: return
        tracked[key(groupId, expenseId)] = current.copy(
            shares = current.shares.map { share ->
                if (share.memberId == memberId) share.copy(paid = true) else share
            }
        )
    }

    fun shareStatus(groupId: String, expenseId: String, memberId: String, clock: Clock): ShareStatus? {
        val current = tracked[key(groupId, expenseId)] ?: return null
        val share = current.shares.firstOrNull { it.memberId == memberId } ?: return null
        return shareStatus(share, current.dueAt, clock)
    }

    fun outstandingDebt(groupId: String, expenseId: String, clock: Clock): Long {
        val current = tracked[key(groupId, expenseId)] ?: return 0L
        return current.shares
            .filter { shareStatus(it, current.dueAt, clock) != ShareStatus.PAID }
            .sumOf { it.amount }
    }

    private fun key(groupId: String, expenseId: String) = "$groupId:$expenseId"

    fun removeExpense(groupId: String, expenseId: String) {
        val group = groupById(groupId) ?: return
        if (group.expenses.none { it.id == expenseId }) return
        tracked.remove(key(groupId, expenseId))
        updateGroup(groupId) { it.copy(expenses = it.expenses.filterNot { expense -> expense.id == expenseId }) }
    }

    fun expensesByCategory(groupId: String, category: ExpenseCategory): List<Expense> =
        groupById(groupId)?.expenses.orEmpty().filter { it.category == category }

    private fun updateGroup(groupId: String, transform: (Group) -> Group) {
        val index = groups.indexOfFirst { it.id == groupId }
        if (index >= 0) {
            groups[index] = transform(groups[index])
        }
    }
}
