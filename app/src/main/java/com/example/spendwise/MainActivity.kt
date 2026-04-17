package com.example.spendwise

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.spendwise.viewmodel.ExpenseViewModel
import com.example.spendwise.ui.screens.DashboardScreen
import com.example.spendwise.ui.screens.SplashScreen
import com.example.spendwise.ui.screens.EmiLoanScreen
import com.example.spendwise.ui.theme.SpendWiseTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val viewModel = ViewModelProvider(
            this,
            ViewModelProvider.AndroidViewModelFactory(application)
        )[ExpenseViewModel::class.java]

        setContent {
            var isDarkMode by remember { mutableStateOf(false) }
            val navController = rememberNavController()
            
            SpendWiseTheme(darkTheme = isDarkMode) {
                NavHost(navController = navController, startDestination = "splash") {
                    composable("splash") {
                        SplashScreen(onNavigateToDashboard = {
                            navController.navigate("dashboard") {
                                popUpTo("splash") { inclusive = true }
                            }
                        })
                    }
                    composable("dashboard") {
                        DashboardScreen(
                            viewModel = viewModel,
                            onToggleTheme = { isDarkMode = !isDarkMode },
                            isDarkMode = isDarkMode,
                            navController = navController
                        )
                    }
                    composable("emi") {
                        EmiLoanScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}