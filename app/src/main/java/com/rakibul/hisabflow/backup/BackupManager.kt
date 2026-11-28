package com.rakibul.hisabflow.backup

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rakibul.hisabflow.data.database.HisabFlowDatabase
import com.rakibul.hisabflow.data.database.entity.Account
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Human-readable file size, e.g. 12.4 KB. Sizes are bytes (Long), never Double money. */
fun formatFileSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "%.1f KB".format(kb)
    val mb = kb / 1024.0
    return "%.1f MB".format(mb)
}

private val Context.backupHistoryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hisabflow_backup_history"
)

/** One entry in the backup/restore history list (kept in DataStore, not Room). */
data class BackupHistoryEntry(
    val kind: String, // "BACKUP" or "RESTORE"
    val dateEpochMillis: Long,
    val detail: String
)

enum class RestoreMode { REPLACE, MERGE }

/** Result of parsing a backup file. */
sealed class BackupParseResult {
    data class Ok(val data: BackupData) : BackupParseResult()
    data class Invalid(val reason: String) : BackupParseResult()
}

data class BackupData(
    val version: Int,
    val exportedAt: Long,
    val accounts: List<Account>,
    val transactions: List<Transaction>,
    val categories: List<Category>,
    val notes: List<FinancialNote>,
    val budgets: List<Budget>,
    val goals: List<SavingsGoal>,
    val goalContributions: List<GoalContribution>,
    val loans: List<Loan>,
    val debtPayments: List<DebtPayment>,
    val reminders: List<Reminder>,
    val settings: AppSettings?,
    val profile: UserProfile?
)

/**
 * JSON backup / restore. Backup JSON has a version field and one array per
 * table. Restore validates the file first and rejects anything without a
 * version or a missing required array with a clear error.
 */
class BackupManager(
    private val context: Context,
    private val db: HisabFlowDatabase
) {
    companion object {
        const val CURRENT_VERSION = 1
        private val KEY_HISTORY = stringPreferencesKey("backup_history_json")
        private val KEY_AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_local_backup_enabled")
        private val KEY_LAST_AUTO_BACKUP_DAY = stringPreferencesKey("last_auto_backup_day")
        private const val MAX_HISTORY = 20
        const val AUTO_BACKUP_DIR = "auto-backup"
    }

    val history: Flow<List<BackupHistoryEntry>> =
        context.backupHistoryDataStore.data.map { prefs ->
            parseHistory(prefs[KEY_HISTORY])
        }

    /** Daily auto local backup toggle (persisted in DataStore). */
    val autoBackupEnabled: Flow<Boolean> =
        context.backupHistoryDataStore.data.map { it[KEY_AUTO_BACKUP_ENABLED] ?: false }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.backupHistoryDataStore.edit { it[KEY_AUTO_BACKUP_ENABLED] = enabled }
    }

    /**
     * Writes a full JSON backup to app-private storage
     * (filesDir/auto-backup/hisabflow-auto-backup-yyyyMMdd.json) if auto
     * backup is on and no auto backup was written today yet. Returns true
     * when a backup was written. Safe to call on every app start; never
     * throws. Keeps the last 7 daily auto backups and deletes older ones.
     */
    suspend fun runAutoBackupIfDue(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val enabled = context.backupHistoryDataStore.data
                .map { it[KEY_AUTO_BACKUP_ENABLED] ?: false }.first()
            if (!enabled) return@runCatching false
            val today = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
                .format(java.util.Date())
            val lastDay = context.backupHistoryDataStore.data
                .map { it[KEY_LAST_AUTO_BACKUP_DAY] }.first()
            if (lastDay == today) return@runCatching false

            val json = buildBackupJson()
            val dir = java.io.File(context.filesDir, AUTO_BACKUP_DIR).apply { mkdirs() }
            val file = java.io.File(dir, "hisabflow-auto-backup-$today.json")
            file.writeText(json, Charsets.UTF_8)
            context.backupHistoryDataStore.edit { it[KEY_LAST_AUTO_BACKUP_DAY] = today }
            recordHistory(
                BackupHistoryEntry(
                    "AUTO BACKUP", System.currentTimeMillis(),
                    "${file.name} — ${formatFileSize(file.length())}"
                )
            )
            // Keep only the newest 7 daily auto backups.
            dir.listFiles()
                ?.filter { it.name.startsWith("hisabflow-auto-backup-") }
                ?.sortedByDescending { it.name }
                ?.drop(7)
                ?.forEach { it.delete() }
            true
        }.getOrDefault(false)
    }

    suspend fun recordHistory(entry: BackupHistoryEntry) {
        val current = history.first().toMutableList()
        current.add(0, entry)
        val trimmed = current.take(MAX_HISTORY)
        val json = JSONArray().apply {
            trimmed.forEach { e ->
                put(JSONObject().apply {
                    put("kind", e.kind)
                    put("date", e.dateEpochMillis)
                    put("detail", e.detail)
                })
            }
        }.toString()
        context.backupHistoryDataStore.edit { it[KEY_HISTORY] = json }
    }

    private fun parseHistory(json: String?): List<BackupHistoryEntry> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                BackupHistoryEntry(
                    kind = o.optString("kind"),
                    dateEpochMillis = o.optLong("date"),
                    detail = o.optString("detail")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun buildBackupJson(): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("version", CURRENT_VERSION)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("accounts", JSONArray(db.accountDao().getAll().first().map { it.toJson() }))
        root.put("transactions", JSONArray(db.transactionDao().getAll().first().map { it.toJson() }))
        root.put("categories", JSONArray(db.categoryDao().getAll().first().map { it.toJson() }))
        root.put("notes", JSONArray(db.noteDao().getAll().first().map { it.toJson() }))
        root.put("budgets", JSONArray(db.budgetDao().getAll().first().map { it.toJson() }))
        root.put("goals", JSONArray(db.goalDao().getAllGoals().first().map { it.toJson() }))
        val contributions = db.goalDao().getAllGoals().first()
            .flatMap { db.goalDao().getContributions(it.id).first() }
        root.put("goalContributions", JSONArray(contributions.map { it.toJson() }))
        root.put("loans", JSONArray(db.loanDao().getAll().first().map { it.toJson() }))
        val payments = db.loanDao().getAll().first()
            .flatMap { db.loanDao().getPayments(it.id).first() }
        root.put("debtPayments", JSONArray(payments.map { it.toJson() }))
        root.put("reminders", JSONArray(db.reminderDao().getAll().first().map { it.toJson() }))
        db.settingsDao().getSettingsOnce()?.let { root.put("settings", it.toJson()) }
        db.userProfileDao().getProfileOnce()?.let { root.put("profile", it.toJson()) }
        root.toString(2)
    }

    fun parseBackup(jsonText: String): BackupParseResult {
        val root = try {
            JSONObject(jsonText)
        } catch (_: Exception) {
            return BackupParseResult.Invalid("Invalid or corrupt backup: not valid JSON.")
        }
        if (!root.has("version")) {
            return BackupParseResult.Invalid("Invalid or corrupt backup: missing version field.")
        }
        val version = root.optInt("version", -1)
        if (version != CURRENT_VERSION) {
            return BackupParseResult.Invalid(
                "Invalid or corrupt backup: unsupported version $version (expected $CURRENT_VERSION)."
            )
        }
        val required = listOf(
            "accounts", "transactions", "categories", "notes",
            "budgets", "goals", "loans", "reminders"
        )
        for (key in required) {
            if (!root.has(key) || root.optJSONArray(key) == null) {
                return BackupParseResult.Invalid(
                    "Invalid or corrupt backup: missing required data \"$key\"."
                )
            }
        }
        return try {
            BackupParseResult.Ok(
                BackupData(
                    version = version,
                    exportedAt = root.optLong("exportedAt", 0L),
                    accounts = root.getJSONArray("accounts").toAccountList(),
                    transactions = root.getJSONArray("transactions").toTransactionList(),
                    categories = root.getJSONArray("categories").toCategoryList(),
                    notes = root.getJSONArray("notes").toNoteList(),
                    budgets = root.getJSONArray("budgets").toBudgetList(),
                    goals = root.getJSONArray("goals").toGoalList(),
                    goalContributions = root.optJSONArray("goalContributions")
                        ?.toGoalContributionList() ?: emptyList(),
                    loans = root.getJSONArray("loans").toLoanList(),
                    debtPayments = root.optJSONArray("debtPayments")
                        ?.toDebtPaymentList() ?: emptyList(),
                    reminders = root.getJSONArray("reminders").toReminderList(),
                    settings = root.optJSONObject("settings")?.toAppSettings(),
                    profile = root.optJSONObject("profile")?.toUserProfile()
                )
            )
        } catch (_: Exception) {
            BackupParseResult.Invalid("Invalid or corrupt backup: data could not be read.")
        }
    }

    /**
     * Restores [data]. REPLACE wipes every table first; MERGE adds the backup
     * rows as new records (new ids) and keeps existing data.
     */
    suspend fun restore(data: BackupData, mode: RestoreMode) = withContext(Dispatchers.IO) {
        if (mode == RestoreMode.REPLACE) {
            db.clearAllTables()
        }
        val fresh = mode == RestoreMode.MERGE
        data.accounts.forEach { db.accountDao().insert(if (fresh) it.copy(id = 0L) else it) }
        data.categories.forEach { db.categoryDao().insert(if (fresh) it.copy(id = 0L) else it) }
        data.transactions.forEach {
            db.transactionDao().insert(if (fresh) it.copy(id = 0L) else it)
        }
        data.notes.forEach { db.noteDao().insert(if (fresh) it.copy(id = 0L) else it) }
        data.budgets.forEach { db.budgetDao().insert(if (fresh) it.copy(id = 0L) else it) }
        data.goals.forEach { db.goalDao().insertGoal(if (fresh) it.copy(id = 0L) else it) }
        // Contributions/payments reference goal/loan ids, so on merge they are
        // skipped (their parents got new ids); on replace ids are preserved.
        if (!fresh) {
            data.goalContributions.forEach { db.goalDao().insertContribution(it) }
            data.loans.forEach { db.loanDao().insertLoan(it) }
            data.debtPayments.forEach { db.loanDao().insertPayment(it) }
        } else {
            data.loans.forEach { db.loanDao().insertLoan(it.copy(id = 0L)) }
        }
        data.reminders.forEach { db.reminderDao().insert(if (fresh) it.copy(id = 0L) else it) }
        data.settings?.let { db.settingsDao().insert(it) }
        data.profile?.let { db.userProfileDao().insert(it) }
    }

    fun summarize(data: BackupData): String =
        "${data.accounts.size} accounts, ${data.transactions.size} transactions, " +
            "${data.categories.size} categories, ${data.notes.size} notes, " +
            "${data.budgets.size} budgets, ${data.goals.size} goals, " +
            "${data.loans.size} loans, ${data.reminders.size} reminders"

    // ---- JSON mapping (one function per entity, fields mirror the entities) ----

    private fun Account.toJson() = JSONObject().apply {
        put("id", id); put("name", name); put("type", type)
        put("openingBalanceMinor", openingBalanceMinor); put("colorArgb", colorArgb)
        put("iconKey", iconKey); put("archived", archived); put("createdAt", createdAt)
    }

    private fun Transaction.toJson() = JSONObject().apply {
        put("id", id); put("type", type); put("amountMinor", amountMinor)
        put("title", title); put("categoryId", categoryId ?: JSONObject.NULL)
        put("subCategory", subCategory ?: JSONObject.NULL)
        put("accountId", accountId); put("toAccountId", toAccountId ?: JSONObject.NULL)
        put("dateEpochMillis", dateEpochMillis); put("description", description)
        put("paymentMethod", paymentMethod); put("merchant", merchant)
        put("reference", reference)
        put("attachmentUri", attachmentUri ?: JSONObject.NULL)
        put("deletedAt", deletedAt ?: JSONObject.NULL); put("createdAt", createdAt)
    }

    private fun Category.toJson() = JSONObject().apply {
        put("id", id); put("name", name); put("type", type)
        put("iconKey", iconKey); put("colorArgb", colorArgb); put("isDefault", isDefault)
    }

    private fun FinancialNote.toJson() = JSONObject().apply {
        put("id", id); put("title", title); put("body", body)
        put("dateEpochMillis", dateEpochMillis); put("category", category)
        put("tagsCsv", tagsCsv)
        put("amountMinor", amountMinor ?: JSONObject.NULL)
        put("accountId", accountId ?: JSONObject.NULL)
        put("pinned", pinned); put("favorite", favorite); put("colorArgb", colorArgb)
        put("archived", archived); put("createdAt", createdAt)
    }

    private fun Budget.toJson() = JSONObject().apply {
        put("id", id); put("categoryId", categoryId)
        put("monthKey", monthKey); put("limitMinor", limitMinor)
    }

    private fun SavingsGoal.toJson() = JSONObject().apply {
        put("id", id); put("name", name); put("targetMinor", targetMinor)
        put("colorArgb", colorArgb); put("iconKey", iconKey); put("startDate", startDate)
        put("targetDate", targetDate ?: JSONObject.NULL); put("description", description)
    }

    private fun GoalContribution.toJson() = JSONObject().apply {
        put("id", id); put("goalId", goalId); put("amountMinor", amountMinor)
        put("accountId", accountId ?: JSONObject.NULL)
        put("dateEpochMillis", dateEpochMillis); put("note", note)
    }

    private fun Loan.toJson() = JSONObject().apply {
        put("id", id); put("personName", personName); put("kind", kind)
        put("amountMinor", amountMinor); put("dateEpochMillis", dateEpochMillis)
        put("dueDate", dueDate ?: JSONObject.NULL); put("description", description)
    }

    private fun DebtPayment.toJson() = JSONObject().apply {
        put("id", id); put("loanId", loanId); put("amountMinor", amountMinor)
        put("dateEpochMillis", dateEpochMillis); put("note", note)
    }

    private fun Reminder.toJson() = JSONObject().apply {
        put("id", id); put("title", title); put("amountMinor", amountMinor)
        put("dateEpochMillis", dateEpochMillis); put("repeat", repeat)
        put("description", description); put("done", done)
    }

    private fun AppSettings.toJson() = JSONObject().apply {
        put("id", id); put("language", language); put("dateFormat", dateFormat)
        put("timeFormat", timeFormat); put("firstDayOfWeek", firstDayOfWeek)
        put("theme", theme); put("accentArgb", accentArgb); put("glassStrength", glassStrength)
        put("animationLevel", animationLevel)
        put("defaultAccountId", defaultAccountId ?: JSONObject.NULL)
        put("notificationsEnabled", notificationsEnabled)
        put("pinHash", pinHash ?: JSONObject.NULL)
        put("pinSalt", pinSalt ?: JSONObject.NULL)
        put("biometricEnabled", biometricEnabled); put("hideBalance", hideBalance)
        put("autoLockMinutes", autoLockMinutes)
        put("dashboardSectionsCsv", dashboardSectionsCsv)
    }

    private fun UserProfile.toJson() = JSONObject().apply {
        put("id", id); put("name", name); put("currencyCode", currencyCode)
        put("initialBalanceMinor", initialBalanceMinor)
        put("startDateEpoch", startDateEpoch)
        put("defaultAccountId", defaultAccountId ?: JSONObject.NULL)
        put("theme", theme)
    }

    private fun JSONObject.optLongOrNull(key: String): Long? =
        if (isNull(key)) null else optLong(key)

    private fun JSONArray.toAccountList() = (0 until length()).map { i ->
        val o = getJSONObject(i)
        Account(
            id = o.optLong("id"), name = o.optString("name"), type = o.optString("type"),
            openingBalanceMinor = o.optLong("openingBalanceMinor"),
            colorArgb = o.optInt("colorArgb"), iconKey = o.optString("iconKey", "wallet"),
            archived = o.optBoolean("archived"), createdAt = o.optLong("createdAt")
        )
    }

    private fun JSONArray.toTransactionList() = (0 until length()).map { i ->
        val o = getJSONObject(i)
        Transaction(
            id = o.optLong("id"), type = o.optString("type"),
            amountMinor = o.optLong("amountMinor"), title = o.optString("title"),
            categoryId = o.optLongOrNull("categoryId"),
            subCategory = if (o.isNull("subCategory")) null else o.optString("subCategory"),
            accountId = o.optLong("accountId"),
            toAccountId = o.optLongOrNull("toAccountId"),
            dateEpochMillis = o.optLong("dateEpochMillis"),
            description = o.optString("description"),
            paymentMethod = o.optString("paymentMethod"),
            merchant = o.optString("merchant"), reference = o.optString("reference"),
            attachmentUri = if (o.isNull("attachmentUri")) null else o.optString("attachmentUri"),
            deletedAt = o.optLongOrNull("deletedAt"),
            createdAt = o.optLong("createdAt")
        )
    }

    private fun JSONArray.toCategoryList() = (0 until length()).map { i ->
        val o = getJSONObject(i)
        Category(
            id = o.optLong("id"), name = o.optString("name"), type = o.optString("type"),
            iconKey = o.optString("iconKey", "tag"), colorArgb = o.optInt("colorArgb"),
            isDefault = o.optBoolean("isDefault")
        )
    }

    private fun JSONArray.toNoteList() = (0 until length()).map { i ->
        val o = getJSONObject(i)
        FinancialNote(
            id = o.optLong("id"), title = o.optString("title"), body = o.optString("body"),
            dateEpochMillis = o.optLong("dateEpochMillis"),
            category = o.optString("category"), tagsCsv = o.optString("tagsCsv"),
            amountMinor = o.optLongOrNull("amountMinor"),
            accountId = o.optLongOrNull("accountId"),
            pinned = o.optBoolean("pinned"), favorite = o.optBoolean("favorite"),
            colorArgb = o.optInt("colorArgb"), archived = o.optBoolean("archived"),
            createdAt = o.optLong("createdAt")
        )
    }

    private fun JSONArray.toBudgetList() = (0 until length()).map { i ->
        val o = getJSONObject(i)
        Budget(
            id = o.optLong("id"), categoryId = o.optLong("categoryId"),
            monthKey = o.optString("monthKey"), limitMinor = o.optLong("limitMinor")
        )
    }

    private fun JSONArray.toGoalList() = (0 until length()).map { i ->
        val o = getJSONObject(i)
        SavingsGoal(
            id = o.optLong("id"), name = o.optString("name"),
            targetMinor = o.optLong("targetMinor"), colorArgb = o.optInt("colorArgb"),
            iconKey = o.optString("iconKey", "target"),
            startDate = o.optLong("startDate"),
            targetDate = o.optLongOrNull("targetDate"),
            description = o.optString("description")
        )
    }

    private fun JSONArray.toGoalContributionList() = (0 until length()).map { i ->
        val o = getJSONObject(i)
        GoalContribution(
            id = o.optLong("id"), goalId = o.optLong("goalId"),
            amountMinor = o.optLong("amountMinor"),
            accountId = o.optLongOrNull("accountId"),
            dateEpochMillis = o.optLong("dateEpochMillis"), note = o.optString("note")
        )
    }

    private fun JSONArray.toLoanList() = (0 until length()).map { i ->
        val o = getJSONObject(i)
        Loan(
            id = o.optLong("id"), personName = o.optString("personName"),
            kind = o.optString("kind"), amountMinor = o.optLong("amountMinor"),
            dateEpochMillis = o.optLong("dateEpochMillis"),
            dueDate = o.optLongOrNull("dueDate"), description = o.optString("description")
        )
    }

    private fun JSONArray.toDebtPaymentList() = (0 until length()).map { i ->
        val o = getJSONObject(i)
        DebtPayment(
            id = o.optLong("id"), loanId = o.optLong("loanId"),
            amountMinor = o.optLong("amountMinor"),
            dateEpochMillis = o.optLong("dateEpochMillis"), note = o.optString("note")
        )
    }

    private fun JSONArray.toReminderList() = (0 until length()).map { i ->
        val o = getJSONObject(i)
        Reminder(
            id = o.optLong("id"), title = o.optString("title"),
            amountMinor = o.optLong("amountMinor"),
            dateEpochMillis = o.optLong("dateEpochMillis"),
            repeat = o.optString("repeat", "NONE"),
            description = o.optString("description"), done = o.optBoolean("done")
        )
    }

    private fun JSONObject.toAppSettings() = AppSettings(
        id = 1, language = optString("language", "en"),
        dateFormat = optString("dateFormat", "dd MMM yyyy"),
        timeFormat = optString("timeFormat", "12h"),
        firstDayOfWeek = optInt("firstDayOfWeek", 0),
        theme = optString("theme", "Midnight Black"),
        accentArgb = optInt("accentArgb", 0xFF7C5CFF.toInt()),
        glassStrength = optDouble("glassStrength", 0.5).toFloat(),
        animationLevel = optString("animationLevel", "full"),
        defaultAccountId = optLongOrNull("defaultAccountId"),
        notificationsEnabled = optBoolean("notificationsEnabled", true),
        pinHash = if (isNull("pinHash")) null else optString("pinHash"),
        pinSalt = if (isNull("pinSalt")) null else optString("pinSalt"),
        biometricEnabled = optBoolean("biometricEnabled"),
        hideBalance = optBoolean("hideBalance"),
        autoLockMinutes = optInt("autoLockMinutes", 0),
        dashboardSectionsCsv = optString("dashboardSectionsCsv", "")
    )

    private fun JSONObject.toUserProfile() = UserProfile(
        id = 1, name = optString("name"), currencyCode = optString("currencyCode", "BDT"),
        initialBalanceMinor = optLong("initialBalanceMinor"),
        startDateEpoch = optLong("startDateEpoch"),
        defaultAccountId = optLongOrNull("defaultAccountId"),
        theme = optString("theme", "Midnight Black")
    )
}
