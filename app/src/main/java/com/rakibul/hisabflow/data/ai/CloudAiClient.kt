package com.rakibul.hisabflow.data.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToLong
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

/**
 * Cloud calls for the AI Assistant (Agent D, HisabFlow v1.2).
 *
 * Plain HttpURLConnection — no new networking dependency. Every call runs
 * on Dispatchers.IO (never the main thread) with connect/read timeouts.
 * The API key is sent ONLY as an Authorization header (OpenRouter/Custom)
 * or as the `key` query parameter (Gemini, as Google's API requires) and
 * is NEVER logged — error messages carry status codes only.
 */
class CloudAiClient {

    sealed class CloudResult<out T> {
        data class Success<T>(val value: T) : CloudResult<T>()
        data class Failure(val message: String) : CloudResult<Nothing>()
    }

    /** GET https://openrouter.ai/api/v1/models — free models only. */
    suspend fun fetchOpenRouterFreeModels(apiKey: String): CloudResult<List<OpenRouterModel>> =
        withContext(Dispatchers.IO) {
            val (code, body) = httpGet(
                "https://openrouter.ai/api/v1/models",
                headers = mapOf("Authorization" to "Bearer $apiKey")
            ) ?: return@withContext CloudResult.Failure("No network connection.")
            if (code != 200) {
                return@withContext CloudResult.Failure(
                    when (code) {
                        401 -> "OpenRouter rejected the key (401). Check the saved API key."
                        429 -> "OpenRouter rate limit (429). Try again later."
                        else -> "OpenRouter returned HTTP $code."
                    }
                )
            }
            try {
                val root = MiniJson.parse(body) as? MiniJson.Value.Obj
                    ?: return@withContext CloudResult.Failure("Unexpected OpenRouter response.")
                val data = root.arr("data") ?: return@withContext CloudResult.Failure(
                    "Unexpected OpenRouter response: no model list."
                )
                val models = data.items.mapNotNull { item ->
                    val obj = item as? MiniJson.Value.Obj ?: return@mapNotNull null
                    val id = obj.str("id") ?: return@mapNotNull null
                    val pricing = obj.obj("pricing")
                    OpenRouterModel(
                        id = id,
                        name = obj.str("name") ?: id,
                        promptPrice = pricing?.str("prompt") ?: "",
                        completionPrice = pricing?.str("completion") ?: ""
                    )
                }.filter { it.isFree }
                    .sortedBy { it.id }
                CloudResult.Success(models)
            } catch (e: Exception) {
                CloudResult.Failure("Could not read the OpenRouter model list.")
            }
        }

    /**
     * Asks the cloud model to parse [userText] into entries.
     * [contextSummary] holds aggregates only — never transaction history.
     * Returns the raw reply text on success; the caller parses the JSON.
     */
    suspend fun chatParseEntries(
        config: AiConfig,
        apiKey: String,
        userText: String,
        contextSummary: FinanceContextSummary,
        categoryNames: List<String>
    ): CloudResult<String> = withContext(Dispatchers.IO) {
        val systemPrompt = buildString {
            append("You are a finance assistant for HisabFlow, a Bangladeshi finance app. ")
            append("Parse the user's message (Bengali or English) into money entries. ")
            append("Reply with ONLY a JSON array, no other text. Each item: ")
            append("{\"type\":\"INCOME\" or \"EXPENSE\",\"amount_taka\":number,")
            append("\"category\":\"<one of: ${categoryNames.joinToString(", ")}>\",")
            append("\"date\":\"YYYY-MM-DD\",\"title\":\"short title\",\"note\":\"short note\"}. ")
            append("Use today's date unless the user says otherwise. ")
            append("If the message has no money entry, reply with []. ")
            append("If something is ambiguous, still reply with your best guess and put the doubt in \"note\".\n")
            append(contextSummary.toPromptText())
        }
        when (config.provider) {
            AiProvider.OPENROUTER -> openAiChat(
                url = "https://openrouter.ai/api/v1/chat/completions",
                apiKey = apiKey, model = config.effectiveModel(),
                systemPrompt = systemPrompt, userText = userText,
                extraHeaders = mapOf("HTTP-Referer" to "https://hisabflow.app", "X-Title" to "HisabFlow")
            )
            AiProvider.CUSTOM -> {
                val base = config.baseUrl.trim().trimEnd('/')
                if (base.isEmpty()) {
                    return@withContext CloudResult.Failure("Custom provider needs a base URL.")
                }
                if (config.model.isBlank()) {
                    return@withContext CloudResult.Failure("Custom provider needs a model name.")
                }
                openAiChat(
                    url = "$base/chat/completions",
                    apiKey = apiKey, model = config.model.trim(),
                    systemPrompt = systemPrompt, userText = userText
                )
            }
            AiProvider.GOOGLE -> geminiChat(
                apiKey = apiKey, model = config.effectiveModel(),
                systemPrompt = systemPrompt, userText = userText
            )
        }
    }

    /** Asks the cloud model to phrase an already-computed local answer. */
    suspend fun chatAnswerQuestion(
        config: AiConfig,
        apiKey: String,
        question: FinanceQuestion,
        computedAnswer: String,
        contextSummary: FinanceContextSummary
    ): CloudResult<String> = withContext(Dispatchers.IO) {
        val systemPrompt = buildString {
            append("You are a finance assistant for HisabFlow. Answer the user's question ")
            append("in the SAME language they used (Bengali or English), using ONLY the ")
            append("computed answer below. Do not invent any other numbers.\n")
            append(contextSummary.toPromptText())
        }
        val userText = "Question: ${question.rawText}\nComputed answer: $computedAnswer"
        when (config.provider) {
            AiProvider.OPENROUTER -> openAiChat(
                url = "https://openrouter.ai/api/v1/chat/completions",
                apiKey = apiKey, model = config.effectiveModel(),
                systemPrompt = systemPrompt, userText = userText,
                extraHeaders = mapOf("HTTP-Referer" to "https://hisabflow.app", "X-Title" to "HisabFlow")
            )
            AiProvider.CUSTOM -> {
                val base = config.baseUrl.trim().trimEnd('/')
                if (base.isEmpty() || config.model.isBlank()) {
                    return@withContext CloudResult.Failure("Custom provider needs a base URL and model name.")
                }
                openAiChat(
                    url = "$base/chat/completions",
                    apiKey = apiKey, model = config.model.trim(),
                    systemPrompt = systemPrompt, userText = userText
                )
            }
            AiProvider.GOOGLE -> geminiChat(
                apiKey = apiKey, model = config.effectiveModel(),
                systemPrompt = systemPrompt, userText = userText
            )
        }
    }

    /** OpenAI-compatible /chat/completions (OpenRouter + Custom). */
    private fun openAiChat(
        url: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        userText: String,
        extraHeaders: Map<String, String> = emptyMap()
    ): CloudResult<String> {
        val body = "{\"model\":${jsonStr(model)}," +
            "\"messages\":[" +
            "{\"role\":\"system\",\"content\":${jsonStr(systemPrompt)}}," +
            "{\"role\":\"user\",\"content\":${jsonStr(userText)}}]," +
            "\"temperature\":0.2}"
        val (code, resp) = httpPost(
            url, body,
            headers = mapOf("Authorization" to "Bearer $apiKey") + extraHeaders
        ) ?: return CloudResult.Failure("No network connection.")
        if (code != 200) {
            return CloudResult.Failure(
                when (code) {
                    401 -> "The provider rejected the key (401). Check the saved API key."
                    429 -> "Rate limit (429). Try again later."
                    else -> "Provider returned HTTP $code."
                }
            )
        }
        return try {
            val root = MiniJson.parse(resp) as? MiniJson.Value.Obj
                ?: return CloudResult.Failure("Unexpected provider response.")
            val text = (root.arr("choices")
                ?.items?.firstOrNull() as? MiniJson.Value.Obj)
                ?.obj("message")?.str("content")
            if (text.isNullOrBlank()) CloudResult.Failure("The model returned an empty reply.")
            else CloudResult.Success(text)
        } catch (e: Exception) {
            CloudResult.Failure("Could not read the provider reply.")
        }
    }

    /** Gemini generateContent (key as query parameter, per Google's API). */
    private fun geminiChat(
        apiKey: String,
        model: String,
        systemPrompt: String,
        userText: String
    ): CloudResult<String> {
        val safeModel = model.ifBlank { AiConfig.defaultModelFor(AiProvider.GOOGLE) }
        val encodedKey = java.net.URLEncoder.encode(apiKey, StandardCharsets.UTF_8.name())
        val url =
            "https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent?key=$encodedKey"
        val body = "{\"contents\":[{\"parts\":[" +
            "{\"text\":${jsonStr(systemPrompt)}}," +
            "{\"text\":${jsonStr(userText)}}]}]," +
            "\"generationConfig\":{\"temperature\":0.2}}"
        val (code, resp) = httpPost(url, body) ?: return CloudResult.Failure("No network connection.")
        if (code != 200) {
            return CloudResult.Failure(
                when (code) {
                    400 -> "Gemini rejected the request (400). Check the model name."
                    401, 403 -> "Gemini rejected the key (HTTP $code). Check the saved API key."
                    429 -> "Gemini rate limit (429). Try again later."
                    else -> "Gemini returned HTTP $code."
                }
            )
        }
        return try {
            val root = MiniJson.parse(resp) as? MiniJson.Value.Obj
                ?: return CloudResult.Failure("Unexpected Gemini response.")
            val text = ((root.arr("candidates")
                ?.items?.firstOrNull() as? MiniJson.Value.Obj)
                ?.obj("content")?.arr("parts")
                ?.items?.firstOrNull() as? MiniJson.Value.Obj)
                ?.str("text")
            if (text.isNullOrBlank()) CloudResult.Failure("Gemini returned an empty reply.")
            else CloudResult.Success(text)
        } catch (e: Exception) {
            CloudResult.Failure("Could not read the Gemini reply.")
        }
    }

    /** Parses a cloud reply (JSON array) into entries; null when unparseable. */
    fun parseCloudEntries(replyText: String, nowMillis: Long): List<ParsedEntry>? {
        val json = MiniJson.extractJson(replyText) ?: return null
        return try {
            val root = MiniJson.parse(json) as? MiniJson.Value.Arr ?: return null
            root.items.mapNotNull { item ->
                val obj = item as? MiniJson.Value.Obj ?: return@mapNotNull null
                val amountTaka = (obj.map["amount_taka"] as? MiniJson.Value.Num)?.raw?.toDoubleOrNull()
                    ?: return@mapNotNull null
                if (amountTaka <= 0) return@mapNotNull null
                // Taka -> minor units (round to the nearest paisa).
                val minor = (amountTaka * 100).roundToLong()
                if (minor <= 0) return@mapNotNull null
                val type = obj.str("type")?.uppercase() ?: "EXPENSE"
                val dateStr = obj.str("date")
                val dateMillis = parseIsoDate(dateStr, nowMillis)
                ParsedEntry(
                    type = if (type == "INCOME") "INCOME" else "EXPENSE",
                    amountMinor = minor,
                    categoryName = obj.str("category")?.takeIf { it.isNotBlank() },
                    dateEpochMillis = dateMillis,
                    title = obj.str("title")?.takeIf { it.isNotBlank() } ?: "Entry",
                    note = obj.str("note") ?: "",
                    categoryUncertain = obj.str("category").isNullOrBlank()
                )
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun parseIsoDate(dateStr: String?, nowMillis: Long): Long {
        if (dateStr.isNullOrBlank()) return nowMillis
        val parts = dateStr.trim().split("-")
        if (parts.size != 3) return nowMillis
        val y = parts[0].toIntOrNull() ?: return nowMillis
        val m = parts[1].toIntOrNull() ?: return nowMillis
        val d = parts[2].toIntOrNull() ?: return nowMillis
        if (m !in 1..12 || d !in 1..31) return nowMillis
        return java.util.Calendar.getInstance().apply {
            set(y, m - 1, d, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun httpGet(url: String, headers: Map<String, String> = emptyMap()): Pair<Int, String>? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let {
                BufferedReader(InputStreamReader(it, StandardCharsets.UTF_8)).use { r -> r.readText() }
            } ?: ""
            code to body
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun httpPost(
        url: String,
        body: String,
        headers: Map<String, String> = emptyMap()
    ): Pair<Int, String>? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 60_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            conn.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val resp = stream?.let {
                BufferedReader(InputStreamReader(it, StandardCharsets.UTF_8)).use { r -> r.readText() }
            } ?: ""
            code to resp
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun jsonStr(raw: String): String {
        val sb = StringBuilder("\"")
        for (c in raw) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (c.code < 0x20) sb.append(String.format("\\u%04x", c.code))
                    else sb.append(c)
                }
            }
        }
        return sb.append('"').toString()
    }
}
