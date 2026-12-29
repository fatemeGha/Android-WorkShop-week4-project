package com.mse.expensesplit.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.ui.window.Dialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import com.mse.expensesplit.data.Expense
import com.mse.expensesplit.data.ExpenseCategory
import com.mse.expensesplit.data.Group
import com.mse.expensesplit.data.GroupStore
import com.mse.expensesplit.data.Member
import com.mse.expensesplit.data.expenseCategoryOptions
import com.mse.expensesplit.ui.components.NumberInput
import com.mse.expensesplit.ui.components.PrimaryButton
import com.mse.expensesplit.ui.components.SecondaryButton
import com.mse.expensesplit.ui.components.SelectInput
import com.mse.expensesplit.ui.components.TextInput
import com.mse.expensesplit.ui.theme.Dimens
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Field errors of the expense form. A null field means that field is valid.
 */
data class ExpenseFormErrors(
    val title: String? = null,
    val amount: String? = null,
    val payer: String? = null,
    val participants: String? = null,
    val due: String? = null
) {
    val isValid: Boolean
        get() = title == null && amount == null && payer == null && participants == null && due == null
}

/**
 * Week 3 validation rules: a title, a positive whole-toman amount that fits
 * in a Long, a payer from the group, and at least one participant from the group.
 */
fun validateExpenseForm(
    title: String,
    amountText: String,
    payerId: String?,
    participantIds: Set<String>,
    members: List<Member>,
    dueText: String = "set"
): ExpenseFormErrors {
    val memberIds = members.map { it.id }.toSet()
    val amount = amountText.toLongOrNull()
    return ExpenseFormErrors(
        title = if (title.isBlank()) "Enter a title." else null,
        amount = when {
            amountText.isBlank() -> "Enter an amount."
            amount == null -> "Enter a whole number of tomans."
            amount <= 0 -> "The amount must be more than zero."
            else -> null
        },
        payer = if (payerId == null || payerId !in memberIds) "Choose who paid." else null,
        participants = if (participantIds.none { it in memberIds }) "Choose at least one participant." else null,
        due = if (dueText.isBlank()) "Choose a payment date and time." else null
    )
}

/**
 * One open group: its members, the Add Expense form, and a way to open the group's receipt. Opened from a group row on Home.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupScreen(
    groupId: String,
    onOpenReceipt: () -> Unit
) {
    val group = GroupStore.groupById(groupId)

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(group?.name ?: "Group") })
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(Dimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.spacingMd)
            ) {
                MembersSection(group)
                HorizontalDivider()
                ExpenseForm(group)
                SecondaryButton(
                    text = "View receipt",
                    onClick = onOpenReceipt,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("viewReceipt")
                )
            }
        }
    }
}

@Composable
private fun MembersSection(group: Group) {
    var name by rememberSaveable(group.id) { mutableStateOf("") }
    var nameError by rememberSaveable(group.id) { mutableStateOf<String?>(null) }

    Text("Members", style = MaterialTheme.typography.titleMedium)
    if (group.members.isEmpty()) {
        Text("No members yet. Add people before recording an expense.", style = MaterialTheme.typography.bodyMedium)
    } else {
        Text(
            group.members.joinToString("، ") { it.name },
            modifier = Modifier.testTag("memberList"),
            style = MaterialTheme.typography.bodyLarge
        )
    }
    TextInput(
        label = "Member name",
        value = name,
        onValueChange = { name = it; nameError = null },
        modifier = Modifier.testTag("memberName")
    )
    FieldError(nameError, "memberNameError")
    SecondaryButton(
        text = "Add member",
        onClick = {
            val trimmed = name.trim()
            nameError = when {
                trimmed.isEmpty() -> "Enter a name."
                group.members.any { it.name.equals(trimmed, ignoreCase = true) } -> "This name is already in the group."
                else -> null
            }
            if (nameError == null) {
                GroupStore.addMember(group.id, trimmed)
                name = ""
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("addMember")
    )
}

@Composable
private fun ExpenseForm(group: Group) {
    var title by rememberSaveable(group.id) { mutableStateOf("") }
    var amountText by rememberSaveable(group.id) { mutableStateOf("") }
    var payerId by rememberSaveable(group.id) { mutableStateOf<String?>(null) }
    var participantIds by remember(group.id) { mutableStateOf(setOf<String>()) }
    var category by rememberSaveable(group.id) { mutableStateOf(ExpenseCategory.Other.name) }
    var dueMillis by rememberSaveable(group.id) { mutableStateOf<Long?>(null) }
    var showDatePicker by rememberSaveable(group.id) { mutableStateOf(false) }
    var showTimePicker by rememberSaveable(group.id) { mutableStateOf(false) }
    var errors by remember(group.id) { mutableStateOf(ExpenseFormErrors()) }
    val dueText = dueMillis?.let { formatDue(Instant.ofEpochMilli(it)) }.orEmpty()

    Text("Add expense", style = MaterialTheme.typography.titleMedium)
    TextInput(
        label = "Title",
        value = title,
        onValueChange = { title = it; errors = errors.copy(title = null) },
        modifier = Modifier.testTag("expenseTitle")
    )
    FieldError(errors.title, "titleError")

    NumberInput(
        label = "Amount (tomans)",
        value = amountText,
        onValueChange = { amountText = it; errors = errors.copy(amount = null) },
        modifier = Modifier.testTag("expenseAmount")
    )
    FieldError(errors.amount, "amountError")

    SelectInput(
        label = "Paid by",
        options = group.members.map { it.name },
        selectedOption = group.members.firstOrNull { it.id == payerId }?.name,
        onOptionSelected = { selected ->
            payerId = group.members.firstOrNull { it.name == selected }?.id
            errors = errors.copy(payer = null)
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payer")
    )
    FieldError(errors.payer, "payerError")

    SelectInput(
        label = "Category",
        options = expenseCategoryOptions.map { it.name },
        selectedOption = category,
        onOptionSelected = { category = it },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("expenseCategory")
    )

    SecondaryButton(
        text = if (dueText.isBlank()) "Choose payment date and time" else dueText,
        onClick = { showDatePicker = true },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("expenseDue")
    )
    if (dueText.isNotBlank()) {
        Text(
            "Due $dueText",
            modifier = Modifier.testTag("selectedDue"),
            style = MaterialTheme.typography.bodyMedium
        )
    }
    FieldError(errors.due, "dueError")
    if (showDatePicker) {
        DueDatePicker(
            onDateSelected = { selected ->
                dueMillis = selected
                showDatePicker = false
                showTimePicker = true
                errors = errors.copy(due = null)
            },
            onDismiss = { showDatePicker = false }
        )
    }
    if (showTimePicker && dueMillis != null) {
        DueTimePicker(
            initial = Instant.ofEpochMilli(dueMillis!!),
            onTimeSelected = { selected ->
                dueMillis = selected.toEpochMilli()
                showTimePicker = false
                errors = errors.copy(due = null)
            },
            onDismiss = { showTimePicker = false }
        )
    }

    Text("Shared by", style = MaterialTheme.typography.bodyLarge)
    group.members.forEach { member ->
        val checked = member.id in participantIds
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = checked,
                    role = Role.Checkbox,
                    onValueChange = { isChecked ->
                        participantIds = if (isChecked) participantIds + member.id else participantIds - member.id
                        errors = errors.copy(participants = null)
                    }
                )
                .testTag("participant_${member.name}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = checked, onCheckedChange = null)
            Text(member.name, style = MaterialTheme.typography.bodyLarge)
        }
    }
    FieldError(errors.participants, "participantsError")

    PrimaryButton(
        text = "Save expense",
        onClick = {
            val dueAt = dueMillis?.let(Instant::ofEpochMilli)
            val result = validateExpenseForm(
                title, amountText, payerId, participantIds, group.members,
                dueText = if (dueAt == null) "" else dueText
            )
            errors = result
            if (result.isValid) {
                GroupStore.recordExpense(
                    group.id,
                    Expense(
                        title = title.trim(),
                        amount = amountText.toLong(),
                        paidById = payerId!!,
                        participantIds = group.members.map { it.id }.filter { it in participantIds },
                        category = ExpenseCategory.valueOf(category)
                    ),
                    dueAt!!
                )
                title = ""
                amountText = ""
                payerId = null
                participantIds = emptySet()
                category = ExpenseCategory.Other.name
                dueMillis = null
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saveExpense")
    )
}

private val dueFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

private fun formatDue(instant: Instant): String =
    instant.atZone(ZoneId.systemDefault()).format(dueFormatter)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DueDatePicker(
    onDateSelected: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val state = rememberDatePickerState()
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { state.selectedDateMillis?.let(onDateSelected) },
                enabled = state.selectedDateMillis != null,
                modifier = Modifier.testTag("confirmDueDate")
            ) { Text("Next") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        DatePicker(state = state, modifier = Modifier.testTag("dueDatePicker"))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DueTimePicker(
    initial: Instant,
    onTimeSelected: (Instant) -> Unit,
    onDismiss: () -> Unit
) {
    val zone = ZoneId.systemDefault()
    val selectedDate = initial.atZone(zone).toLocalDate()
    val state = rememberTimePickerState(initialHour = 18, initialMinute = 0, is24Hour = true)
    Dialog(onDismissRequest = onDismiss) {
        androidx.compose.material3.Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Column(
                modifier = Modifier.padding(Dimens.spacingLg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Dimens.spacingMd)
            ) {
                Text("Payment time", style = MaterialTheme.typography.titleMedium)
                TimePicker(state = state, modifier = Modifier.testTag("dueTimePicker"))
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spacingSm)) {
                    SecondaryButton(text = "Cancel", onClick = onDismiss, modifier = Modifier.weight(1f))
                    PrimaryButton(
                        text = "Set time",
                        onClick = {
                            val date = LocalDate.of(selectedDate.year, selectedDate.month, selectedDate.dayOfMonth)
                            val time = LocalTime.of(state.hour, state.minute)
                            onTimeSelected(date.atTime(time).atZone(zone).toInstant())
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("confirmDueTime")
                    )
                }
            }
        }
    }
}

@Composable
private fun FieldError(message: String?, tag: String) {
    if (message != null) {
        Text(
            message,
            modifier = Modifier.testTag(tag),
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

