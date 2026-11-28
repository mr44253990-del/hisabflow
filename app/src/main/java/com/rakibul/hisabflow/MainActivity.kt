package com.rakibul.hisabflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import com.rakibul.hisabflow.backup.BackupManager
import kotlinx.coroutines.launch
import com.rakibul.hisabflow.data.database.DatabaseProvider
import com.rakibul.hisabflow.data.repository.AccountRepository
import com.rakibul.hisabflow.data.repository.BudgetRepository
import com.rakibul.hisabflow.data.repository.CategoryRepository
import com.rakibul.hisabflow.data.repository.GoalRepository
import com.rakibul.hisabflow.data.repository.LoanRepository
import com.rakibul.hisabflow.data.repository.NoteRepository
import com.rakibul.hisabflow.data.repository.ReminderRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.data.repository.TransactionRepository
import com.rakibul.hisabflow.ui.navigation.HisabFlowNavHost
import com.rakibul.hisabflow.ui.theme.HisabFlowTheme
import com.rakibul.hisabflow.ui.viewmodel.AppViewModelFactory
import com.rakibul.hisabflow.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Manual DI (no Hilt): one database, repositories built on top.
        val db = DatabaseProvider.get(this)
        val settingsRepository = SettingsRepository(this, db.settingsDao(), db.userProfileDao())
        val transactionRepository = TransactionRepository(db.transactionDao())
        val accountRepository = AccountRepository(db.accountDao(), db.transactionDao())
        val categoryRepository = CategoryRepository(db.categoryDao(), db.accountDao())
        val budgetRepository = BudgetRepository(db.budgetDao())
        val goalRepository = GoalRepository(db.goalDao())
        val loanRepository = LoanRepository(db.loanDao())
        val noteRepository = NoteRepository(db.noteDao())
        val reminderRepository = ReminderRepository(db.reminderDao())

        val factory = AppViewModelFactory(
            settingsRepository, transactionRepository, accountRepository, categoryRepository,
            budgetRepository, goalRepository, loanRepository, noteRepository, reminderRepository,
            db, applicationContext
        )
        val mainViewModel = ViewModelProvider(this, factory)[MainViewModel::class.java]

        // Daily auto local backup (only writes when the toggle in Settings
        // is on and no auto backup exists for today yet).
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching { BackupManager(applicationContext, db).runAutoBackupIfDue() }
        }

        setContent {
            val themeName by mainViewModel.theme.collectAsState()
            HisabFlowTheme(themeName = themeName, darkTheme = isSystemInDarkTheme()) {
                HisabFlowNavHost(factory = factory, mainViewModel = mainViewModel)
            }
        }
    }
}
