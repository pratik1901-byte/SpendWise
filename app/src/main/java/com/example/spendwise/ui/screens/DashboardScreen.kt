package com.example.spendwise.ui.screens

import android.app.Activity
import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.speech.RecognizerIntent
import android.widget.DatePicker
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.navigation.NavController
import com.example.spendwise.data.local.Expense
import com.example.spendwise.ui.components.PieChartView
import com.example.spendwise.viewmodel.ExpenseViewModel
import com.github.mikephil.charting.components.XAxis
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun DateBarChart(data: Map<Int, Double>) {
    val textColor = MaterialTheme.colorScheme.onBackground.toArgb()

    AndroidView(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp),
        factory = { context ->
            com.github.mikephil.charting.charts.BarChart(context)
        },
        update = { chart ->
            val entries = data.map { (day, amount) ->
                com.github.mikephil.charting.data.BarEntry(day.toFloat(), amount.toFloat())
            }
            val dataSet = com.github.mikephil.charting.data.BarDataSet(entries, "Daily Spending")
            dataSet.color = android.graphics.Color.parseColor("#00C853")
            dataSet.valueTextColor = textColor

            val barData = com.github.mikephil.charting.data.BarData(dataSet)
            chart.data = barData

            val xAxis = chart.xAxis
            xAxis.textColor = textColor
            xAxis.granularity = 1f
            xAxis.setDrawGridLines(false)
            xAxis.position = XAxis.XAxisPosition.BOTTOM

            chart.axisLeft.textColor = textColor
            chart.axisRight.isEnabled = false
            chart.legend.textColor = textColor
            chart.description.isEnabled = false
            chart.animateY(800)
            chart.invalidate()
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: ExpenseViewModel,
    onToggleTheme: () -> Unit,
    isDarkMode: Boolean,
    navController: NavController
) {
    val context = LocalContext.current
    val currentCal = Calendar.getInstance()

    // 1️⃣ Observe the source of truth
    val allExpenses by viewModel.expenses.observeAsState(emptyList())

    val selectedMonthState = remember { mutableIntStateOf(currentCal.get(Calendar.MONTH)) }
    val selectedYearState = remember { mutableIntStateOf(currentCal.get(Calendar.YEAR)) }

    // Auto-correct future month/year selection
    if (selectedYearState.intValue > currentCal.get(Calendar.YEAR) ||
        (selectedYearState.intValue == currentCal.get(Calendar.YEAR) && selectedMonthState.intValue > currentCal.get(Calendar.MONTH))
    ) {
        selectedMonthState.intValue = currentCal.get(Calendar.MONTH)
        selectedYearState.intValue = currentCal.get(Calendar.YEAR)
    }

    val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    val years = (2020..2035).toList()
    
    var expandedMonth by remember { mutableStateOf(false) }
    var expandedYear by remember { mutableStateOf(false) }

    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    
    val categories = listOf(
        "🍔 Food", "🎬 Movies", "⛽ Fuel", "🎉 Party", "🛍️ Shopping", 
        "🏠 Rent", "💡 Bills", "🚕 Travel", "🏥 Health", "📚 Education", 
        "🎮 Entertainment", "🏋️ Gym", "📦 Others"
    )
    
    var category by remember { mutableStateOf("🍔 Food") }
    var customCategory by remember { mutableStateOf("") }
    var selectedDate by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var showDateChart by remember { mutableStateOf(false) }

    // 🎙️ VOICE & LEARNING SYSTEM
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showSelectCategoryDialog by remember { mutableStateOf(false) }
    var unknownText by remember { mutableStateOf("") }

    // Edit states
    var showEditDialog by remember { mutableStateOf(false) }
    var selectedExpense by remember { mutableStateOf<Expense?>(null) }
    var editAmount by remember { mutableStateOf("") }
    var editDate by remember { mutableLongStateOf(0L) }

    fun extractTitle(text: String): String {
        val lower = text.lowercase()
        for ((_, keywords) in viewModel.categoryKeywords) {
            for (word in keywords) {
                if (lower.contains(word)) {
                    return word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
                }
            }
        }
        val words = lower.split(" ").filter { it.length > 3 && !it.matches(Regex("\\d+")) }
        return if (words.isNotEmpty()) words[0].replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() } else "Expense"
    }

    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val results = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spokenText = results?.get(0) ?: ""
            
            val voiceAmount = viewModel.extractAmount(spokenText)
            val voiceCategory = viewModel.detectCategory(spokenText)
            val voiceTitle = extractTitle(spokenText)
            if (voiceCategory != null) {
                viewModel.addExpense(voiceTitle, voiceAmount, voiceCategory, System.currentTimeMillis())
                viewModel.speak("Added $voiceAmount rupees for $voiceCategory")
                Toast.makeText(context, "Added: $voiceTitle - ₹$voiceAmount ($voiceCategory)", Toast.LENGTH_LONG).show()
            } else {
                unknownText = spokenText
                showCategoryDialog = true
            }
        }
    }

    var showNameDialog by remember { mutableStateOf(false) }
    var userName by remember { mutableStateOf("") }

    // Filter logic: 🔥 EXCLUDE EMI from main dashboard
    val monthlyExpenses = remember(allExpenses, selectedMonthState.intValue, selectedYearState.intValue) {
        allExpenses.filter {
            val cal = Calendar.getInstance().apply { timeInMillis = it.date }
            cal.get(Calendar.MONTH) == selectedMonthState.intValue && 
            cal.get(Calendar.YEAR) == selectedYearState.intValue &&
            it.category != "💳 EMI" // Keep dashboard clean from EMI logs
        }
    }
    
    val monthlyTotal = remember(monthlyExpenses) { monthlyExpenses.sumOf { it.amount } }
    val categoryTotals = remember(monthlyExpenses) {
        monthlyExpenses.groupBy { it.category }.mapValues { entry -> entry.value.sumOf { it.amount } }
    }

    val dateWiseExpenses = remember(monthlyExpenses) {
        monthlyExpenses.groupBy {
            val cal = Calendar.getInstance().apply { timeInMillis = it.date }
            cal.get(Calendar.DAY_OF_MONTH)
        }.mapValues { it.value.sumOf { e -> e.amount } }.toSortedMap()
    }

    fun formatDate(timestamp: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("SpendWise", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground) },
                actions = {
                    IconButton(onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Say like: 'I spent 500 on Food'")
                        }
                        speechLauncher.launch(intent)
                    }) {
                        Icon(Icons.Default.Mic, contentDescription = "Voice Input", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = onToggleTheme) {
                        Text(if (isDarkMode) "☀️" else "🌙")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->

        Box(modifier = Modifier.padding(padding).fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            LazyColumn(modifier = Modifier.padding(horizontal = 16.dp).fillMaxSize()) {
                item {
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(modifier = Modifier.fillMaxWidth()) {
                        ExposedDropdownMenuBox(
                            expanded = expandedMonth,
                            onExpandedChange = { expandedMonth = !expandedMonth },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = months[selectedMonthState.intValue],
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Month") },
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedMonth) }
                            )
                            ExposedDropdownMenu(expanded = expandedMonth, onDismissRequest = { expandedMonth = false }) {
                                months.forEachIndexed { index, name ->
                                    DropdownMenuItem(text = { Text(name) }, onClick = { selectedMonthState.intValue = index; expandedMonth = false })
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        ExposedDropdownMenuBox(
                            expanded = expandedYear,
                            onExpandedChange = { expandedYear = !expandedYear },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = selectedYearState.intValue.toString(),
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Year") },
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedYear) }
                            )
                            ExposedDropdownMenu(expanded = expandedYear, onDismissRequest = { expandedYear = false }) {
                                years.forEach { year ->
                                    DropdownMenuItem(text = { Text(year.toString()) }, onClick = { selectedYearState.intValue = year; expandedYear = false })
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                        elevation = CardDefaults.cardElevation(8.dp)
                    ) {
                        Column(modifier = Modifier.padding(24.dp)) {
                            Text(text = "Total Spending", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f), style = MaterialTheme.typography.titleMedium)
                            Text(text = "₹$monthlyTotal", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                            Text(text = "${months[selectedMonthState.intValue]} ${selectedYearState.intValue} | Items: ${monthlyExpenses.size}", color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { showNameDialog = true },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                        ) {
                            Text("Share PDF Report 📄", color = MaterialTheme.colorScheme.onSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = { navController.navigate("emi") },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
                        ) {
                            Text("EMI Manager 💳", color = MaterialTheme.colorScheme.onTertiary)
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    Text(text = "Quick Add", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Expense Title") }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount") }, modifier = Modifier.weight(1f))
                        Spacer(modifier = Modifier.width(8.dp))
                        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }, modifier = Modifier.weight(1f)) {
                            OutlinedTextField(value = category, onValueChange = {}, readOnly = true, label = { Text("Category") }, modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(), trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) })
                            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                categories.forEach { DropdownMenuItem(text = { Text(it) }, onClick = { category = it; expanded = false }) }
                            }
                        }
                    }

                    if (category == "📦 Others") {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(value = customCategory, onValueChange = { customCategory = it }, label = { Text("Enter category") }, modifier = Modifier.fillMaxWidth())
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(text = "Date: ${formatDate(selectedDate)}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
                        Button(onClick = {
                            val cal = Calendar.getInstance().apply { timeInMillis = selectedDate }
                            DatePickerDialog(context, { _: DatePicker, y: Int, m: Int, d: Int ->
                                val selectedCal = Calendar.getInstance().apply { set(y, m, d) }
                                selectedDate = selectedCal.timeInMillis
                            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).apply {
                                datePicker.maxDate = System.currentTimeMillis()
                            }.show()
                        }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)) {
                            Text("Select Date", color = MaterialTheme.colorScheme.onPrimary)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            if (title.isNotEmpty() && amount.isNotEmpty()) {
                                val finalCategory = if (category == "📦 Others" && customCategory.isNotEmpty()) customCategory else category
                                viewModel.addExpense(title, amount.toDoubleOrNull() ?: 0.0, finalCategory, selectedDate)
                                title = ""; amount = ""; customCategory = ""; category = "🍔 Food"; selectedDate = System.currentTimeMillis()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) { Text("Add Expense", color = MaterialTheme.colorScheme.onPrimary) }

                    Spacer(modifier = Modifier.height(24.dp))
                    Text(text = "Analytics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        onClick = { showDateChart = !showDateChart },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (showDateChart) "Hide Date Analysis" else "Show Date-wise Analysis 📊")
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (monthlyExpenses.isNotEmpty()) {
                        Column {
                            if (showDateChart) {
                                DateBarChart(dateWiseExpenses)
                                Spacer(modifier = Modifier.height(24.dp))
                            }

                            PieChartView(categoryTotals)

                            Spacer(modifier = Modifier.height(16.dp))

                            val colors = listOf(Color(0xFF00C853), Color(0xFF2962FF), Color(0xFF00B8D4), Color(0xFFAA00FF), Color(0xFFFFD600), Color(0xFFFF6D00))
                            categoryTotals.entries.forEachIndexed { index, entry ->
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(14.dp).background(colors[index % colors.size]))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(text = entry.key, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onBackground)
                                    Text(text = "₹${entry.value}", color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    } else {
                        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Box(Modifier.padding(16.dp).fillMaxWidth(), contentAlignment = Alignment.Center) { Text("No expenses for this month", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    Text(text = "Expense History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
                    Spacer(modifier = Modifier.height(8.dp))
                }

                items(monthlyExpenses) { expense ->
                    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), elevation = CardDefaults.cardElevation(2.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = expense.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                                Text(text = expense.category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                Text(text = formatDate(expense.date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = "₹${expense.amount}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                TextButton(onClick = { 
                                    selectedExpense = expense
                                    editAmount = expense.amount.toString()
                                    editDate = expense.date
                                    showEditDialog = true 
                                }) { Text("Edit") }
                                IconButton(onClick = { viewModel.deleteExpense(expense) }) { Text("❌") }
                            }
                        }
                    }
                }
            }

            // Voice Category Dialogs
            if (showCategoryDialog) {
                AlertDialog(onDismissRequest = { showCategoryDialog = false },
                    title = { Text("Category not detected") }, text = { Text("Is this 'Others'?") },
                    confirmButton = { Button(onClick = { 
                        val voiceTitle = extractTitle(unknownText)
                        viewModel.addExpense(voiceTitle, viewModel.extractAmount(unknownText), "📦 Others", System.currentTimeMillis())
                        showCategoryDialog = false
                        viewModel.speak("Added to Others")
                    }) { Text("Yes") } },
                    dismissButton = { Button(onClick = { showCategoryDialog = false; showSelectCategoryDialog = true }) { Text("No") } }
                )
            }
            if (showSelectCategoryDialog) {
                AlertDialog(onDismissRequest = { showSelectCategoryDialog = false },
                    title = { Text("Select Category") },
                    text = { Column(modifier = Modifier.fillMaxWidth().height(300.dp)) { LazyColumn { items(categories) { cat -> Text(cat, modifier = Modifier.fillMaxWidth().clickable { 
                        val voiceTitle = extractTitle(unknownText)
                        viewModel.learnKeyword(unknownText, cat)
                        viewModel.addExpense(voiceTitle, viewModel.extractAmount(unknownText), cat, System.currentTimeMillis())
                        showSelectCategoryDialog = false
                        viewModel.speak("Added to $cat")
                    }.padding(12.dp)) } } } },
                    confirmButton = { }
                )
            }
            if (showEditDialog && selectedExpense != null) {
                AlertDialog(onDismissRequest = { showEditDialog = false },
                    confirmButton = { Button(onClick = { val updated = selectedExpense!!.copy(amount = editAmount.toDoubleOrNull() ?: selectedExpense!!.amount, date = editDate); viewModel.updateExpense(updated); showEditDialog = false }) { Text("Save") } },
                    dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text("Cancel") } },
                    title = { Text("Edit Expense") },
                    text = { Column {
                        OutlinedTextField(value = editAmount, onValueChange = { editAmount = it }, label = { Text("Amount") }, modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Date: ${formatDate(editDate)}")
                        Button(onClick = { val cal = Calendar.getInstance().apply { timeInMillis = editDate }; DatePickerDialog(context, { _: DatePicker, y: Int, m: Int, d: Int -> val selectedCal = Calendar.getInstance().apply { set(y, m, d) }; editDate = selectedCal.timeInMillis }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show() }) { Text("Change Date") }
                    } }
                )
            }
            if (showNameDialog) {
                AlertDialog(onDismissRequest = { showNameDialog = false },
                    confirmButton = { Button(onClick = { 
                        val file = generatePdf(context, userName, months[selectedMonthState.intValue], selectedYearState.intValue.toString(), monthlyExpenses, categoryTotals)
                        sharePdf(context, file)
                        showNameDialog = false 
                    }) { Text("Generate") } },
                    dismissButton = { TextButton(onClick = { showNameDialog = false }) { Text("Cancel") } },
                    title = { Text("Export Report") },
                    text = { OutlinedTextField(value = userName, onValueChange = { userName = it }, label = { Text("Enter your name") }, modifier = Modifier.fillMaxWidth()) }
                )
            }
        }
    }
}

fun generatePdf(context: Context, name: String, month: String, year: String, expenses: List<Expense>, categoryTotals: Map<String, Double>): File {
    val fileName = "${name}_${month}_${year}_expenses.pdf"
    val file = File(context.getExternalFilesDir(null), fileName)
    val document = PdfDocument()
    
    var pageNumber = 1
    var pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNumber).create()
    var page = document.startPage(pageInfo)
    var canvas = page.canvas
    
    val pageHeight = 842f
    val bottomMargin = 60f
    val margin = 40f
    val contentWidth = 595f - 2 * margin
    var yPos = 60f
    
    fun createNewPage() {
        val lightPaint = Paint().apply {
            textSize = 12f
            color = android.graphics.Color.GRAY
        }
        canvas.drawText("Generated by SpendWise", margin, 820f, lightPaint)
        canvas.drawText("Page $pageNumber", 500f, 820f, lightPaint)

        document.finishPage(page)
        pageNumber++
        pageInfo = PdfDocument.PageInfo.Builder(595, 842, pageNumber).create()
        page = document.startPage(pageInfo)
        canvas = page.canvas
        yPos = 60f
    }

    val headerPaint = Paint().apply {
        textSize = 36f
        isFakeBoldText = true
        color = android.graphics.Color.BLACK
    }

    val subHeaderPaint = Paint().apply {
        textSize = 20f
        color = android.graphics.Color.GRAY
    }

    val normalPaint = Paint().apply {
        textSize = 16f
        color = android.graphics.Color.BLACK
    }

    val lightPaint = Paint().apply {
        textSize = 14f
        color = android.graphics.Color.GRAY
    }

    // Step 2: Header (Premium Look)
    canvas.drawText("SpendWise Report", margin, yPos, headerPaint)
    yPos += 40f

    canvas.drawText("$month $year", margin, yPos, subHeaderPaint)
    yPos += 50f

    // Step 3: User Title
    canvas.drawText(
        "${name}'s $month Expenses",
        margin,
        yPos,
        Paint().apply {
            textSize = 28f
            isFakeBoldText = true
        }
    )
    yPos += 50f

    // Step 4: Summary Card (Fintech Style)
    val cardPaint = Paint().apply {
        color = android.graphics.Color.parseColor("#E8F5E9")
    }

    canvas.drawRoundRect(
        RectF(margin, yPos, margin + contentWidth, yPos + 100f),
        20f,
        20f,
        cardPaint
    )

    val total = expenses.sumOf { it.amount }

    canvas.drawText(
        "Total Spending",
        margin + 20f,
        yPos + 40f,
        Paint().apply { textSize = 20f }
    )

    canvas.drawText(
        "₹$total",
        margin + 20f,
        yPos + 80f,
        Paint().apply {
            textSize = 32f
            isFakeBoldText = true
        }
    )

    yPos += 130f

    val colors = listOf(
        android.graphics.Color.parseColor("#00C853"),
        android.graphics.Color.parseColor("#2962FF"),
        android.graphics.Color.parseColor("#FF6D00"),
        android.graphics.Color.parseColor("#AA00FF")
    )

    if (total > 0) {
        if (yPos + 350f > pageHeight - bottomMargin) createNewPage()
        
        val rect = RectF(150f, yPos, 450f, yPos + 300f)
        var startAngle = 0f
        
        var colorIdx = 0
        categoryTotals.forEach { (_, amount) ->
            val sweep = (amount / total * 360).toFloat()
            canvas.drawArc(
                rect,
                startAngle,
                sweep,
                true,
                Paint().apply {
                    style = Paint.Style.FILL
                    color = colors[colorIdx % colors.size]
                }
            )
            startAngle += sweep
            colorIdx++
        }
        yPos += 320f

        categoryTotals.entries.forEachIndexed { i, entry ->
            if (yPos > pageHeight - bottomMargin) createNewPage()
            canvas.drawRect(
                margin,
                yPos - 10f,
                margin + 20f,
                yPos + 10f,
                Paint().apply { color = colors[i % colors.size] }
            )
            canvas.drawText(
                "${entry.key} : ₹${entry.value}",
                margin + 30f,
                yPos,
                Paint().apply { textSize = 18f }
            )
            yPos += 25f
        }
    }
    yPos += 20f

    if (yPos > pageHeight - bottomMargin) createNewPage()
    canvas.drawRoundRect(
        RectF(margin, yPos - 20f, margin + contentWidth, yPos + 10f),
        10f,
        10f,
        Paint().apply { color = android.graphics.Color.LTGRAY }
    )

    val tableHeaderLabelPaint = Paint().apply {
        textSize = 18f
        isFakeBoldText = true
        color = android.graphics.Color.BLACK
    }
    canvas.drawText("Title", margin + 10f, yPos, tableHeaderLabelPaint)
    canvas.drawText("Category", margin + 130f, yPos, tableHeaderLabelPaint)
    canvas.drawText("Date", margin + 280f, yPos, tableHeaderLabelPaint)
    canvas.drawText("Amount", margin + 420f, yPos, tableHeaderLabelPaint)

    yPos += 40f

    val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    expenses.forEachIndexed { index, exp ->
        if (yPos > pageHeight - 80f) {
            createNewPage()
        }

        if (index % 2 == 0) {
            canvas.drawRect(
                margin,
                yPos - 20f,
                margin + contentWidth,
                yPos + 5f,
                Paint().apply {
                    color = android.graphics.Color.parseColor("#FAFAFA")
                }
            )
        }

        val date = dateFormat.format(Date(exp.date))

        canvas.drawText(exp.title, margin + 10f, yPos, normalPaint)
        canvas.drawText(exp.category, margin + 130f, yPos, normalPaint)
        canvas.drawText(date, margin + 280f, yPos, lightPaint)
        canvas.drawText("₹${exp.amount}", margin + 420f, yPos, normalPaint)

        yPos += 30f
    }

    canvas.drawText("Generated by SpendWise", margin, 820f, lightPaint)
    canvas.drawText("Page $pageNumber", 500f, 820f, lightPaint)

    document.finishPage(page)
    document.writeTo(FileOutputStream(file))
    document.close()
    return file
}

fun sharePdf(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
    val intent = Intent(Intent.ACTION_SEND).apply { 
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) 
    }
    context.startActivity(Intent.createChooser(intent, "Share PDF Report"))
}
