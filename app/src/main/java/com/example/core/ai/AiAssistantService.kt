package com.example.core.ai

import android.util.Log
import androidx.compose.runtime.Immutable
import com.example.core.model.AiProviderMode
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

@Immutable
data class AiChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val providerLabel: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

sealed interface AiGenerationState {
    data object Idle : AiGenerationState
    data class Streaming(val partialText: String) : AiGenerationState
    data class Error(val message: String) : AiGenerationState
}

object AiAssistantService {
    private const val TAG = "AiAssistantService"
    private const val TIMEOUT_MS = 60_000L
    private const val GEMINI_MODEL_ID = "gemini-3.8-flash"

    private val geminiModel by lazy {
        Firebase.ai.generativeModel(GEMINI_MODEL_ID)
    }

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    suspend fun streamReply(
        provider: AiProviderMode,
        openAiApiKey: String,
        openAiModel: String,
        contextSummary: String,
        history: List<AiChatMessage>,
        userQuery: String,
        onPartialUpdate: (String) -> Unit
    ): String {
        val systemInstruction = """
            Ты — персональный интеллектуальный ассистент внутри приложения «Main Character».
            У тебя есть актуальная сводка по целям, проектам, финансам, напоминаниям, фокусу, здоровью и хронологии пользователя.
            Отвечай на русском языке, структурно, по делу, без воды и без эмодзи.
            Опирайся на реальные цифры и задачи из контекста; если данных по вопросу нет, прямо скажи об этом.
            Если даёшь план действий, формулируй короткие конкретные шаги.
        """.trimIndent()

        return when (provider) {
            AiProviderMode.GEMINI -> streamWithGemini(
                systemInstruction = systemInstruction,
                contextSummary = contextSummary,
                history = history,
                userQuery = userQuery,
                onPartialUpdate = onPartialUpdate
            )
            AiProviderMode.CHATGPT -> streamWithOpenAi(
                apiKey = openAiApiKey,
                model = openAiModel,
                systemInstruction = systemInstruction,
                contextSummary = contextSummary,
                history = history,
                userQuery = userQuery,
                onPartialUpdate = onPartialUpdate
            )
        }
    }

    private suspend fun streamWithGemini(
        systemInstruction: String,
        contextSummary: String,
        history: List<AiChatMessage>,
        userQuery: String,
        onPartialUpdate: (String) -> Unit
    ): String {
        val recentTurns = history.takeLast(8).joinToString("\n\n") { msg ->
            val role = if (msg.isUser) "Пользователь" else "Ассистент"
            "$role: ${msg.text}"
        }

        val fullPrompt = buildString {
            appendLine(systemInstruction)
            appendLine()
            appendLine("=== ДАННЫЕ ПОЛЬЗОВАТЕЛЯ ===")
            appendLine(contextSummary)
            if (recentTurns.isNotBlank()) {
                appendLine()
                appendLine("=== ПРЕДЫДУЩИЙ ДИАЛОГ ===")
                appendLine(recentTurns)
            }
            appendLine()
            appendLine("=== ТЕКУЩИЙ ЗАПРОС ПОЛЬЗОВАТЕЛЯ ===")
            appendLine(userQuery)
        }

        val accumulated = StringBuilder()
        try {
            withTimeout(TIMEOUT_MS) {
                geminiModel.generateContentStream(
                    content { text(fullPrompt) }
                ).collect { chunk ->
                    val piece = chunk.text
                    if (!piece.isNullOrEmpty()) {
                        accumulated.append(piece)
                        onPartialUpdate(accumulated.toString())
                    }
                }
            }
            val finalText = accumulated.toString().trim()
            if (finalText.isEmpty()) {
                throw IllegalStateException("Gemini вернул пустой ответ. Попробуйте переформулировать запрос.")
            }
            return finalText
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini request timed out", e)
            throw IllegalStateException("Превышено время ожидания ответа Gemini (60 сек). Проверьте соединение и повторите.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini error", e)
            throw IllegalStateException(
                "Ошибка Gemini: ${e.localizedMessage ?: "не удалось получить ответ. Проверьте доступ к сети и App Check."}"
            )
        }
    }

    private suspend fun streamWithOpenAi(
        apiKey: String,
        model: String,
        systemInstruction: String,
        contextSummary: String,
        history: List<AiChatMessage>,
        userQuery: String,
        onPartialUpdate: (String) -> Unit
    ): String {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            throw IllegalStateException("Для режима ChatGPT укажите ваш OpenAI API Key в настройках ассистента или переключитесь на Gemini.")
        }

        val effectiveModel = model.trim().ifBlank { "gpt-4o-mini" }
        val messages = JSONArray().apply {
            put(
                JSONObject()
                    .put("role", "system")
                    .put("content", "$systemInstruction\n\n=== ДАННЫЕ ПОЛЬЗОВАТЕЛЯ ===\n$contextSummary")
            )
            history.takeLast(8).forEach { msg ->
                put(
                    JSONObject()
                        .put("role", if (msg.isUser) "user" else "assistant")
                        .put("content", msg.text)
                )
            }
            put(JSONObject().put("role", "user").put("content", userQuery))
        }

        val payload = JSONObject()
            .put("model", effectiveModel)
            .put("messages", messages)
            .put("stream", true)
            .toString()

        val request = Request.Builder()
            .url("https://api.openai.com/v1/chat/completions")
            .header("Authorization", "Bearer $cleanKey")
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val accumulated = StringBuilder()
        try {
            withTimeout(TIMEOUT_MS) {
                withContext(Dispatchers.IO) {
                    httpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            val errBody = response.body?.string().orEmpty()
                            val apiMessage = runCatching {
                                JSONObject(errBody).optJSONObject("error")?.optString("message").orEmpty()
                            }.getOrDefault("")
                            val detail = apiMessage.ifBlank { "HTTP ${response.code}" }
                            throw IllegalStateException("Ошибка OpenAI ($detail)")
                        }

                        val source = response.body?.source()
                            ?: throw IllegalStateException("Пустой ответ от OpenAI API")

                        while (!source.exhausted()) {
                            val line = source.readUtf8Line() ?: break
                            if (!line.startsWith("data:")) continue
                            val data = line.removePrefix("data:").trim()
                            if (data == "[DONE]") break
                            if (data.isEmpty()) continue

                            val json = runCatching { JSONObject(data) }.getOrNull() ?: continue
                            val choices = json.optJSONArray("choices") ?: continue
                            if (choices.length() == 0) continue
                            val delta = choices.optJSONObject(0)?.optJSONObject("delta") ?: continue
                            val piece = delta.optString("content", "")
                            if (piece.isNotEmpty()) {
                                accumulated.append(piece)
                                withContext(Dispatchers.Main) {
                                    onPartialUpdate(accumulated.toString())
                                }
                            }
                        }
                    }
                }
            }
            val finalText = accumulated.toString().trim()
            if (finalText.isEmpty()) {
                throw IllegalStateException("ChatGPT вернул пустой ответ. Попробуйте повторить запрос.")
            }
            return finalText
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "OpenAI request timed out", e)
            throw IllegalStateException("Превышено время ожидания ответа ChatGPT (60 сек).")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "OpenAI error", e)
            if (e is IllegalStateException) throw e
            throw IllegalStateException("Ошибка ChatGPT: ${e.localizedMessage ?: "сбой сети"}")
        }
    }
}
