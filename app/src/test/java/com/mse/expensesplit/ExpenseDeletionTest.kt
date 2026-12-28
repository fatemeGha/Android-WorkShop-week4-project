package com.mse.expensesplit

import com.mse.expensesplit.data.Expense
import com.mse.expensesplit.data.ExpenseCategory
import com.mse.expensesplit.data.Group
import com.mse.expensesplit.data.GroupStore
import com.mse.expensesplit.data.Member
import com.mse.expensesplit.data.SettlementCalculator
import com.mse.expensesplit.data.Transfer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseDeletionTest {

    private val sara = Member(id = "sara", name = "Sara")
    private val ali = Member(id = "ali", name = "Ali")
    private val nima = Member(id = "nima", name = "Nima")

    @Test
    fun deletingAnExpense_removesItFromTheGroup() {
        val group = groupWith(taxi(), dinner())

        GroupStore.removeExpense(group.id, dinner().id)

        val remaining = stored(group.id).expenses
        assertEquals(listOf(taxi().id), remaining.map { it.id })
        assertFalse(remaining.any { it.id == dinner().id })
    }

    @Test
    fun deletingAnExpense_updatesTheTotal() {
        val group = groupWith(taxi(), dinner())

        GroupStore.removeExpense(group.id, dinner().id)

        assertEquals(90_000L, stored(group.id).expenses.sumOf { it.amount })
    }

    @Test
    fun deletingAnExpense_updatesBalancesAndTransfers() {
        val group = groupWith(taxi(), dinner())

        GroupStore.removeExpense(group.id, dinner().id)

        val expenses = stored(group.id).expenses
        val balances = SettlementCalculator.calculateBalances(members(), expenses)
        val transfers = SettlementCalculator.calculateTransfers(members(), expenses)

        assertEquals(60_000L, balances.first { it.member.id == sara.id }.net)
        assertEquals(-30_000L, balances.first { it.member.id == ali.id }.net)
        assertEquals(-30_000L, balances.first { it.member.id == nima.id }.net)
        assertEquals(
            listOf(
                Transfer(ali.id, sara.id, 30_000L),
                Transfer(nima.id, sara.id, 30_000L)
            ),
            transfers
        )
        assertTrue(
            "Deleting an expense should update the calculated settlement",
            balances.sumOf { it.net } == 90_000L && transfers.sumOf { it.amount } == 90_000L
        )
    }

    @Test
    fun deletingAMissingExpense_leavesTheGroupUnchanged() {
        val group = groupWith(taxi(), dinner())
        val before = stored(group.id)

        GroupStore.removeExpense(group.id, "missing-expense")
        GroupStore.removeExpense("missing-group", taxi().id)

        val after = stored(group.id)
        assertEquals(before.members, after.members)
        assertEquals(before.expenses, after.expenses)
        assertEquals(150_000L, after.expenses.sumOf { it.amount })
        assertTrue(after.expenses.map { it.id }.containsAll(listOf(taxi().id, dinner().id)))
    }

    private fun members() = listOf(sara, ali, nima)

    private fun taxi() = Expense(
        id = "taxi",
        title = "Taxi",
        amount = 90_000L,
        paidById = sara.id,
        participantIds = members().map { it.id },
        category = ExpenseCategory.Transportation
    )

    private fun dinner() = Expense(
        id = "dinner",
        title = "Dinner",
        amount = 60_000L,
        paidById = ali.id,
        participantIds = members().map { it.id },
        category = ExpenseCategory.Food
    )

    private fun groupWith(vararg expenses: Expense): Group {
        val group = GroupStore.createGroup("Trip")
        members().forEach { GroupStore.addMember(group.id, it.name) }
        expenses.forEach { GroupStore.addExpense(group.id, it) }
        return group
    }

    private fun stored(groupId: String): Group = GroupStore.groupById(groupId)!!
}
