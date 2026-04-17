package com.example.spendwise.ui.screens

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.spendwise.data.local.Expense
import com.example.spendwise.viewmodel.ExpenseViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.pow

@Composable
fun EmiLoanScreen(
    viewModel: ExpenseViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var loanAmount by remember { mutableStateOf("") }
    var interestRate by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("") } // months
    var startDate by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val allExpenses by viewModel.expenses.observeAsState(emptyList())
    val emiExpenses = remember(allExpenses) {
        allExpenses.filter { it.category == "💳 EMI" }
    }

    var selectedEmiForDetails by remember { mutableStateOf<Expense?>(null) }
    var showDetailsDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }

    fun calculateEmi(P: Double, annualRate: Double, n: Int): Double {
        if (n <= 0) return 0.0
        val r = annualRate / 12 / 100
        return if (r == 0.0) {
            P / n
        } else {
            (P * r * (1 + r).pow(n.toDouble())) / ((1 + r).pow(n.toDouble()) - 1)
        }
    }

    fun getMonthsPassed(start: Long): Int {
        val startCal = Calendar.getInstance().apply { timeInMillis = start }
        val now = Calendar.getInstance()
        val yearDiff = now.get(Calendar.YEAR) - startCal.get(Calendar.YEAR)
        val monthDiff = now.get(Calendar.MONTH) - startCal.get(Calendar.MONTH)
        return (yearDiff * 12 + monthDiff + 1).coerceAtLeast(1)
    }

    // Dynamic Preview Values
    val pValue = loanAmount.toDoubleOrNull() ?: 0.0
    val rValue = interestRate.toDoubleOrNull() ?: 0.0
    val nValue = duration.toIntOrNull() ?: 0
    val emiPreview = calculateEmi(pValue, rValue, nValue)
    
    val totalMonths = nValue
    val monthsPassed = if (nValue > 0) getMonthsPassed(startDate).coerceAtMost(totalMonths) else 0
    val progress = if (totalMonths > 0) monthsPassed.toFloat() / totalMonths else 0f
    
    val totalPayable = emiPreview * totalMonths
    val remaining = totalPayable - (emiPreview * (monthsPassed - 1).coerceAtLeast(0))

    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        item {
            TextButton(onClick = onBack) {
                Text("← Back to Dashboard")
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "EMI / Loan Manager",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Form Fields
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Loan / EMI Name (e.g. Home Loan)") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = loanAmount,
                onValueChange = { if (it.isEmpty() || it.toDoubleOrNull() != null) loanAmount = it },
                label = { Text("Total Loan Amount") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = interestRate,
                    onValueChange = { if (it.isEmpty() || it.toDoubleOrNull() != null) interestRate = it },
                    label = { Text("Interest %") },
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedTextField(
                    value = duration,
                    onValueChange = { if (it.isEmpty() || it.toIntOrNull() != null) duration = it },
                    label = { Text("Months") },
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Start Date Picker
            Card(
                modifier = Modifier.fillMaxWidth().clickable {
                    val cal = Calendar.getInstance().apply { timeInMillis = startDate }
                    DatePickerDialog(context, { _, y, m, d ->
                        val selected = Calendar.getInstance().apply { set(y, m, d) }
                        startDate = selected.timeInMillis
                    }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Loan Start Date: ${dateFormat.format(Date(startDate))}", fontWeight = FontWeight.Medium)
                    Text("Change 📅", color = MaterialTheme.colorScheme.primary)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Analysis Preview Card
            if (emiPreview > 0) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Calculated Monthly EMI", style = MaterialTheme.typography.labelMedium)
                        Text("₹${String.format(Locale.getDefault(), "%.2f", emiPreview)}", fontWeight = FontWeight.Bold, fontSize = 24.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))
                        
                        Text("Total Payable: ₹${String.format(Locale.getDefault(), "%.2f", totalPayable)}", style = MaterialTheme.typography.bodyMedium)
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Completion Progress", fontWeight = FontWeight.SemiBold)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = Color(0xFF00C853)
                        )
                        Text("$monthsPassed / $totalMonths months passed", style = MaterialTheme.typography.bodySmall)
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Estimated Remaining: ₹${String.format(Locale.getDefault(), "%.2f", remaining.coerceAtLeast(0.0))}",
                            color = if (remaining > 0) Color.Red else Color(0xFF00C853),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val p = loanAmount.trim().toDoubleOrNull() ?: 0.0
                    val r = interestRate.trim().toDoubleOrNull() ?: 0.0
                    val n = duration.trim().toIntOrNull() ?: 0
                    val finalEmi = calculateEmi(p, r, n)

                    if (cleanTitle.isEmpty()) {
                        Toast.makeText(context, "Enter a name for the loan", Toast.LENGTH_SHORT).show()
                    } else if (p <= 0) {
                        Toast.makeText(context, "Enter a valid loan amount", Toast.LENGTH_SHORT).show()
                    } else if (n <= 0) {
                        Toast.makeText(context, "Enter duration in months", Toast.LENGTH_SHORT).show()
                    } else {
                        viewModel.addExpense(
                            title = cleanTitle,
                            amount = finalEmi,
                            category = "💳 EMI",
                            date = System.currentTimeMillis(),
                            loanAmount = p,
                            interestRate = r,
                            duration = n,
                            loanStartDate = startDate
                        )
                        Toast.makeText(context, "EMI Logged: ₹${String.format(Locale.getDefault(), "%.2f", finalEmi)}", Toast.LENGTH_LONG).show()
                        
                        // Clear Inputs
                        title = ""
                        loanAmount = ""
                        interestRate = ""
                        duration = ""
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Save Current Month EMI")
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Recent EMI Logs",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))
        }

        items(emiExpenses) { expense ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clickable {
                        selectedEmiForDetails = expense
                        showDetailsDialog = true
                    },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(text = expense.title, fontWeight = FontWeight.Bold)
                        Text(text = dateFormat.format(Date(expense.date)), style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        text = "₹${String.format(Locale.getDefault(), "%.2f", expense.amount)}",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 18.sp
                    )
                }
            }
        }
    }

    // Details Dialog
    if (showDetailsDialog && selectedEmiForDetails != null) {
        val exp = selectedEmiForDetails!!
        val p = exp.loanAmount ?: 0.0
        val r = exp.interestRate ?: 0.0
        val n = exp.duration ?: 1
        val start = exp.loanStartDate ?: exp.date
        
        val emi = calculateEmi(p, r, n)
        val passed = getMonthsPassed(start).coerceAtMost(n)
        val prog = if (n > 0) passed.toFloat() / n else 0f
        val rem = (emi * n) - (emi * (passed - 1).coerceAtLeast(0))
        
        val endCal = Calendar.getInstance().apply {
            timeInMillis = start
            add(Calendar.MONTH, n)
        }

        AlertDialog(
            onDismissRequest = { showDetailsDialog = false },
            title = { Text(exp.title, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Loan Amount: ₹${String.format(Locale.getDefault(), "%.2f", p)}")
                    Text("Interest Rate: $r %")
                    Text("Duration: $n months")
                    Text("Monthly EMI: ₹${String.format(Locale.getDefault(), "%.2f", emi)}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Start Date: ${dateFormat.format(Date(start))}")
                    Text("Estimated End Date: ${dateFormat.format(endCal.time)}")
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Progress: $passed / $n months completed", style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(progress = { prog }, modifier = Modifier.fillMaxWidth().height(8.dp), color = Color(0xFF00C853))
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Remaining Balance: ₹${String.format(Locale.getDefault(), "%.2f", rem.coerceAtLeast(0.0))}", color = Color.Red, fontWeight = FontWeight.Bold)
                }
            },
            confirmButton = {
                Button(onClick = { 
                    showDetailsDialog = false
                    showEditDialog = true
                }) { Text("Edit") }
            },
            dismissButton = {
                TextButton(onClick = { 
                    viewModel.deleteExpense(exp)
                    showDetailsDialog = false
                }) { Text("Delete", color = Color.Red) }
            }
        )
    }

    // Edit Dialog
    if (showEditDialog && selectedEmiForDetails != null) {
        var editTitle by remember { mutableStateOf(selectedEmiForDetails!!.title) }
        var editAmount by remember { mutableStateOf(selectedEmiForDetails!!.amount.toString()) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit EMI Entry") },
            text = {
                Column {
                    OutlinedTextField(value = editTitle, onValueChange = { editTitle = it }, label = { Text("Name") })
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = editAmount, onValueChange = { editAmount = it }, label = { Text("EMI Amount") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val updated = selectedEmiForDetails!!.copy(
                        title = editTitle,
                        amount = editAmount.toDoubleOrNull() ?: selectedEmiForDetails!!.amount
                    )
                    viewModel.updateExpense(updated)
                    showEditDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            }
        )
    }
}
