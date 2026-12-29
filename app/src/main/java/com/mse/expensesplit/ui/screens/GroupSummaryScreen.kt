package com.mse.expensesplit.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import com.mse.expensesplit.data.Expense
import com.mse.expensesplit.data.ExpenseCategory
import com.mse.expensesplit.data.Group
import com.mse.expensesplit.data.GroupStore
import com.mse.expensesplit.data.SettlementCalculator
import com.mse.expensesplit.data.expenseCategoryOptions
import java.time.Clock
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.mse.expensesplit.ui.components.PrimaryButton
import com.mse.expensesplit.ui.components.SecondaryButton
import com.mse.expensesplit.ui.components.SelectInput
import com.mse.expensesplit.ui.theme.Dimens
import com.mse.expensesplit.ui.theme.OnPrimaryContainer
import com.mse.expensesplit.ui.theme.OnSecondaryContainer
import com.mse.expensesplit.ui.theme.Primary
import com.mse.expensesplit.ui.theme.PrimaryContainer
import com.mse.expensesplit.ui.theme.SecondaryContainer
import java.util.Locale

/**
 * The group's receipt: recorded expenses, the total, and the transfers that
 * settle every balance. Category filters only change which expenses are listed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupSummaryScreen(
    groupId: String,
    onBack: () -> Unit
) {
    val group = GroupStore.groupById(groupId)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Receipt") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("summaryBack")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (group == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Group not found", style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            ReceiptContent(
                group = group,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(Dimens.ScreenPadding)
            )
        }
    }
}

@Composable
private fun ReceiptContent(group: Group, modifier: Modifier = Modifier) {
    var categoryFilter by rememberSaveable(group.id) { mutableStateOf("All") }
    val filterOptions = listOf("All") + expenseCategoryOptions.map { it.name }
    val visibleExpenses = if (categoryFilter == "All") {
        group.expenses
    } else {
        GroupStore.expensesByCategory(group.id, ExpenseCategory.valueOf(categoryFilter))
    }
    var pendingDelete by rememberSaveable(group.id) { mutableStateOf<String?>(null) }
    val nameOf: (String) -> String = { id -> group.members.firstOrNull { it.id == id }?.name ?: "?" }
    val transfers = SettlementCalculator.calculateTransfers(group.members, group.expenses)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(Dimens.spacingMd)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.CornerRadius),
            color = PrimaryContainer
        ) {
            Column(modifier = Modifier.padding(Dimens.spacingMd)) {
                Text(group.name, style = MaterialTheme.typography.titleMedium, color = OnPrimaryContainer)
                Text("Total spent", style = MaterialTheme.typography.bodyMedium, color = OnPrimaryContainer)
                Text(
                    formatTomans(group.expenses.sumOf { it.amount }),
                    modifier = Modifier.testTag("receiptTotal"),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = OnPrimaryContainer
                )
            }
        }

        Text("Expenses", style = MaterialTheme.typography.titleMedium)
        SelectInput(
            label = "Filter by category",
            options = filterOptions,
            selectedOption = categoryFilter,
            onOptionSelected = { categoryFilter = it },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("categoryFilter")
        )

        if (group.expenses.isEmpty()) {
            Text(
                "No expenses yet.",
                modifier = Modifier.testTag("receiptEmpty"),
                style = MaterialTheme.typography.bodyMedium
            )
        } else if (visibleExpenses.isEmpty()) {
            Text(
                "No expenses in this category.",
                modifier = Modifier.testTag("receiptFilterEmpty"),
                style = MaterialTheme.typography.bodyMedium
            )
        } else {
            visibleExpenses.forEach { expense ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("receiptRow"),
                    shape = RoundedCornerShape(Dimens.CornerRadius),
                    color = SecondaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Dimens.spacingMd),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(expense.title, style = MaterialTheme.typography.titleMedium, color = OnSecondaryContainer)
                            Text(
                                expense.category.name,
                                modifier = Modifier.testTag("expenseCategory_${expense.id}"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnSecondaryContainer
                            )
                            Text(
                                "Paid by ${nameOf(expense.paidById)} · ${expense.participantIds.size} participants",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnSecondaryContainer
                            )
                            expense.dueAt?.let { due ->
                                Text(
                                    "Due ${due.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))}",
                                    modifier = Modifier.testTag("expenseDue_${expense.id}"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = OnSecondaryContainer
                                )
                            }
                            GroupStore.sharesOf(group.id, expense.id).forEach { share ->
                                val status = GroupStore.shareStatus(group.id, expense.id, share.memberId, Clock.systemDefaultZone())
                                Text(
                                    "${nameOf(share.memberId)} owes ${formatTomans(share.amount)} · $status",
                                    modifier = Modifier.testTag("share_${expense.id}_${share.memberId}"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = OnSecondaryContainer
                                )
                                if (status != null && status.name != "PAID") {
                                    SecondaryButton(
                                        text = "Mark ${nameOf(share.memberId)} paid",
                                        onClick = { GroupStore.markSharePaid(group.id, expense.id, share.memberId) },
                                        modifier = Modifier.testTag("markPaid_${expense.id}_${share.memberId}")
                                    )
                                }
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                formatTomans(expense.amount),
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnSecondaryContainer
                            )
                            SecondaryButton(
                                text = "Delete",
                                onClick = { pendingDelete = expense.id },
                                modifier = Modifier.testTag("deleteExpense_${expense.id}")
                            )
                        }
                    }
                }
            }
        }

        pendingDelete?.let { expenseId ->
            val expense = group.expenses.firstOrNull { it.id == expenseId }
            if (expense == null) {
                pendingDelete = null
            } else {
                DeleteExpenseDialog(
                    expense = expense,
                    onConfirm = {
                        GroupStore.removeExpense(group.id, expense.id)
                        pendingDelete = null
                    },
                    onDismiss = { pendingDelete = null }
                )
            }
        }

        Text("Who pays whom", style = MaterialTheme.typography.titleMedium)
        Text("Payments that settle all balances.", style = MaterialTheme.typography.bodyMedium)
        if (transfers.isEmpty()) {
            Text(
                "Everyone is settled. No payments needed.",
                modifier = Modifier.testTag("noTransfers"),
                style = MaterialTheme.typography.bodyMedium
            )
        } else {
            transfers.forEach { transfer ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transferRow"),
                    shape = RoundedCornerShape(Dimens.CornerRadius),
                    color = SecondaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Dimens.spacingMd),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${nameOf(transfer.fromId)} pays ${nameOf(transfer.toId)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = OnSecondaryContainer
                        )
                        Text(
                            formatTomans(transfer.amount),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeleteExpenseDialog(
    expense: Expense,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.CornerRadius),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Column(
                modifier = Modifier.padding(Dimens.spacingLg),
                verticalArrangement = Arrangement.spacedBy(Dimens.spacingMd)
            ) {
                Text("Delete expense?", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Delete ${expense.title}? This cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spacingSm)) {
                    SecondaryButton(
                        text = "Cancel",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                    PrimaryButton(
                        text = "Delete",
                        onClick = onConfirm,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("confirmDeleteExpense")
                    )
                }
            }
        }
    }
}

private fun formatTomans(amount: Long): String = String.format(Locale.US, "%,d tomans", amount)
