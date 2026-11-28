package com.rakibul.hisabflow.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Note
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rakibul.hisabflow.ui.components.GlobalMenuDrawer
import com.rakibul.hisabflow.ui.components.HisabFlowTopBar
import com.rakibul.hisabflow.ui.components.ShareDestination
import com.rakibul.hisabflow.ui.components.ShareFormat
import com.rakibul.hisabflow.ui.components.ShareReportPreviewData
import com.rakibul.hisabflow.ui.components.ShareScope
import com.rakibul.hisabflow.ui.components.ShareScopeDialog
import com.rakibul.hisabflow.ui.viewmodel.ExportRange
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rakibul.hisabflow.data.database.DatabaseProvider
import com.rakibul.hisabflow.ui.screens.ai.AiAssistantScreen
import com.rakibul.hisabflow.ui.screens.ai.AiSettingsScreen
import com.rakibul.hisabflow.ui.screens.tools.ShareCustomizeScreen
import com.rakibul.hisabflow.ui.viewmodel.AiAssistantViewModel
import com.rakibul.hisabflow.ui.viewmodel.AiAssistantViewModelFactory
import com.rakibul.hisabflow.ui.viewmodel.AiSettingsViewModel
import com.rakibul.hisabflow.ui.viewmodel.AiSettingsViewModelFactory
import com.rakibul.hisabflow.util.Currency
import com.rakibul.hisabflow.util.PdfReportGenerator
import com.rakibul.hisabflow.util.ShareHelper
import com.rakibul.hisabflow.util.TextReportFormatter
import com.rakibul.hisabflow.util.formatMoney
import kotlinx.coroutines.launch
import com.rakibul.hisabflow.ui.screens.ComingSoonScreen
import com.rakibul.hisabflow.ui.screens.HomeScreen
import com.rakibul.hisabflow.ui.screens.InitialSetupScreen
import com.rakibul.hisabflow.ui.screens.PermissionSetupScreen
import com.rakibul.hisabflow.ui.screens.SplashScreen
import com.rakibul.hisabflow.ui.screens.WelcomeScreen
import com.rakibul.hisabflow.ui.screens.analytics.AnalyticsScreen
import com.rakibul.hisabflow.ui.screens.calendar.CalendarScreen
import com.rakibul.hisabflow.ui.screens.notes.AddNoteScreen
import com.rakibul.hisabflow.ui.screens.notes.NoteDetailScreen
import com.rakibul.hisabflow.ui.screens.notes.NotesScreen
import com.rakibul.hisabflow.ui.screens.planning.AddBudgetScreen
import com.rakibul.hisabflow.ui.screens.planning.AddGoalScreen
import com.rakibul.hisabflow.ui.screens.planning.AddLoanScreen
import com.rakibul.hisabflow.ui.screens.planning.AddReminderScreen
import com.rakibul.hisabflow.ui.screens.planning.BudgetsScreen
import com.rakibul.hisabflow.ui.screens.planning.GoalDetailScreen
import com.rakibul.hisabflow.ui.screens.planning.GoalsScreen
import com.rakibul.hisabflow.ui.screens.planning.LoansScreen
import com.rakibul.hisabflow.ui.screens.planning.RemindersScreen
import com.rakibul.hisabflow.ui.screens.search.SearchScreen
import com.rakibul.hisabflow.ui.screens.settings.AboutScreen
import com.rakibul.hisabflow.ui.screens.settings.LockScreen
import com.rakibul.hisabflow.ui.screens.settings.SecurityScreen
import com.rakibul.hisabflow.ui.screens.settings.SettingsScreen
import com.rakibul.hisabflow.ui.screens.tools.BackupScreen
import com.rakibul.hisabflow.ui.screens.tools.BalanceAdjustmentScreen
import com.rakibul.hisabflow.ui.screens.tools.CurrencyConverterScreen
import com.rakibul.hisabflow.ui.screens.tools.DateCalculatorScreen
import com.rakibul.hisabflow.ui.screens.tools.DailySpendingScreen
import com.rakibul.hisabflow.ui.screens.tools.ExpenseCalculatorScreen
import com.rakibul.hisabflow.ui.screens.tools.ExportScreen
import com.rakibul.hisabflow.ui.screens.tools.IncomeCalculatorScreen
import com.rakibul.hisabflow.ui.screens.tools.LoanCalculatorScreen
import com.rakibul.hisabflow.ui.screens.tools.MonthlyBudgetScreen
import com.rakibul.hisabflow.ui.screens.tools.PercentageCalculatorScreen
import com.rakibul.hisabflow.ui.screens.tools.ProfitLossScreen
import com.rakibul.hisabflow.ui.screens.tools.QuickAmountScreen
import com.rakibul.hisabflow.ui.screens.tools.SavingsCalculatorScreen
import com.rakibul.hisabflow.ui.screens.tools.SplitBillScreen
import com.rakibul.hisabflow.ui.screens.tools.ToolsScreen
import com.rakibul.hisabflow.ui.screens.finance.AccountDetailScreen
import com.rakibul.hisabflow.ui.screens.finance.AccountsScreen
import com.rakibul.hisabflow.ui.screens.finance.AddAccountScreen
import com.rakibul.hisabflow.ui.screens.finance.AddChooserSheet
import com.rakibul.hisabflow.ui.screens.finance.TransactionDetailScreen
import com.rakibul.hisabflow.ui.screens.finance.TransactionFormMode
import com.rakibul.hisabflow.ui.screens.finance.TransactionFormScreen
import com.rakibul.hisabflow.ui.screens.finance.TransactionsScreen
import com.rakibul.hisabflow.ui.screens.finance.TransferScreen
import com.rakibul.hisabflow.ui.viewmodel.AccountsViewModel
import com.rakibul.hisabflow.ui.viewmodel.AnalyticsViewModel
import com.rakibul.hisabflow.ui.viewmodel.AppViewModelFactory
import com.rakibul.hisabflow.ui.viewmodel.BackupViewModel
import com.rakibul.hisabflow.ui.viewmodel.ExportViewModel
import com.rakibul.hisabflow.ui.viewmodel.BudgetsViewModel
import com.rakibul.hisabflow.ui.viewmodel.CalendarViewModel
import com.rakibul.hisabflow.ui.viewmodel.GoalDetailViewModel
import com.rakibul.hisabflow.ui.viewmodel.GoalsViewModel
import com.rakibul.hisabflow.ui.viewmodel.HomeViewModel
import com.rakibul.hisabflow.ui.viewmodel.LoansViewModel
import com.rakibul.hisabflow.ui.viewmodel.MainViewModel
import com.rakibul.hisabflow.ui.viewmodel.NotesViewModel
import com.rakibul.hisabflow.ui.viewmodel.resolveStartDestination
import com.rakibul.hisabflow.ui.viewmodel.RemindersViewModel
import com.rakibul.hisabflow.ui.viewmodel.SearchViewModel
import com.rakibul.hisabflow.ui.viewmodel.SecurityViewModel
import com.rakibul.hisabflow.ui.viewmodel.SettingsViewModel
import com.rakibul.hisabflow.ui.viewmodel.TransactionDetailViewModel
import com.rakibul.hisabflow.ui.viewmodel.TransactionFormViewModel
import com.rakibul.hisabflow.ui.viewmodel.TransactionsViewModel
import com.rakibul.hisabflow.ui.viewmodel.TransferViewModel
import com.rakibul.hisabflow.ui.viewmodel.SetupViewModel
import com.rakibul.hisabflow.ui.viewmodel.ToolsViewModel

private val BOTTOM_NAV_ROUTES = setOf(
    Routes.HOME, Routes.TRANSACTIONS, Routes.ANALYTICS, Routes.NOTES
)

/** Routes with no global top bar: onboarding + lock. */
private val NO_TOP_BAR_ROUTES = setOf(
    Routes.SPLASH, Routes.WELCOME, Routes.PERMISSION_SETUP, Routes.INITIAL_SETUP, Routes.LOCK
)

/**
 * Routes whose screens have no back button of their own once their
 * ScreenTopBar is removed (done here): the global bar provides Back.
 * Every other child screen keeps its own in-content back row, and the
 * Settings + Tools screens (owned by another agent) still render their
 * own ScreenTopBar for now, so the global bar shows above them until
 * that local bar is removed.
 */
private val GLOBAL_BACK_ROUTES = setOf(
    Routes.SEARCH, Routes.ABOUT, Routes.SECURITY, Routes.AI_ASSISTANT, Routes.AI_SETTINGS,
    // v1.3 integration: these screens' local ScreenTopBar was removed, so the
    // global bar provides Back here too (menu stays available on all of them).
    Routes.SETTINGS, Routes.EXPORT, Routes.BACKUP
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
    // Tri-state setup state (null = still loading from DataStore/Room):
    // never navigate on a stale default.
    val setupState by mainViewModel.setupComplete.collectAsState()
    val userName by mainViewModel.profile.collectAsState()
    val displayName = userName?.name?.takeIf { it.isNotBlank() } ?: "Friend"
    val hideBalance by mainViewModel.hideBalance.collectAsState()
    val totalBalance by mainViewModel.totalBalance.collectAsState()
    val currencyCode by mainViewModel.currencyCode.collectAsState()
    val currencySymbol = Currency.fromCode(currencyCode).symbol
    // Centre Add button opens the glass chooser sheet (income / expense /
    // transfer / note / quick entry) instead of jumping straight to expense.
    var showAddChooser by remember { mutableStateOf(false) }
    val chooserFormViewModel: TransactionFormViewModel = viewModel(factory = factory)
    // Share-report dialog (Home balance card + Analytics): one shared dialog
    // here so both screens use the same scope/format/destination picker and
    // the same ExportViewModel data loading as the Export screen.
    val context = LocalContext.current
    val shareScope = rememberCoroutineScope()
    var showShareDialog by remember { mutableStateOf(false) }
    // v1.2: report-customize overlay (sections, order, filters) opened from
    // the share dialog; it uses the same ExportViewModel as ExportScreen.
    var showShareCustomize by remember { mutableStateOf(false) }
    val exportViewModel: ExportViewModel = viewModel(factory = factory)
    val exportState by exportViewModel.uiState.collectAsState()
    // PIN gate (feature/tools-settings): checked once setup is known done.
    var pinLocked by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(setupState) {
        pinLocked = if (setupState == true) mainViewModel.isPinLockEnabled() else false
    }
    // Splash result -> start destination. Waits for the PIN check when
    // setup is done, so a locked app never flashes Home first.
    var splashDone by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(splashDone, pinLocked) {
        val done = splashDone ?: return@LaunchedEffect
        if (done && pinLocked == null) return@LaunchedEffect
        navController.navigate(resolveStartDestination(done, pinLocked = pinLocked == true)) {
            popUpTo(Routes.SPLASH) { inclusive = true }
        }
    }

    // Global menu drawer + top bar (one top bar for the whole app).
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()
    val showGlobalTopBar = currentRoute !in NO_TOP_BAR_ROUTES
    val showGlobalBack = currentRoute in GLOBAL_BACK_ROUTES

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            GlobalMenuDrawer(
                userName = displayName,
                totalBalanceText = if (hideBalance) "••••••"
                    else formatMoney(totalBalance, currencySymbol),
                currentRoute = currentRoute,
                onNavigate = { route ->
                    drawerScope.launch { drawerState.close() }
                    if (route != currentRoute) {
                        navController.navigate(route) { launchSingleTop = true }
                    }
                }
            )
        }
    ) {
    Scaffold(
        topBar = {
            if (showGlobalTopBar) {
                HisabFlowTopBar(
                    showBack = showGlobalBack,
                    onBack = { navController.popBackStack() },
                    onMenuClick = { drawerScope.launch { drawerState.open() } }
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                GlassBottomNav(
                    currentRoute = currentRoute,
                    onTabClick = { route ->
                        navController.navigate(route) { popUpTo(Routes.HOME) }
                    },
                    onAddClick = { showAddChooser = true }
                )
            }
        }
    ) { innerPadding ->
        if (showAddChooser) {
            AddChooserSheet(
                formViewModel = chooserFormViewModel,
                onDismiss = { showAddChooser = false },
                onAddIncome = { navController.navigate(Routes.ADD_INCOME) },
                onAddExpense = { navController.navigate(Routes.ADD_EXPENSE) },
                onTransfer = { navController.navigate(Routes.TRANSFER) },
                onAddNote = { navController.navigate(Routes.ADD_NOTE) }
            )
        }
        if (showShareDialog) {
            ShareScopeDialog(
                onDismiss = { showShareDialog = false },
                onCustomize = { showShareDialog = false; showShareCustomize = true },
                // v1.3: live preview totals for the selected scope (same
                // loader the share action uses, so preview and file agree).
                previewLoader = { dialogScope, dialogStart, dialogEnd ->
                    runCatching {
                        val shareRange = when (dialogScope) {
                            ShareScope.THIS_MONTH -> ExportRange.THIS_MONTH
                            ShareScope.ALL_TIME -> ExportRange.ALL_TIME
                            ShareScope.CUSTOM -> ExportRange.CUSTOM
                        }
                        val data = exportViewModel.loadShareReportData(
                            shareRange, dialogStart, dialogEnd
                        )
                        val symbol = exportState.currencySymbol
                        ShareReportPreviewData(
                            incomeMinor = data.incomeMinor,
                            expenseMinor = data.expenseMinor,
                            currencySymbol = symbol,
                            transactionCount = data.monthPages.sumOf { it.transactions.size },
                            topLines = data.topTransactions.take(3).map { row ->
                                val sign = when (row.type) {
                                    "INCOME" -> "+"
                                    "EXPENSE" -> "−"
                                    else -> ""
                                }
                                "${row.dateLabel} · ${row.title} $sign${formatMoney(kotlin.math.abs(row.amountMinor), symbol)}"
                            }
                        )
                    }.getOrNull()
                },
                onShare = { shareScopeChoice, format, destination, dialogStart, dialogEnd ->
                    showShareDialog = false
                    shareScope.launch {
                        runCatching {
                            val shareRange = when (shareScopeChoice) {
                                ShareScope.THIS_MONTH -> ExportRange.THIS_MONTH
                                ShareScope.ALL_TIME -> ExportRange.ALL_TIME
                                ShareScope.CUSTOM -> ExportRange.CUSTOM
                            }
                            val data = exportViewModel.loadShareReportData(
                                shareRange, dialogStart, dialogEnd
                            )
                            val symbol = exportState.currencySymbol
                            // v1.2: the share flow now uses the saved report
                            // template (sections, order, filters) and the
                            // colorful multi-page PDF / formatted text, so
                            // Home + Analytics share exactly what the user
                            // customized in Export.
                            val template = exportViewModel.reportTemplate.value
                            when (format) {
                                ShareFormat.PDF -> {
                                    val file = PdfReportGenerator.generateCustomReportPdf(
                                        context = context,
                                        report = data,
                                        template = template,
                                        currencySymbol = symbol
                                    )
                                    when (destination) {
                                        ShareDestination.WHATSAPP -> ShareHelper.shareViaWhatsApp(
                                            context, "${data.title} - ${data.periodLabel}", file
                                        )
                                        ShareDestination.SHEET -> ShareHelper.sharePdf(
                                            context, file, "Share report"
                                        )
                                    }
                                }
                                ShareFormat.TEXT -> {
                                    val text = TextReportFormatter.formatCustomReport(
                                        report = data,
                                        template = template,
                                        currencySymbol = symbol
                                    )
                                    when (destination) {
                                        ShareDestination.WHATSAPP -> ShareHelper.shareViaWhatsApp(
                                            context, text, null
                                        )
                                        ShareDestination.SHEET -> ShareHelper.shareText(
                                            context, text, "Share report"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            )
        }
        // v1.2: full-screen customize overlay (Dialog so it draws above the
        // NavHost regardless of composition order).
        if (showShareCustomize) {
            Dialog(
                onDismissRequest = { showShareCustomize = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ShareCustomizeScreen(exportViewModel) { showShareCustomize = false }
                }
            }
        }
        NavHost(
            navController = navController,
            startDestination = Routes.SPLASH,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.SPLASH) {
                SplashScreen(
                    setupComplete = setupState,
                    onFinished = { done -> splashDone = done }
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
            composable(Routes.LOCK) {
                val securityViewModel: SecurityViewModel = viewModel(factory = factory)
                LockScreen(securityViewModel) {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.LOCK) { inclusive = true }
                    }
                }
            }
            composable(Routes.HOME) {
                val homeViewModel: HomeViewModel = viewModel(factory = factory)
                HomeScreen(
                    homeViewModel, displayName, hideBalance = hideBalance,
                    onNavigateToAccounts = { navController.navigate(Routes.ACCOUNTS) },
                    onShareClick = { showShareDialog = true }
                )
            }
            // --- Core finance screens (feature/core-finance) ---
            composable(Routes.TRANSACTIONS) {
                val transactionsViewModel: TransactionsViewModel = viewModel(factory = factory)
                TransactionsScreen(
                    viewModel = transactionsViewModel,
                    onTransactionClick = { id -> navController.navigate(Routes.transactionDetail(id)) }
                )
            }
            composable(
                Routes.TRANSACTION_DETAIL,
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { backStackEntry ->
                val transactionId = backStackEntry.arguments?.getLong("id") ?: 0L
                val detailViewModel: TransactionDetailViewModel = viewModel(factory = factory)
                val formViewModel: TransactionFormViewModel = viewModel(factory = factory)
                TransactionDetailScreen(
                    detailViewModel = detailViewModel,
                    formViewModel = formViewModel,
                    transactionId = transactionId,
                    onBack = { navController.popBackStack() },
                    onDuplicated = { newId -> navController.navigate(Routes.transactionDetail(newId)) }
                )
            }
            composable(Routes.ADD_INCOME) { backStackEntry ->
                val formViewModel: TransactionFormViewModel = viewModel(factory = factory)
                TransactionFormScreen(
                    viewModel = formViewModel,
                    mode = TransactionFormMode.ADD_INCOME,
                    prefillDateMillis = backStackEntry.savedStateHandle.get<Long>("prefillDateMillis"),
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable(Routes.ADD_EXPENSE) { backStackEntry ->
                val formViewModel: TransactionFormViewModel = viewModel(factory = factory)
                TransactionFormScreen(
                    viewModel = formViewModel,
                    mode = TransactionFormMode.ADD_EXPENSE,
                    prefillDateMillis = backStackEntry.savedStateHandle.get<Long>("prefillDateMillis"),
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable(Routes.TRANSFER) {
                val transferViewModel: TransferViewModel = viewModel(factory = factory)
                TransferScreen(
                    viewModel = transferViewModel,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable(Routes.ANALYTICS) {
                val analyticsViewModel: AnalyticsViewModel = viewModel(factory = factory)
                AnalyticsScreen(
                    analyticsViewModel,
                    onShareClick = { showShareDialog = true }
                )
            }
            composable(Routes.NOTES) {
                val notesViewModel: NotesViewModel = viewModel(factory = factory)
                NotesScreen(
                    viewModel = notesViewModel,
                    onNoteClick = { id -> navController.navigate(Routes.noteDetail(id)) },
                    onAddNote = { navController.navigate(Routes.ADD_NOTE) }
                )
            }
            composable(
                Routes.NOTE_DETAIL,
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { backStackEntry ->
                val noteId = backStackEntry.arguments?.getLong("id") ?: 0L
                val notesViewModel: NotesViewModel = viewModel(factory = factory)
                val notesState by notesViewModel.uiState.collectAsState()
                NoteDetailScreen(
                    viewModel = notesViewModel,
                    noteId = noteId,
                    currencySymbol = notesState.currencySymbol,
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate(Routes.noteEdit(id)) }
                )
            }
            composable(Routes.CALENDAR) {
                val calendarViewModel: CalendarViewModel = viewModel(factory = factory)
                CalendarScreen(
                    viewModel = calendarViewModel,
                    onAddIncome = { dayMillis -> navigateWithPrefill(navController, Routes.ADD_INCOME, dayMillis) },
                    onAddExpense = { dayMillis -> navigateWithPrefill(navController, Routes.ADD_EXPENSE, dayMillis) },
                    onAddNote = { dayMillis -> navigateWithPrefill(navController, Routes.ADD_NOTE, dayMillis) },
                    onNoteClick = { id -> navController.navigate(Routes.noteDetail(id)) }
                )
            }
            composable(Routes.ACCOUNTS) {
                val accountsViewModel: AccountsViewModel = viewModel(factory = factory)
                AccountsScreen(
                    viewModel = accountsViewModel,
                    onAccountClick = { id -> navController.navigate(Routes.accountDetail(id)) },
                    onAddAccount = { navController.navigate(Routes.ADD_ACCOUNT) }
                )
            }
            composable(
                Routes.ACCOUNT_DETAIL,
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { backStackEntry ->
                val accountId = backStackEntry.arguments?.getLong("id") ?: 0L
                val accountsViewModel: AccountsViewModel = viewModel(factory = factory)
                AccountDetailScreen(
                    viewModel = accountsViewModel,
                    accountId = accountId,
                    onBack = { navController.popBackStack() },
                    onTransactionClick = { id -> navController.navigate(Routes.transactionDetail(id)) },
                    onDeleted = { navController.popBackStack() }
                )
            }
            // No dedicated Categories screen yet: categories are created and
            // managed from the income/expense form (New Category dialog).
            composable(Routes.CATEGORIES) { ComingSoonScreen("Categories") }
            composable(Routes.BUDGETS) {
                val budgetsViewModel: BudgetsViewModel = viewModel(factory = factory)
                BudgetsScreen(
                    viewModel = budgetsViewModel,
                    onAddBudget = { navController.navigate(Routes.ADD_BUDGET) },
                    onEditBudget = { id -> navController.navigate(Routes.budgetEdit(id)) }
                )
            }
            composable(Routes.GOALS) {
                val goalsViewModel: GoalsViewModel = viewModel(factory = factory)
                GoalsScreen(
                    viewModel = goalsViewModel,
                    onGoalClick = { id -> navController.navigate(Routes.goalDetail(id)) },
                    onAddGoal = { navController.navigate(Routes.ADD_GOAL) }
                )
            }
            composable(
                Routes.GOAL_DETAIL,
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { backStackEntry ->
                val goalId = backStackEntry.arguments?.getLong("id") ?: 0L
                val goalDetailViewModel: GoalDetailViewModel = viewModel(factory = factory)
                LaunchedEffect(goalId) { goalDetailViewModel.loadGoal(goalId) }
                GoalDetailScreen(
                    viewModel = goalDetailViewModel,
                    onBack = { navController.popBackStack() },
                    onEdit = { id -> navController.navigate(Routes.goalEdit(id)) }
                )
            }
            composable(Routes.LOANS) {
                val loansViewModel: LoansViewModel = viewModel(factory = factory)
                LoansScreen(
                    viewModel = loansViewModel,
                    onAddLoan = { navController.navigate(Routes.ADD_LOAN) },
                    onEditLoan = { id -> navController.navigate(Routes.loanEdit(id)) }
                )
            }
            composable(Routes.REMINDERS) {
                val remindersViewModel: RemindersViewModel = viewModel(factory = factory)
                RemindersScreen(
                    viewModel = remindersViewModel,
                    onAddReminder = { navController.navigate(Routes.ADD_REMINDER) },
                    onEditReminder = { id -> navController.navigate(Routes.reminderEdit(id)) }
                )
            }
            // --- Tools / Export / Backup / Security / Settings / About
            // (feature/tools-settings). ---
            composable(Routes.SEARCH) {
                val searchViewModel: SearchViewModel = viewModel(factory = factory)
                SearchScreen(
                    viewModel = searchViewModel,
                    onBack = { navController.popBackStack() },
                    onTransactionClick = { id ->
                        navController.navigate(Routes.transactionDetail(id))
                    },
                    onNoteClick = { id -> navController.navigate(Routes.noteDetail(id)) },
                    onAccountClick = { id -> navController.navigate(Routes.accountDetail(id)) },
                    onCategoryClick = { navController.navigate(Routes.CATEGORIES) }
                )
            }
            composable(Routes.TOOLS) {
                ToolsScreen(
                    onBack = { navController.popBackStack() },
                    onToolClick = { route -> navController.navigate(route) }
                )
            }
            composable(Routes.TOOL_EXPENSE) {
                val toolsViewModel: ToolsViewModel = viewModel(factory = factory)
                ExpenseCalculatorScreen(toolsViewModel) { navController.popBackStack() }
            }
            composable(Routes.TOOL_INCOME) {
                val toolsViewModel: ToolsViewModel = viewModel(factory = factory)
                IncomeCalculatorScreen(toolsViewModel) { navController.popBackStack() }
            }
            composable(Routes.TOOL_PERCENT) {
                val toolsViewModel: ToolsViewModel = viewModel(factory = factory)
                PercentageCalculatorScreen(toolsViewModel) { navController.popBackStack() }
            }
            composable(Routes.TOOL_SPLIT) {
                val toolsViewModel: ToolsViewModel = viewModel(factory = factory)
                SplitBillScreen(toolsViewModel) { navController.popBackStack() }
            }
            composable(Routes.TOOL_SAVINGS) {
                val toolsViewModel: ToolsViewModel = viewModel(factory = factory)
                SavingsCalculatorScreen(toolsViewModel) { navController.popBackStack() }
            }
            composable(Routes.TOOL_DAILY) {
                val toolsViewModel: ToolsViewModel = viewModel(factory = factory)
                DailySpendingScreen(toolsViewModel) { navController.popBackStack() }
            }
            composable(Routes.TOOL_BUDGET) {
                val toolsViewModel: ToolsViewModel = viewModel(factory = factory)
                MonthlyBudgetScreen(toolsViewModel) { navController.popBackStack() }
            }
            composable(Routes.TOOL_LOAN) {
                val toolsViewModel: ToolsViewModel = viewModel(factory = factory)
                LoanCalculatorScreen(toolsViewModel) { navController.popBackStack() }
            }
            composable(Routes.TOOL_PROFIT) {
                val toolsViewModel: ToolsViewModel = viewModel(factory = factory)
                ProfitLossScreen(toolsViewModel) { navController.popBackStack() }
            }
            composable(Routes.TOOL_DATE) {
                DateCalculatorScreen { navController.popBackStack() }
            }
            composable(Routes.TOOL_CURRENCY) {
                val toolsViewModel: ToolsViewModel = viewModel(factory = factory)
                CurrencyConverterScreen(toolsViewModel) { navController.popBackStack() }
            }
            composable(Routes.TOOL_QUICK) {
                val toolsViewModel: ToolsViewModel = viewModel(factory = factory)
                QuickAmountScreen(toolsViewModel) { navController.popBackStack() }
            }
            composable(Routes.TOOL_BALANCE) {
                val toolsViewModel: ToolsViewModel = viewModel(factory = factory)
                BalanceAdjustmentScreen(toolsViewModel) { navController.popBackStack() }
            }
            composable(Routes.EXPORT) {
                val exportViewModel: ExportViewModel = viewModel(factory = factory)
                ExportScreen(exportViewModel) { navController.popBackStack() }
            }
            composable(Routes.BACKUP) {
                val backupViewModel: BackupViewModel = viewModel(factory = factory)
                BackupScreen(backupViewModel) { navController.popBackStack() }
            }
            composable(Routes.SECURITY) {
                val securityViewModel: SecurityViewModel = viewModel(factory = factory)
                SecurityScreen(securityViewModel) { navController.popBackStack() }
            }
            composable(Routes.SETTINGS) {
                val settingsViewModel: SettingsViewModel = viewModel(factory = factory)
                SettingsScreen(
                    viewModel = settingsViewModel,
                    onBack = { navController.popBackStack() },
                    onNavigate = { route -> navController.navigate(route) },
                    onDataCleared = {
                        navController.navigate(Routes.WELCOME) {
                            popUpTo(Routes.HOME) { inclusive = true }
                        }
                    }
                )
            }
            composable(Routes.ABOUT) {
                AboutScreen { navController.popBackStack() }
            }
            // v1.2: AI Assistant (chat) + provider setup. ViewModels are
            // built by their own factories (Context + database) so the
            // AppViewModelFactory stays untouched.
            composable(Routes.AI_ASSISTANT) {
                val db = DatabaseProvider.get(context)
                val aiViewModel: AiAssistantViewModel = viewModel(
                    factory = AiAssistantViewModelFactory(context, db)
                )
                AiAssistantScreen(
                    viewModel = aiViewModel,
                    onBack = { navController.popBackStack() },
                    onOpenSettings = { navController.navigate(Routes.AI_SETTINGS) }
                )
            }
            composable(Routes.AI_SETTINGS) {
                val aiSettingsViewModel: AiSettingsViewModel = viewModel(
                    factory = AiSettingsViewModelFactory(context)
                )
                AiSettingsScreen(
                    viewModel = aiSettingsViewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.ADD_NOTE) { backStackEntry ->
                val notesViewModel: NotesViewModel = viewModel(factory = factory)
                AddNoteScreen(
                    viewModel = notesViewModel,
                    noteId = null,
                    prefillDateMillis = backStackEntry.savedStateHandle.get<Long>("prefillDateMillis"),
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable(
                Routes.ADD_NOTE_EDIT,
                arguments = listOf(navArgument("noteId") { type = NavType.LongType })
            ) { backStackEntry ->
                val noteId = backStackEntry.arguments?.getLong("noteId") ?: 0L
                val notesViewModel: NotesViewModel = viewModel(factory = factory)
                AddNoteScreen(
                    viewModel = notesViewModel,
                    noteId = noteId,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable(Routes.ADD_ACCOUNT) {
                val accountsViewModel: AccountsViewModel = viewModel(factory = factory)
                AddAccountScreen(
                    viewModel = accountsViewModel,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable(Routes.ADD_CATEGORY) { ComingSoonScreen("Add Category") }
            composable(Routes.ADD_BUDGET) {
                val budgetsViewModel: BudgetsViewModel = viewModel(factory = factory)
                AddBudgetScreen(
                    viewModel = budgetsViewModel,
                    budgetId = null,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable(
                Routes.ADD_BUDGET_EDIT,
                arguments = listOf(navArgument("budgetId") { type = NavType.LongType })
            ) { backStackEntry ->
                val budgetId = backStackEntry.arguments?.getLong("budgetId") ?: 0L
                val budgetsViewModel: BudgetsViewModel = viewModel(factory = factory)
                AddBudgetScreen(
                    viewModel = budgetsViewModel,
                    budgetId = budgetId,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable(Routes.ADD_GOAL) {
                val goalsViewModel: GoalsViewModel = viewModel(factory = factory)
                AddGoalScreen(
                    viewModel = goalsViewModel,
                    goalId = null,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable(
                Routes.ADD_GOAL_EDIT,
                arguments = listOf(navArgument("goalId") { type = NavType.LongType })
            ) { backStackEntry ->
                val goalId = backStackEntry.arguments?.getLong("goalId") ?: 0L
                val goalsViewModel: GoalsViewModel = viewModel(factory = factory)
                AddGoalScreen(
                    viewModel = goalsViewModel,
                    goalId = goalId,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable(Routes.ADD_REMINDER) {
                val remindersViewModel: RemindersViewModel = viewModel(factory = factory)
                AddReminderScreen(
                    viewModel = remindersViewModel,
                    reminderId = null,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable(
                Routes.ADD_REMINDER_EDIT,
                arguments = listOf(navArgument("reminderId") { type = NavType.LongType })
            ) { backStackEntry ->
                val reminderId = backStackEntry.arguments?.getLong("reminderId") ?: 0L
                val remindersViewModel: RemindersViewModel = viewModel(factory = factory)
                AddReminderScreen(
                    viewModel = remindersViewModel,
                    reminderId = reminderId,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable(Routes.ADD_LOAN) {
                val loansViewModel: LoansViewModel = viewModel(factory = factory)
                AddLoanScreen(
                    viewModel = loansViewModel,
                    loanId = null,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }
            composable(
                Routes.ADD_LOAN_EDIT,
                arguments = listOf(navArgument("loanId") { type = NavType.LongType })
            ) { backStackEntry ->
                val loanId = backStackEntry.arguments?.getLong("loanId") ?: 0L
                val loansViewModel: LoansViewModel = viewModel(factory = factory)
                AddLoanScreen(
                    viewModel = loansViewModel,
                    loanId = loanId,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() }
                )
            }
        }
    }
    }
}

/**
 * Floating glowing-glass bottom navigation. Same destinations and routes
 * as the old NavigationBar — only the visuals changed: a translucent
 * bar with a gradient border, a pill highlight on the selected item,
 * and a big glowing gradient "+" button in the centre.
 */
@Composable
private fun GlassBottomNav(
    currentRoute: String?,
    onTabClick: (String) -> Unit,
    onAddClick: () -> Unit
) {
    val barShape = RoundedCornerShape(28.dp)
    val primary = MaterialTheme.colorScheme.primary
    val borderBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = 0.35f),
            primary.copy(alpha = 0.45f),
            Color.White.copy(alpha = 0.10f)
        )
    )
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 16.dp,
                    shape = barShape,
                    ambientColor = primary.copy(alpha = 0.4f),
                    spotColor = primary.copy(alpha = 0.4f)
                )
                .background(
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                    barShape
                )
                .border(1.dp, borderBrush, barShape)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            GlassNavItem(
                selected = currentRoute == Routes.HOME,
                icon = Icons.Filled.Home,
                label = "Home",
                contentDescription = "Home",
                onClick = { onTabClick(Routes.HOME) }
            )
            GlassNavItem(
                selected = currentRoute == Routes.TRANSACTIONS,
                icon = Icons.Filled.Receipt,
                label = "Transactions",
                contentDescription = "Transactions",
                onClick = { onTabClick(Routes.TRANSACTIONS) }
            )
            // Centre Add button: open the chooser sheet.
            Box(
                Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .shadow(
                            elevation = 14.dp,
                            shape = CircleShape,
                            ambientColor = Color(0xFFFF2E9A).copy(alpha = 0.55f),
                            spotColor = Color(0xFF7B2FFF).copy(alpha = 0.55f)
                        )
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF1E5BFF), Color(0xFF7B2FFF), Color(0xFFFF2E9A))
                            ),
                            CircleShape
                        )
                        .border(1.5.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                        .clip(CircleShape)
                        .clickable(onClick = onAddClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = "Add",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            GlassNavItem(
                selected = currentRoute == Routes.ANALYTICS,
                icon = Icons.Filled.Analytics,
                label = "Analysis",
                contentDescription = "Analysis",
                onClick = { onTabClick(Routes.ANALYTICS) }
            )
            GlassNavItem(
                selected = currentRoute == Routes.NOTES,
                icon = Icons.Filled.Note,
                label = "Notes",
                contentDescription = "Notes",
                onClick = { onTabClick(Routes.NOTES) }
            )
        }
    }
}

@Composable
private fun RowScope.GlassNavItem(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    contentDescription: String,
    onClick: () -> Unit
) {
    val pillShape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(pillShape)
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                else Color.Transparent,
                pillShape
            )
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
    }
}

/**
 * Navigates to [route] and stores the chosen day on the new destination's
 * SavedStateHandle so the target screen can prefill its date. Best-effort:
 * the Add Income / Add Expense screens (another scope) must read
 * "prefillDateMillis" themselves; Add Note already does.
 */
private fun navigateWithPrefill(navController: NavHostController, route: String, dayMillis: Long) {
    navController.navigate(route)
    runCatching {
        navController.getBackStackEntry(route).savedStateHandle["prefillDateMillis"] = dayMillis
    }
}
