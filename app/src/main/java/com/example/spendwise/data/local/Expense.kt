package com.example.spendwise.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val title: String,
    val amount: Double,
    val category: String,
    val date: Long,
    
    // EMI specific fields (optional)
    val loanAmount: Double? = null,
    val interestRate: Double? = null,
    val duration: Int? = null,
    val loanStartDate: Long? = null
)
