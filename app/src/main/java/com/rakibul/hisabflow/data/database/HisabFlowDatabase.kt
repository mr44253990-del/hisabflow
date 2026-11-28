package com.rakibul.hisabflow.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.rakibul.hisabflow.data.database.dao.AiChatMessageDao
import com.rakibul.hisabflow.data.database.dao.AccountDao
import com.rakibul.hisabflow.data.database.dao.AppSettingsDao
import com.rakibul.hisabflow.data.database.dao.BudgetDao
import com.rakibul.hisabflow.data.database.dao.CategoryDao
import com.rakibul.hisabflow.data.database.dao.FinancialNoteDao
import com.rakibul.hisabflow.data.database.dao.LoanDao
import com.rakibul.hisabflow.data.database.dao.ReminderDao
import com.rakibul.hisabflow.data.database.dao.SavingsGoalDao
import com.rakibul.hisabflow.data.database.dao.TransactionDao
import com.rakibul.hisabflow.data.database.dao.UserProfileDao
import com.rakibul.hisabflow.data.database.entity.Account
import com.rakibul.hisabflow.data.database.entity.AiChatMessage
import com.rakibul.hisabflow.data.database.entity.AppSettings
import com.rakibul.hisabflow.data.database.entity.Budget
import com.rakibul.hisabflow.data.database.entity.Category
import com.rakibul.hisabflow.data.database.entity.DebtPayment
import com.rakibul.hisabflow.data.database.entity.FinancialNote
import com.rakibul.hisabflow.data.database.entity.GoalContribution
import com.rakibul.hisabflow.data.database.entity.Loan
import com.rakibul.hisabflow.data.database.entity.Reminder
import com.rakibul.hisabflow.data.database.entity.SavingsGoal
import com.rakibul.hisabflow.data.database.entity.Transaction
import com.rakibul.hisabflow.data.database.entity.UserProfile

@Database(
    entities = [
        UserProfile::class,
        Account::class,
        Transaction::class,
        Category::class,
        FinancialNote::class,
        Budget::class,
        SavingsGoal::class,
        GoalContribution::class,
        Reminder::class,
        Loan::class,
        DebtPayment::class,
        AppSettings::class,
        AiChatMessage::class
    ],
    // v2 (Agent D, v1.2): adds ai_chat_messages. A real migration keeps
    // existing user data on upgrade (see DatabaseProvider.MIGRATION_1_2).
    version = 2,
    exportSchema = false
)
abstract class HisabFlowDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun accountDao(): AccountDao
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun noteDao(): FinancialNoteDao
    abstract fun budgetDao(): BudgetDao
    abstract fun goalDao(): SavingsGoalDao
    abstract fun reminderDao(): ReminderDao
    abstract fun loanDao(): LoanDao
    abstract fun settingsDao(): AppSettingsDao
    abstract fun aiChatMessageDao(): AiChatMessageDao
}
