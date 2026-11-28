package com.rakibul.hisabflow.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Note
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rakibul.hisabflow.ui.screens.ComingSoonScreen
import com.rakibul.hisabflow.ui.screens.HomeScreen
import com.rakibul.hisabflow.ui.screens.InitialSetupScreen
import com.rakibul.hisabflow.ui.screens.PermissionSetupScreen
import com.rakibul.hisabflow.ui.screens.SplashScreen
import com.rakibul.hisabflow.ui.screens.WelcomeScreen
import com.rakibul.hisabflow.ui.viewmodel.AppViewModelFactory
import com.rakibul.hisabflow.ui.viewmodel.HomeViewModel
import com.rakibul.hisabflow.ui.viewmodel.MainViewModel
import com.rakibul.hisabflow.ui.viewmodel.SetupViewModel

private val BOTTOM_NAV_ROUTES = setOf(
    Routes.HOME, Routes.TRANSACTIONS, Routes.ANALYTICS, Routes.NOTES
)

@Composable
fun HisabFlowNavHost(
    factory: AppViewModelFactory,
    mainViewModel: MainViewModel,
    navController: NavHostController = rememberNavController()
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in BOTTOM_NAV_ROUTES
    val setupComplete by mainViewModel.setupComplete.collectAsState()
    val userName by mainViewModel.profile.collectAsState()
    val displayName = userName?.name?.takeIf { it.isNotBlank() } ?: "Friend"

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == Routes.HOME,
                        onClick = { navController.navigate(Routes.HOME) { popUpTo(Routes.HOME) } },
                        icon = { Icon(Icons.Filled.Home, contentDescription = "Home") },
                        label = { Text("Home") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.TRANSACTIONS,
                        onClick = { navController.navigate(Routes.TRANSACTIONS) { popUpTo(Routes.HOME) } },
                        icon = { Icon(Icons.Filled.Receipt, contentDescription = "Transactions") },
                        label = { Text("Transactions") }
                    )
                    // Centre Add button.
                    // TODO(HisabFlow): open an add-type chooser (income / expense / transfer).
                    Box(Modifier.padding(horizontal = 4.dp)) {
                        FloatingActionButton(
                            onClick = { navController.navigate(Routes.ADD_EXPENSE) },
                            shape = CircleShape,
                            modifier = Modifier.size(56.dp)
                        ) { Icon(Icons.Filled.Add, contentDescription = "Add") }
                    }
                    NavigationBarItem(
                        selected = currentRoute == Routes.ANALYTICS,
                        onClick = { navController.navigate(Routes.ANALYTICS) { popUpTo(Routes.HOME) } },
                        icon = { Icon(Icons.Filled.Analytics, contentDescription = "Analysis") },
                        label = { Text("Analysis") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.NOTES,
                        onClick = { navController.navigate(Routes.NOTES) { popUpTo(Routes.HOME) } },
                        icon = { Icon(Icons.Filled.Note, contentDescription = "Notes") },
                        label = { Text("Notes") }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.SPLASH,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.SPLASH) {
                SplashScreen(
                    setupComplete = setupComplete,
                    onFinished = { done ->
                        // TODO(HisabFlow): if a PIN lock is enabled, route to
                        // the lock screen here instead of straight to home.
                        navController.navigate(if (done) Routes.HOME else Routes.WELCOME) {
                            popUpTo(Routes.SPLASH) { inclusive = true }
                        }
                    }
                )
            }
            composable(Routes.WELCOME) {
                WelcomeScreen { navController.navigate(Routes.PERMISSION_SETUP) }
            }
            composable(Routes.PERMISSION_SETUP) {
                PermissionSetupScreen { navController.navigate(Routes.INITIAL_SETUP) }
            }
            composable(Routes.INITIAL_SETUP) {
                val setupViewModel: SetupViewModel = viewModel(factory = factory)
                InitialSetupScreen(setupViewModel) {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.INITIAL_SETUP) { inclusive = true }
                    }
                }
            }
            composable(Routes.HOME) {
                val homeViewModel: HomeViewModel = viewModel(factory = factory)
                HomeScreen(homeViewModel, displayName)
            }
            // --- Real screens end here. Everything below is a placeholder ---
            // TODO(HisabFlow): replace each ComingSoonScreen with the real screen.
            composable(Routes.TRANSACTIONS) { ComingSoonScreen("Transactions") }
            composable(
                Routes.TRANSACTION_DETAIL,
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { ComingSoonScreen("Transaction Detail") }
            composable(Routes.ADD_INCOME) { ComingSoonScreen("Add Income") }
            composable(Routes.ADD_EXPENSE) { ComingSoonScreen("Add Expense") }
            composable(Routes.TRANSFER) { ComingSoonScreen("Transfer") }
            composable(Routes.ANALYTICS) { ComingSoonScreen("Analytics") }
            composable(Routes.NOTES) { ComingSoonScreen("Notes") }
            composable(
                Routes.NOTE_DETAIL,
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { ComingSoonScreen("Note Detail") }
            composable(Routes.CALENDAR) { ComingSoonScreen("Calendar") }
            composable(Routes.ACCOUNTS) { ComingSoonScreen("Accounts") }
            composable(
                Routes.ACCOUNT_DETAIL,
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { ComingSoonScreen("Account Detail") }
            composable(Routes.CATEGORIES) { ComingSoonScreen("Categories") }
            composable(Routes.BUDGETS) { ComingSoonScreen("Budgets") }
            composable(Routes.GOALS) { ComingSoonScreen("Goals") }
            composable(
                Routes.GOAL_DETAIL,
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { ComingSoonScreen("Goal Detail") }
            composable(Routes.LOANS) { ComingSoonScreen("Loans") }
            composable(Routes.REMINDERS) { ComingSoonScreen("Reminders") }
            composable(Routes.SEARCH) { ComingSoonScreen("Search") }
            composable(Routes.TOOLS) { ComingSoonScreen("Tools") }
            composable(Routes.EXPORT) { ComingSoonScreen("Export") }
            composable(Routes.BACKUP) { ComingSoonScreen("Backup") }
            composable(Routes.SECURITY) { ComingSoonScreen("Security") }
            composable(Routes.SETTINGS) { ComingSoonScreen("Settings") }
            composable(Routes.ABOUT) { ComingSoonScreen("About") }
            composable(Routes.ADD_NOTE) { ComingSoonScreen("Add Note") }
            composable(Routes.ADD_ACCOUNT) { ComingSoonScreen("Add Account") }
            composable(Routes.ADD_CATEGORY) { ComingSoonScreen("Add Category") }
            composable(Routes.ADD_BUDGET) { ComingSoonScreen("Add Budget") }
            composable(Routes.ADD_GOAL) { ComingSoonScreen("Add Goal") }
            composable(Routes.ADD_REMINDER) { ComingSoonScreen("Add Reminder") }
            composable(Routes.ADD_LOAN) { ComingSoonScreen("Add Loan") }
        }
    }
}
