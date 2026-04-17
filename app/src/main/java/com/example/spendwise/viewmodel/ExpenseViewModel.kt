package com.example.spendwise.viewmodel

import android.app.Application
import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.lifecycle.*
import com.example.spendwise.data.local.Expense
import com.example.spendwise.data.local.ExpenseDatabase
import com.example.spendwise.data.repository.ExpenseRepository
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar

class ExpenseViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = ExpenseDatabase.getDatabase(application).expenseDao()
    private val repository = ExpenseRepository(dao)

    val expenses = repository.allExpenses.asLiveData()
    val total = repository.totalExpense.asLiveData()

    // Learning System Data
    val categoryKeywords = mutableMapOf(
        "🍔 Food" to mutableListOf("food","zomato","swiggy","cafe","hotel","biryani","coffee","tea"),
        "⛽ Fuel" to mutableListOf("fuel","petrol","diesel","gas"),
        "🎬 Movies" to mutableListOf("movie","pvr","theatre","picture"),
        "🎉 Party" to mutableListOf("party","club"),
        "🛍️ Shopping" to mutableListOf("shopping","amazon","flipkart","fruits","vegetables"),
        "🚕 Travel" to mutableListOf("uber","ola","rapido","bus","train"),
        "💡 Bills" to mutableListOf("bill","electricity","wifi","water","lpg"),
        "🏥 Health" to mutableListOf("hospital","doctor","tablet","syrup")
    )

    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(application) { }
    }

    fun speak(message: String) {
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, null)
    }

    fun getExpensesByMonth(month: Int, year: Int): List<Expense> {
        return expenses.value?.filter {
            val cal = Calendar.getInstance().apply { timeInMillis = it.date }
            cal.get(Calendar.MONTH) == month && cal.get(Calendar.YEAR) == year
        } ?: emptyList()
    }

    fun getMonthlyTotal(month: Int, year: Int): Double {
        return getExpensesByMonth(month, year).sumOf { it.amount }
    }

    fun addExpense(
        title: String,
        amount: Double,
        category: String,
        date: Long,
        loanAmount: Double? = null,
        interestRate: Double? = null,
        duration: Int? = null,
        loanStartDate: Long? = null
    ) {
        viewModelScope.launch {
            repository.insert(
                Expense(
                    title = title,
                    amount = amount,
                    category = category,
                    date = date,
                    loanAmount = loanAmount,
                    interestRate = interestRate,
                    duration = duration,
                    loanStartDate = loanStartDate
                )
            )
        }
    }

    fun updateExpense(expense: Expense) {
        viewModelScope.launch { repository.update(expense) }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch { repository.delete(expense) }
    }

    // Voice Logic
    fun extractAmount(text: String): Double {
        val regex = Regex("\\d+")
        return regex.find(text)?.value?.toDoubleOrNull() ?: 0.0
    }

    fun detectCategory(text: String): String? {
        val lower = text.lowercase()
        for ((category, keywords) in categoryKeywords) {
            if (keywords.any { lower.contains(it) }) return category
        }
        return null
    }

    fun learnKeyword(text: String, category: String) {
        val words = text.lowercase().split(" ")
        val cleanWords = words.filter { it.length > 3 }
        categoryKeywords[category]?.let { keywords ->
            cleanWords.forEach { if (!keywords.contains(it)) keywords.add(it) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        tts?.stop()
        tts?.shutdown()
    }
}