package com.mse.expensesplit

import com.mse.expensesplit.data.Expense
import com.mse.expensesplit.data.ExpenseCategory
import com.mse.expensesplit.data.GroupStore
import com.mse.expensesplit.data.Member
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * Payment tracking is not in the production model yet.
 * Shares, due dates, and statuses are reached reflectively so these tests compile,
 * then fail while the behavior is missing.
 *
 * Expected model, kept beside [Expense] because settlement transfers are calculated
 * and not stored:
 * - GroupStore.recordExpense(groupId, expense, dueAt)
 * - GroupStore.sharesOf(groupId, expenseId) -> share records with memberId and amount
 * - GroupStore.markSharePaid(groupId, expenseId, memberId)
 * - GroupStore.shareStatus(groupId, expenseId, memberId, clock) -> UNPAID, PAID, or OVERDUE
 * - GroupStore.outstandingDebt(groupId, expenseId, clock) -> sum of non-paid debtor shares
 */
class PaymentTrackingTest {

    private val sara = Member(id = "sara", name = "Sara")
    private val ali = Member(id = "ali", name = "Ali")
    private val nima = Member(id = "nima", name = "Nima")
    private val dueAt: Instant = Instant.parse("2026-06-01T18:00:00Z")
    private val beforeDue: Clock = Clock.fixed(Instant.parse("2026-06-01T12:00:00Z"), ZoneOffset.UTC)
    private val afterDue: Clock = Clock.fixed(Instant.parse("2026-06-02T12:00:00Z"), ZoneOffset.UTC)

    @Test
    fun eachShare_hasItsOwnPaymentStatus() {
        val groupId = savedTaxi()
        val shares = sharesOf(groupId, taxi().id)

        assertNotNull("Each participant needs an independent share", shares)
        assertEquals(listOf(ali.id, nima.id), shares!!.map { it.memberId })
        assertTrue(shares.all { it.amount == 30_000L })
        assertEquals("UNPAID", status(groupId, ali.id, beforeDue))
        assertEquals("UNPAID", status(groupId, nima.id, beforeDue))
    }

    @Test
    fun share_canBeMarkedPaidAndOtherwiseStaysUnpaid() {
        val groupId = savedTaxi()

        val marked = markPaid(groupId, ali.id)

        assertTrue("A share must be markable as paid", marked)
        assertEquals("PAID", status(groupId, ali.id, beforeDue))
        assertEquals("UNPAID", status(groupId, nima.id, beforeDue))
    }

    @Test
    fun unpaidSharePastDeadline_isOverdue() {
        val groupId = savedTaxi()

        assertEquals("UNPAID", status(groupId, nima.id, beforeDue))
        assertEquals("OVERDUE", status(groupId, nima.id, afterDue))
    }

    @Test
    fun paidShare_isExcludedFromOutstandingDebt() {
        val groupId = savedTaxi()

        assertEquals(60_000L, outstanding(groupId, beforeDue))
        assertTrue(markPaid(groupId, ali.id))
        assertEquals(30_000L, outstanding(groupId, beforeDue))
        assertEquals(30_000L, outstanding(groupId, afterDue))
    }

    @Test
    fun payingOneShare_leavesTheOtherShareUnchanged() {
        val groupId = savedTaxi()

        assertTrue(markPaid(groupId, ali.id))

        assertEquals("PAID", status(groupId, ali.id, afterDue))
        assertEquals("OVERDUE", status(groupId, nima.id, afterDue))
        assertEquals(30_000L, shareAmount(groupId, nima.id))
    }

    @Test
    fun expenseRequiresADueDateAndTime() {
        val groupId = savedTaxi()
        val stored = GroupStore.groupById(groupId)!!.expenses.single()

        assertEquals(dueAt, readDue(stored))
    }

    @Test
    fun dueDateAndPaymentStatus_surviveRetrieval() {
        val groupId = savedTaxi()
        assertTrue(markPaid(groupId, ali.id))

        val stored = GroupStore.groupById(groupId)!!.expenses.single()

        assertEquals(dueAt, readDue(stored))
        assertEquals("PAID", status(groupId, ali.id, beforeDue))
        assertEquals("UNPAID", status(groupId, nima.id, beforeDue))
    }

    @Test
    fun paymentStatus_followsTheInjectedClock() {
        val groupId = savedTaxi()

        assertEquals("UNPAID", status(groupId, nima.id, beforeDue))
        assertEquals("OVERDUE", status(groupId, nima.id, afterDue))
        assertTrue(markPaid(groupId, nima.id))
        assertEquals("PAID", status(groupId, nima.id, afterDue))
    }

    private fun savedTaxi(): String {
        val group = GroupStore.createGroup("Trip")
        listOf(sara, ali, nima).forEach { GroupStore.addMember(group.id, it.name) }
        val recorded = recordExpense(group.id, taxi(), dueAt)
        assertTrue("Recording an expense requires a due date and time", recorded)
        return group.id
    }

    private fun taxi() = Expense(
        id = "taxi",
        title = "Taxi",
        amount = 90_000L,
        paidById = sara.id,
        participantIds = listOf(sara.id, ali.id, nima.id),
        category = ExpenseCategory.Transportation
    )

    private fun recordExpense(groupId: String, expense: Expense, dueAt: Instant): Boolean {
        val method = GroupStore::class.java.methods.firstOrNull {
            it.name == "recordExpense" && it.parameterCount == 3
        } ?: return false
        method.invoke(GroupStore, groupId, expense, dueAt)
        return true
    }

    private data class ShareView(val memberId: String, val amount: Long)

    private fun sharesOf(groupId: String, expenseId: String): List<ShareView>? {
        val method = GroupStore::class.java.methods.firstOrNull {
            it.name == "sharesOf" && it.parameterCount == 2
        } ?: return null
        val result = method.invoke(GroupStore, groupId, expenseId) as? List<*> ?: return null
        return result.map { share ->
            ShareView(
                memberId = readString(share, "memberId") ?: return null,
                amount = readLong(share, "amount") ?: return null
            )
        }
    }

    private fun markPaid(groupId: String, memberId: String): Boolean {
        val method = GroupStore::class.java.methods.firstOrNull {
            it.name == "markSharePaid" && it.parameterCount == 3
        } ?: return false
        method.invoke(GroupStore, groupId, taxi().id, memberId)
        return true
    }

    private fun status(groupId: String, memberId: String, clock: Clock): String? {
        val method = GroupStore::class.java.methods.firstOrNull {
            it.name == "shareStatus" && it.parameterCount == 4
        } ?: return null
        val value = method.invoke(GroupStore, groupId, taxi().id, memberId, clock) ?: return null
        return if (value is Enum<*>) value.name else value.toString()
    }

    private fun outstanding(groupId: String, clock: Clock): Long? {
        val method = GroupStore::class.java.methods.firstOrNull {
            it.name == "outstandingDebt" && it.parameterCount == 3
        } ?: return null
        return method.invoke(GroupStore, groupId, taxi().id, clock) as? Long
    }

    private fun shareAmount(groupId: String, memberId: String): Long? =
        sharesOf(groupId, taxi().id)?.firstOrNull { it.memberId == memberId }?.amount

    private fun readDue(expense: Expense): Instant? {
        val value = readProperty(expense, "dueAt") ?: return null
        return value as? Instant
    }

    private fun readString(target: Any?, name: String): String? = readProperty(target, name) as? String

    private fun readLong(target: Any?, name: String): Long? = readProperty(target, name) as? Long

    private fun readProperty(target: Any?, name: String): Any? {
        if (target == null) return null
        val getter = target.javaClass.methods.firstOrNull {
            it.name.equals("get${name.replaceFirstChar { char -> char.uppercase() }}", ignoreCase = false) &&
                it.parameterCount == 0
        }
        if (getter != null) return getter.invoke(target)
        val field = target.javaClass.declaredFields.firstOrNull { it.name == name } ?: return null
        field.isAccessible = true
        return field.get(target)
    }
}
