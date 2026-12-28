package com.mse.expensesplit

import com.mse.expensesplit.data.Expense
import com.mse.expensesplit.data.GroupStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Category support is not on the production expense model yet.
 * These tests call it reflectively so they compile, then fail while the behavior is missing.
 */
class ExpenseCategoryTest {

    @Test
    fun newExpense_hasValidCategory() {
        val expense = Expense(
            title = "Taxi",
            amount = 90_000L,
            paidById = "sara",
            participantIds = listOf("sara", "ali", "nima")
        )

        val category = readCategory(expense)
        val valid = listOf("Food", "Transportation", "Shopping", "Other").mapNotNull { categoryNamed(it) }

        assertNotNull("A newly created expense should have a valid category", category)
        assertTrue(
            "Category should be Food, Transportation, Shopping, or Other",
            valid.isNotEmpty() && category in valid
        )
    }

    @Test
    fun storedExpense_keepsSelectedCategory() {
        val food = categoryNamed("Food")
        assertNotNull("ExpenseCategory.Food should be a valid category", food)

        val group = GroupStore.createGroup("Trip")
        val expense = expenseWithCategory(
            title = "Dinner",
            amount = 60_000L,
            paidById = "ali",
            participantIds = listOf("sara", "ali", "nima"),
            category = food!!
        )
        assertNotNull("An expense should accept a selected category", expense)

        GroupStore.addExpense(group.id, expense!!)
        val stored = GroupStore.groupById(group.id)!!.expenses.single { it.id == expense.id }

        assertEquals("The selected category should be preserved", food, readCategory(stored))
    }

    @Test
    fun filterByCategory_returnsOnlyThatCategory() {
        val food = categoryNamed("Food")
        val transportation = categoryNamed("Transportation")
        assertNotNull("ExpenseCategory.Food should be a valid category", food)
        assertNotNull("ExpenseCategory.Transportation should be a valid category", transportation)

        val group = GroupStore.createGroup("Weekend")
        val dinner = expenseWithCategory(
            title = "Dinner",
            amount = 60_000L,
            paidById = "ali",
            participantIds = listOf("ali"),
            category = food!!
        )
        val taxi = expenseWithCategory(
            title = "Taxi",
            amount = 90_000L,
            paidById = "sara",
            participantIds = listOf("sara"),
            category = transportation!!
        )
        assertNotNull(dinner)
        assertNotNull(taxi)
        GroupStore.addExpense(group.id, dinner!!)
        GroupStore.addExpense(group.id, taxi!!)

        val filtered = expensesByCategory(group.id, food)

        assertNotNull("Filtering expenses by category should be supported", filtered)
        assertEquals(listOf(dinner.id), filtered!!.map { it.id })
        assertTrue(
            "Expenses belonging to other categories must not appear",
            filtered.none { it.id == taxi.id || readCategory(it) != food }
        )
    }

    private fun categoryNamed(name: String): Any? {
        val type = runCatching {
            Class.forName("com.mse.expensesplit.data.ExpenseCategory")
        }.getOrNull() ?: return null
        return type.enumConstants?.firstOrNull { (it as Enum<*>).name == name }
    }

    private fun readCategory(expense: Expense): Any? {
        val getter = expense.javaClass.methods.firstOrNull {
            it.name == "getCategory" && it.parameterCount == 0
        }
        if (getter != null) return getter.invoke(expense)
        val field = expense.javaClass.declaredFields.firstOrNull { it.name == "category" } ?: return null
        field.isAccessible = true
        return field.get(expense)
    }

    private fun expenseWithCategory(
        title: String,
        amount: Long,
        paidById: String,
        participantIds: List<String>,
        category: Any
    ): Expense? {
        val marker = "kotlin.jvm.internal.DefaultConstructorMarker"
        val constructor = Expense::class.java.declaredConstructors.firstOrNull { candidate ->
            candidate.parameterTypes.none { it.name == marker } &&
                candidate.parameterTypes.any { it.isAssignableFrom(category.javaClass) }
        } ?: return null
        constructor.isAccessible = true
        val strings = ArrayDeque(listOf(java.util.UUID.randomUUID().toString(), title, paidById))
        val args = constructor.parameterTypes.map { type ->
            when {
                type.isAssignableFrom(category.javaClass) -> category
                type == java.lang.Long.TYPE || type == java.lang.Long::class.java -> amount
                java.util.List::class.java.isAssignableFrom(type) -> participantIds
                type == String::class.java -> strings.removeFirstOrNull() ?: return null
                else -> return null
            }
        }.toTypedArray()
        return constructor.newInstance(*args) as Expense
    }

    private fun expensesByCategory(groupId: String, category: Any): List<Expense>? {
        val method = GroupStore::class.java.methods.firstOrNull {
            it.name == "expensesByCategory" && it.parameterCount == 2
        } ?: return null
        val result = method.invoke(GroupStore, groupId, category) ?: return emptyList()
        return (result as List<*>).filterIsInstance<Expense>()
    }
}
