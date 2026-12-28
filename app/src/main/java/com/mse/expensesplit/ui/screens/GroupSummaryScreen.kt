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
import com.mse.expensesplit.data.ExpenseCategory
import com.mse.expensesplit.data.Group
import com.mse.expensesplit.data.GroupStore
import com.mse.expensesplit.data.SettlementCalculator
import com.mse.expensesplit.data.expenseCategoryOptions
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
                        }
                        Text(
                            formatTomans(expense.amount),
                            style = MaterialTheme.typography.bodyMedium,
                            color = OnSecondaryContainer
                        )
                    }
                }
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

private fun formatTomans(amount: Long): String = String.format(Locale.US, "%,d tomans", amount)
