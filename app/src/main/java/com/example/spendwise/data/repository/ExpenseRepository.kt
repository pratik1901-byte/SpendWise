package com.example.spendwise.data.repository

import com.example.spendwise.data.local.Expense
import com.example.spendwise.data.local.ExpenseDao

class ExpenseRepository(private val dao: ExpenseDao) {

    val allExpenses = dao.getAllExpenses()
    val totalExpense = dao.getTotalExpense()

    suspend fun insert(expense: Expense) {
        dao.insertExpense(expense)
    }

    suspend fun update(expense: Expense) {
        dao.updateExpense(expense)
    }

    suspend fun delete(expense: Expense) {
        dao.deleteExpense(expense)
    }
}