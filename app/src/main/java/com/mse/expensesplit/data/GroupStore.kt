package com.mse.expensesplit.data

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList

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

    fun removeExpense(groupId: String, expenseId: String) {
        val group = groupById(groupId) ?: return
        if (group.expenses.none { it.id == expenseId }) return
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
