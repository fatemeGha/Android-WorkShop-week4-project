package com.mse.expensesplit.data

/**
 * What an expense was for. Every expense has one of these, including expenses
 * created before a category was chosen, which use [Other].
 */
enum class ExpenseCategory {
    Food,
    Transportation,
    Shopping,
    Other
}
