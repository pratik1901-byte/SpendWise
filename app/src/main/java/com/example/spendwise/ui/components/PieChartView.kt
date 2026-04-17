package com.example.spendwise.ui.components

import android.graphics.Color
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry

@Composable
fun PieChartView(data: Map<String, Double>) {
    val textColor = MaterialTheme.colorScheme.onBackground.toArgb()

    AndroidView(
        modifier = Modifier
            .fillMaxWidth()
            .height(250.dp),

        factory = { context ->
            PieChart(context)
        },

        update = { chart ->

            val entries = data.map {
                PieEntry(it.value.toFloat())
            }

            val colors = listOf(
                Color.parseColor("#00C853"),
                Color.parseColor("#2962FF"),
                Color.parseColor("#00B8D4"),
                Color.parseColor("#AA00FF"),
                Color.parseColor("#FFD600"),
                Color.parseColor("#FF6D00")
            )

            val dataSet = PieDataSet(entries, "")
            dataSet.colors = colors

            val pieData = PieData(dataSet)

            // ❌ No clutter
            pieData.setDrawValues(false)

            chart.data = pieData

            chart.setTouchEnabled(false)
            chart.isRotationEnabled = false
            chart.description.isEnabled = false
            chart.legend.isEnabled = false

            chart.isDrawHoleEnabled = true
            chart.holeRadius = 60f
            chart.setHoleColor(Color.TRANSPARENT)

            val total = data.values.sum()
            chart.centerText = "₹$total"

            // ✅ Use theme-aware color
            chart.setCenterTextColor(textColor)
            chart.setCenterTextSize(18f)

            chart.invalidate()
        }
    )
}
