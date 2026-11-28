package com.rakibul.hisabflow.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rakibul.hisabflow.data.ai.AiChatRepository
import com.rakibul.hisabflow.data.ai.AiConfig
import com.rakibul.hisabflow.data.ai.AiProvider
import com.rakibul.hisabflow.data.ai.AiSecureStore
import com.rakibul.hisabflow.data.ai.CloudAiClient
import com.rakibul.hisabflow.data.ai.FinanceContextBuilder
import com.rakibul.hisabflow.data.ai.LocalMoneyParser
import com.rakibul.hisabflow.data.ai.OpenRouterModel
import com.rakibul.hisabflow.data.ai.ParsedEntry
import com.rakibul.hisabflow.data.ai.ReplySource
import com.rakibul.hisabflow.data.database.HisabFlowDatabase
import com.rakibul.hisabflow.data.database.entity.Account
import com.rakibul.hisabflow.data.database.entity.Category
import com.rakibul.hisabflow.data.database.entity.FinancialNote
import com.rakibul.hisabflow.data.database.entity.Transaction
import com.rakibul.hisabflow.data.repository.AccountRepository
import com.rakibul.hisabflow.data.repository.BudgetRepository
import com.rakibul.hisabflow.data.repository.CategoryRepository
import com.rakibul.hisabflow.data.repository.GoalRepository
import com.rakibul.hisabflow.data.repository.NoteRepository
import com.rakibul.hisabflow.data.repository.SettingsRepository
import com.rakibul.hisabflow.data.repository.TransactionRepository
import com.rakibul.hisabflow.util.formatMoney
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * One entry in the editable preview list. The user can change type,
 * amount, category and title before tapping "Add all" — nothing is
 * inserted into Room until then.
 */
data class EditableEntry(
    val id: Int,
    val type: String, // INCOME / EXPENSE
    val amountMinor: Long,
    val amountText: String, // Taka, e.g. "500" / "1234.56"
    val categoryName: String?,
    val title: String,
    val note: String,
    val dateEpochMillis: Long,
    val asNote: Boolean = false,
    val categoryUncertain: Boolean = false
)

data class AiChatUiState(
    val config: AiConfig = AiConfig(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val selectedAccountId: Long? = null,
    val pendingEntries: List<EditableEntry> = emptyList(),
    val pendingSourceLabel: String = "",
    val isThinking: Boolean = false,
    val statusMessage: String? = null
)

/**
 * AI Assistant chat / agent (Agent D, HisabFlow v1.2).
 *
 * Flow for every user message:
 * 1. Save the user message to Room (AI chat history).
 * 2. Question about real data? -> compute aggregates LOCALLY from Room;
 *    if a cloud provider is configured, the cloud only phrases the
 *    already-computed answer (it receives aggregates, never history).
 *    Offline -> the local templated answer.
 * 3. Otherwise parse entries: cloud first when a key is saved (with a
 *    local-parser fallback on any cloud failure), local parser only when
 *    there is no key. Every reply is labelled "Local parser" or
 *    "Cloud model (provider — model)".
 * 4. Parsed entries appear as an EDITABLE preview; "Add all" inserts each
 *    one as a real Transaction (note-only entries as FinancialNote).
 * 5. Ambiguous input (no amount / unknown category) -> a clarifying
 *    question instead of a guess.
 */
class AiAssistantViewModel(
    private val secureStore: AiSecureStore,
    private val cloudClient: CloudAiClient,
    private val chatRepository: AiChatRepository,
    private val transactionRepository: TransactionRepository,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val noteRepository: NoteRepository,
    private val contextBuilder: FinanceContextBuilder,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val messages: Flow<List<com.rakibul.hisabflow.data.database.entity.AiChatMessage>> =
        chatRepository.getAll()

    private val _uiState = MutableStateFlow(AiChatUiState())
    val uiState: StateFlow<AiChatUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            _uiState.update { it.copy(config = secureStore.loadConfig()) }
        }
        viewModelScope.launch {
            accountRepository.getActive().collect { accounts ->
                val defaultId = settingsRepository.appSettings.first()?.defaultAccountId
                _uiState.update { state ->
                    state.copy(
                        accounts = accounts,
                        selectedAccountId = state.selectedAccountId
                            ?: accounts.firstOrNull { it.id == defaultId }?.id
                            ?: accounts.firstOrNull()?.id
                    )
                }
            }
        }
        viewModelScope.launch {
            categoryRepository.getAll().collect { cats ->
                _uiState.update { it.copy(categories = cats) }
            }
        }
    }

    fun refreshConfig() {
        viewModelScope.launch {
            _uiState.update { it.copy(config = secureStore.loadConfig()) }
        }
    }

    fun selectAccount(accountId: Long) {
        _uiState.update { it.copy(selectedAccountId = accountId) }
    }

    fun dismissStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun clearPending() {
        _uiState.update { it.copy(pendingEntries = emptyList(), pendingSourceLabel = "") }
    }

    fun updatePendingEntry(updated: EditableEntry) {
        _uiState.update { state ->
            state.copy(pendingEntries = state.pendingEntries.map { if (it.id == updated.id) updated else it })
        }
    }

    fun removePendingEntry(id: Int) {
        _uiState.update { state ->
            state.copy(pendingEntries = state.pendingEntries.filterNot { it.id == id })
        }
    }

    /** Inserts every preview entry as a real transaction / note. */
    fun addAllPending() {
        val entries = _uiState.value.pendingEntries
        if (entries.isEmpty()) return
        val accountId = _uiState.value.selectedAccountId
        if (accountId == null) {
            _uiState.update { it.copy(statusMessage = "No account available. Add an account first.") }
            return
        }
        viewModelScope.launch {
            var inserted = 0
            var skipped = 0
            val sourceLabel = _uiState.value.pendingSourceLabel
            val categories = categoryRepository.getAll().first()
            for (entry in entries) {
                try {
                    if (entry.asNote) {
                        noteRepository.add(
                            FinancialNote(
                                title = entry.title.ifBlank { "Note" },
                                body = entry.note,
                                dateEpochMillis = entry.dateEpochMillis
                            )
                        )
                    } else {
                        val amount = parseTakaToMinor(entry.amountText) ?: run { skipped++; continue }
                        if (amount <= 0) { skipped++; continue }
                        val categoryId = entry.categoryName?.let { name ->
                            categories.firstOrNull {
                                it.name.equals(name, ignoreCase = true) && it.type == entry.type
                            }?.id
                                ?: categories.firstOrNull {
                                    it.name.equals(name, ignoreCase = true)
                                }?.id
                        }
                        transactionRepository.add(
                            Transaction(
                                type = entry.type,
                                amountMinor = amount,
                                title = entry.title.ifBlank { entry.categoryName ?: "Entry" },
                                categoryId = categoryId,
                                accountId = accountId,
                                dateEpochMillis = entry.dateEpochMillis,
                                description = entry.note
                            )
                        )
                    }
                    inserted++
                } catch (e: Exception) {
                    skipped++
                }
            }
            _uiState.update {
                it.copy(
                    pendingEntries = emptyList(),
                    pendingSourceLabel = "",
                    statusMessage = if (skipped == 0) {
                        "$inserted ${if (inserted == 1) "entry" else "entries"} added."
                    } else {
                        "$inserted added, $skipped skipped (invalid amount)."
                    }
                )
            }
            val source = sourceLabel
            chatRepository.addAssistantMessage(
                if (skipped == 0) "$inserted ${if (inserted == 1) "entry" else "entries"} added to your books."
                else "$inserted added, $skipped skipped.",
                source.ifBlank { ReplySource.LocalParser.label }
            )
        }
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isThinking = true, statusMessage = null) }
            chatRepository.addUserMessage(text)
            try {
                val now = System.currentTimeMillis()
                // 1. Question about real data?
                val question = LocalMoneyParser.detectQuestion(text, now)
                if (question != null) {
                    answerQuestion(question, now)
                    return@launch
                }
                // 2. Parse entries.
                val config = secureStore.loadConfig()
                val apiKey = if (config.hasKey) secureStore.loadApiKey() else null
                if (apiKey.isNullOrBlank()) {
                    parseLocally(text, now, ReplySource.LocalParser)
                } else {
                    parseWithCloud(text, now, config, apiKey)
                }
            } catch (e: Exception) {
                reply(
                    "Something went wrong while processing that. Please try again.",
                    ReplySource.LocalParser.label
                )
            } finally {
                _uiState.update { it.copy(isThinking = false) }
            }
        }
    }

    private suspend fun answerQuestion(
        question: com.rakibul.hisabflow.data.ai.FinanceQuestion,
        now: Long
    ) {
        val localAnswer = contextBuilder.answerQuestion(question, now)
        val config = secureStore.loadConfig()
        val apiKey = if (config.hasKey) secureStore.loadApiKey() else null
        if (apiKey.isNullOrBlank()) {
            reply(localAnswer, ReplySource.LocalParser.label)
            return
        }
        // Cloud only phrases the already-computed answer (aggregates only).
        when (val result = cloudClient.chatAnswerQuestion(
            config, apiKey, question, localAnswer, contextBuilder.build(now)
        )) {
            is CloudAiClient.CloudResult.Success -> {
                val source = ReplySource.Cloud(config.provider, config.effectiveModel())
                reply(result.value.trim(), source.label)
            }
            is CloudAiClient.CloudResult.Failure -> {
                // Never hide the real answer behind a cloud failure.
                reply(
                    "$localAnswer\n(Cloud phrasing unavailable: ${result.message})",
                    ReplySource.LocalParserFallback(result.message).label
                )
            }
        }
    }

    private suspend fun parseLocally(text: String, now: Long, source: ReplySource) {
        val result = LocalMoneyParser.parse(text, now)
        presentParseResult(result, source, text)
    }

    private suspend fun parseWithCloud(
        text: String,
        now: Long,
        config: AiConfig,
        apiKey: String
    ) {
        val summary = contextBuilder.build(now)
        val categoryNames = categoryRepository.getAll().first().map { it.name }
        when (val result = cloudClient.chatParseEntries(config, apiKey, text, summary, categoryNames)) {
            is CloudAiClient.CloudResult.Success -> {
                val entries = cloudClient.parseCloudEntries(result.value, now)
                if (entries == null) {
                    // Cloud replied, but not in the expected JSON: fall back.
                    parseLocally(
                        text, now,
                        ReplySource.LocalParserFallback("cloud reply was not valid JSON")
                    )
                } else if (entries.isEmpty()) {
                    // Cloud found no entries: double-check locally before giving up.
                    val local = LocalMoneyParser.parse(text, now)
                    if (local.entries.isNotEmpty()) {
                        presentParseResult(
                            local,
                            ReplySource.LocalParserFallback("cloud found no entries"),
                            text
                        )
                    } else {
                        reply(
                            "I could not find any money entry in that message. " +
                                "Try like: \"আজ ৫০০ টাকা খাবারে খরচ হয়েছে\"।",
                            ReplySource.Cloud(config.provider, config.effectiveModel()).label
                        )
                    }
                } else {
                    presentEntries(
                        entries,
                        ReplySource.Cloud(config.provider, config.effectiveModel())
                    )
                }
            }
            is CloudAiClient.CloudResult.Failure -> {
                parseLocally(text, now, ReplySource.LocalParserFallback(result.message))
            }
        }
    }

    private suspend fun presentParseResult(
        result: com.rakibul.hisabflow.data.ai.ParseResult,
        source: ReplySource,
        originalText: String
    ) {
        if (result.entries.isNotEmpty()) {
            presentEntries(result.entries, source)
            if (result.clarifications.isNotEmpty()) {
                reply(result.clarifications.joinToString("\n"), source.label)
            }
            return
        }
        val clarification = result.clarifications.firstOrNull()
            ?: "I could not find any money entry in that message."
        reply(clarification, source.label)
    }

    private suspend fun presentEntries(entries: List<ParsedEntry>, source: ReplySource) {
        val editable = entries.mapIndexed { idx, e ->
            EditableEntry(
                id = idx,
                type = e.type,
                amountMinor = e.amountMinor,
                amountText = formatTakaAmount(e.amountMinor),
                categoryName = e.categoryName,
                title = e.title,
                note = e.note,
                dateEpochMillis = e.dateEpochMillis,
                asNote = e.asNote,
                categoryUncertain = e.categoryUncertain
            )
        }
        _uiState.update { it.copy(pendingEntries = editable, pendingSourceLabel = source.label) }
        val count = editable.size
        val total = editable.filter { !it.asNote }.sumOf { it.amountMinor }
        val summaryText = buildString {
            append("I found $count ${if (count == 1) "entry" else "entries"}")
            if (total > 0) append(" — total ${formatMoney(total)}")
            append(". Review them below, edit anything, then tap \"Add all\".")
            if (editable.any { it.categoryUncertain }) {
                append("\nSome categories are uncertain — please check them before adding.")
            }
        }
        reply(summaryText, source.label)
    }

    private suspend fun reply(text: String, sourceLabel: String) {
        chatRepository.addAssistantMessage(text, sourceLabel)
    }

    fun clearHistory() {
        viewModelScope.launch {
            chatRepository.clearAll()
            _uiState.update { it.copy(pendingEntries = emptyList(), pendingSourceLabel = "") }
        }
    }

    private fun formatTakaAmount(minor: Long): String {
        val whole = minor / 100
        val frac = minor % 100
        return if (frac == 0L) whole.toString() else "$whole.${frac.toString().padStart(2, '0')}"
    }

    /** "500" / "1234.56" Taka -> minor units; null when invalid. */
    private fun parseTakaToMinor(text: String): Long? {
        val clean = text.trim().replace(",", "")
        if (clean.isEmpty()) return null
        val parts = clean.split(".")
        if (parts.size > 2) return null
        val whole = parts[0].toLongOrNull() ?: return null
        if (whole < 0) return null
        val fraction = when {
            parts.size == 1 -> 0L
            parts[1].length > 2 -> return null
            parts[1].isEmpty() -> 0L
            else -> {
                val f = parts[1].toLongOrNull() ?: return null
                if (parts[1].length == 1) f * 10 else f
            }
        }
        val minor = whole * 100 + fraction
        return if (minor > 0) minor else null
    }
}

/** Builds [AiAssistantViewModel] from Context + database (no AppViewModelFactory change). */
class AiAssistantViewModelFactory(
    private val context: Context,
    private val database: HisabFlowDatabase
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AiAssistantViewModel::class.java)) {
            val transactionRepository = TransactionRepository(database.transactionDao())
            val accountRepository = AccountRepository(database.accountDao(), database.transactionDao())
            val categoryRepository = CategoryRepository(database.categoryDao(), database.accountDao())
            val budgetRepository = BudgetRepository(database.budgetDao())
            val goalRepository = GoalRepository(database.goalDao())
            val noteRepository = NoteRepository(database.noteDao())
            val settingsRepository =
                SettingsRepository(context, database.settingsDao(), database.userProfileDao())
            val contextBuilder = FinanceContextBuilder(
                transactionRepository, accountRepository, categoryRepository,
                budgetRepository, goalRepository, settingsRepository
            )
            return AiAssistantViewModel(
                AiSecureStore(context),
                CloudAiClient(),
                AiChatRepository(database.aiChatMessageDao()),
                transactionRepository,
                accountRepository,
                categoryRepository,
                noteRepository,
                contextBuilder,
                settingsRepository
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
    }
}

data class AiSettingsUiState(
    val config: AiConfig = AiConfig(),
    val provider: AiProvider = AiProvider.OPENROUTER,
    val model: String = "",
    val baseUrl: String = "",
    val keySaved: Boolean = false,
    val freeModels: List<OpenRouterModel> = emptyList(),
    val modelsSource: String = "", // "Live from OpenRouter" / "Cached" / ""
    val modelsCachedAt: Long = 0L,
    val isLoadingModels: Boolean = false,
    val statusMessage: String? = null
)

/**
 * AI Assistant provider setup (Agent D, HisabFlow v1.2).
 * The API key is shown only as "saved / not saved" — never displayed,
 * never logged. Saving writes provider/model/base URL to plain prefs and
 * the key to EncryptedSharedPreferences.
 */
class AiSettingsViewModel(
    private val secureStore: AiSecureStore,
    private val cloudClient: CloudAiClient
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiSettingsUiState())
    val uiState: StateFlow<AiSettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val config = secureStore.loadConfig()
            val cached = secureStore.loadCachedModels()
            _uiState.update {
                it.copy(
                    config = config,
                    provider = config.provider,
                    model = config.model,
                    baseUrl = config.baseUrl,
                    keySaved = config.hasKey,
                    freeModels = cached,
                    modelsSource = if (cached.isNotEmpty()) "Cached" else "",
                    modelsCachedAt = secureStore.cachedModelsAt()
                )
            }
        }
    }

    fun setProvider(provider: AiProvider) {
        _uiState.update { it.copy(provider = provider, statusMessage = null) }
    }

    fun setModel(model: String) {
        _uiState.update { it.copy(model = model) }
    }

    fun setBaseUrl(baseUrl: String) {
        _uiState.update { it.copy(baseUrl = baseUrl) }
    }

    fun selectFreeModel(modelId: String) {
        _uiState.update {
            it.copy(
                model = modelId,
                statusMessage = "Model selected: $modelId. Tap Save to use it."
            )
        }
    }

    /** Persists provider + model + base URL, and the key (if typed) encrypted. */
    fun save(apiKeyInput: String) {
        viewModelScope.launch {
            val state = _uiState.value
            if (state.provider == AiProvider.CUSTOM && state.baseUrl.isBlank()) {
                _uiState.update { it.copy(statusMessage = "Custom provider needs a base URL.") }
                return@launch
            }
            secureStore.saveConfig(state.provider, state.model, state.baseUrl)
            val typedKey = apiKeyInput.trim()
            if (typedKey.isNotEmpty()) {
                secureStore.saveApiKey(typedKey)
            }
            val config = secureStore.loadConfig()
            _uiState.update {
                it.copy(
                    config = config,
                    keySaved = config.hasKey,
                    statusMessage = if (typedKey.isNotEmpty()) {
                        "Saved. ${state.provider.displayName} is active" +
                            (if (state.model.isNotBlank()) " (${state.model})." else " (default model).")
                    } else if (config.hasKey) {
                        "Saved. Previous key kept — ${state.provider.displayName} is active."
                    } else {
                        "Saved. No API key yet — the local parser will be used."
                    }
                )
            }
        }
    }

    fun clearKey() {
        viewModelScope.launch {
            secureStore.clearApiKey()
            val config = secureStore.loadConfig()
            _uiState.update {
                it.copy(
                    config = config,
                    keySaved = false,
                    statusMessage = "API key cleared. The local parser will be used."
                )
            }
        }
    }

    /** Fetches the OpenRouter model list; falls back to the cache, never a fake list. */
    fun refreshFreeModels() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingModels = true, statusMessage = null) }
            val apiKey = secureStore.loadApiKey()
            if (apiKey.isNullOrBlank()) {
                val cached = secureStore.loadCachedModels()
                _uiState.update {
                    it.copy(
                        isLoadingModels = false,
                        freeModels = cached,
                        modelsSource = if (cached.isNotEmpty()) "Cached" else "",
                        statusMessage = if (cached.isNotEmpty()) {
                            "No API key saved — showing the cached model list."
                        } else {
                            "Save an OpenRouter API key first to load the free model list."
                        }
                    )
                }
                return@launch
            }
            when (val result = cloudClient.fetchOpenRouterFreeModels(apiKey)) {
                is CloudAiClient.CloudResult.Success -> {
                    if (result.value.isEmpty()) {
                        _uiState.update {
                            it.copy(
                                isLoadingModels = false,
                                statusMessage = "OpenRouter returned no free models right now."
                            )
                        }
                    } else {
                        secureStore.saveCachedModels(result.value)
                        _uiState.update {
                            it.copy(
                                isLoadingModels = false,
                                freeModels = result.value,
                                modelsSource = "Live from OpenRouter",
                                modelsCachedAt = System.currentTimeMillis(),
                                statusMessage = "${result.value.size} free models loaded."
                            )
                        }
                    }
                }
                is CloudAiClient.CloudResult.Failure -> {
                    val cached = secureStore.loadCachedModels()
                    _uiState.update {
                        it.copy(
                            isLoadingModels = false,
                            freeModels = cached,
                            modelsSource = if (cached.isNotEmpty()) "Cached" else "",
                            statusMessage = if (cached.isNotEmpty()) {
                                "Could not reach OpenRouter (${result.message}) — showing the cached list."
                            } else {
                                "Could not reach OpenRouter: ${result.message}"
                            }
                        )
                    }
                }
            }
        }
    }

    fun dismissStatus() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}

/** Builds [AiSettingsViewModel] from Context (no AppViewModelFactory change). */
class AiSettingsViewModelFactory(
    private val context: Context
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AiSettingsViewModel::class.java)) {
            return AiSettingsViewModel(AiSecureStore(context), CloudAiClient()) as T
        }
        throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
    }
}
