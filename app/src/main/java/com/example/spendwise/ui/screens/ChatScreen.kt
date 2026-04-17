package com.example.spendwise.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.spendwise.data.local.Expense
import com.example.spendwise.viewmodel.ExpenseViewModel
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(viewModel: ExpenseViewModel, onBack: () -> Unit) {
    var input by remember { mutableStateOf("") }
    var messages by remember { mutableStateOf(listOf("Bot: Hello! How can I help you with your expenses today?")) }
    val context = LocalContext.current
    
    val allExpenses by viewModel.expenses.observeAsState(emptyList())
    
    val currentYear = Calendar.getInstance().get(Calendar.YEAR)
    val yearlyExpenses = remember(allExpenses) {
        allExpenses.filter {
            val cal = Calendar.getInstance().apply { timeInMillis = it.date }
            cal.get(Calendar.YEAR) == currentYear
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val results = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spokenText = results?.get(0) ?: ""
            input = spokenText
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("SpendWise AI Chat", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp)
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                reverseLayout = true
            ) {
                items(messages.reversed()) { message ->
                    val isUser = message.startsWith("You:")
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
                    ) {
                        Surface(
                            color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text(
                                text = message,
                                modifier = Modifier.padding(12.dp),
                                color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    }
                    speechLauncher.launch(intent)
                }) {
                    Icon(Icons.Default.Mic, contentDescription = "Voice Input")
                }

                TextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Ask about expenses...") },
                    maxLines = 3
                )

                IconButton(onClick = {
                    if (input.isNotBlank()) {
                        val response = processQuery(input, yearlyExpenses)
                        messages = messages + "You: $input" + "Bot: $response"
                        input = ""
                    }
                }) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                }
            }
        }
    }
}

val monthMap = mapOf(
    "january" to 0, "february" to 1, "march" to 2,
    "april" to 3, "may" to 4, "june" to 5,
    "july" to 6, "august" to 7, "september" to 8,
    "october" to 9, "november" to 10, "december" to 11
)

fun processQuery(query: String, expenses: List<Expense>): String {
    if (expenses.isEmpty()) return "No data available"

    val lower = query.lowercase()

    // 🔹 TOTAL YEAR
    if (lower.contains("total")) {
        val total = expenses.sumOf { it.amount }
        return "Your total spending this year is ₹$total"
    }

    // 🔹 MOST CATEGORY
    if (lower.contains("most")) {
        val max = expenses.groupBy { it.category }
            .mapValues { it.value.sumOf { e -> e.amount } }
            .maxByOrNull { it.value }

        return "You spent the most on ${max?.key} (₹${max?.value})"
    }

    // 🔹 MONTH SPECIFIC
    for ((monthName, monthIndex) in monthMap) {
        if (lower.contains(monthName)) {
            val monthExpenses = expenses.filter {
                val c = Calendar.getInstance().apply { timeInMillis = it.date }
                c.get(Calendar.MONTH) == monthIndex
            }
            val total = monthExpenses.sumOf { it.amount }
            return "You spent ₹$total in ${monthName.replaceFirstChar { it.uppercase() }}"
        }
    }

    // 🔹 CATEGORY SPECIFIC
    val categoryMatch = expenses.map { it.category }.distinct()
        .firstOrNull { lower.contains(it.lowercase().split(" ").last()) }

    if (categoryMatch != null) {
        val total = expenses
            .filter { it.category == categoryMatch }
            .sumOf { it.amount }
        return "You spent ₹$total on $categoryMatch"
    }

    // 🔹 HIGHEST MONTH
    if (lower.contains("month") && lower.contains("most")) {
        val monthTotals = expenses.groupBy {
            val c = Calendar.getInstance().apply { timeInMillis = it.date }
            c.get(Calendar.MONTH)
        }.mapValues { it.value.sumOf { e -> e.amount } }

        val max = monthTotals.maxByOrNull { it.value }
        val monthName = monthMap.entries.firstOrNull { it.value == max?.key }?.key
        return "You spent the most in ${monthName?.replaceFirstChar { it.uppercase() }}"
    }

    // 🔹 AVERAGE
    if (lower.contains("average")) {
        val avg = expenses.sumOf { it.amount } / 12
        return "Your average monthly spending is ₹$avg"
    }

    return "Try asking: total, most spending, or month-wise analysis"
}
