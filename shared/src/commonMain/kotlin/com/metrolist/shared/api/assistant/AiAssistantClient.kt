/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.api.assistant

import com.metrolist.shared.api.lyrics.AiProviderPresets
import com.metrolist.shared.network.createHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** One turn of the Avyra AI assistant conversation. [role] is "user" or "assistant". */
data class AiChatMessage(
    val role: String,
    val content: String,
) {
    val isUser: Boolean get() = role == "user"

    fun toJson(): JsonObject =
        buildJsonObject {
            put("role", JsonPrimitive(role))
            put("content", JsonPrimitive(content))
        }

    companion object {
        fun user(content: String) = AiChatMessage("user", content)

        fun assistant(content: String) = AiChatMessage("assistant", content)

        fun fromJson(element: JsonElement): AiChatMessage? {
            val obj = element as? JsonObject ?: return null
            val role = obj["role"]?.jsonPrimitive?.contentOrNull ?: return null
            val content = obj["content"]?.jsonPrimitive?.contentOrNull?.takeIf(String::isNotBlank) ?: return null
            if (role != "user" && role != "assistant") return null
            return AiChatMessage(role, content)
        }
    }
}

/** User-presentable failure from the assistant backend, with a stable machine [code]. */
class AiAssistantException(
    message: String,
    val code: String? = null,
    val status: Int? = null,
) : Exception(message)

/**
 * Talks to the Avyra AI assistant Supabase Edge Function
 * (`supabase/functions/ai-assistant`), which holds the provider key server-side
 * and pins the assistant system prompt + model. The app therefore sends only
 * the conversation (plus an optional now-playing context) and stays keyless.
 */
class AiAssistantClient(
    private val httpClient: HttpClient = createHttpClient(),
) {
    suspend fun chat(
        messages: List<AiChatMessage>,
        songContext: String? = null,
    ): Result<String> {
        val conversation = messages.filter { it.content.isNotBlank() }.takeLast(MAX_MESSAGES)
        if (conversation.isEmpty()) {
            return Result.failure(AiAssistantException("No messages to send", code = "EMPTY_MESSAGES"))
        }
        val body =
            buildJsonObject {
                put("model", JsonPrimitive(AiProviderPresets.AVYRA_AI_MODEL))
                put("messages", JsonArray(conversation.map(AiChatMessage::toJson)))
                put("temperature", JsonPrimitive(0.7))
                put("max_tokens", JsonPrimitive(800))
                songContext?.takeIf(String::isNotBlank)?.let { put("song_context", JsonPrimitive(it.take(500))) }
            }
        return try {
            val response =
                httpClient.post(AiProviderPresets.AVYRA_ASSISTANT_ENDPOINT) {
                    contentType(ContentType.Application.Json)
                    timeout {
                        requestTimeoutMillis = REQUEST_TIMEOUT_MS
                        socketTimeoutMillis = REQUEST_TIMEOUT_MS
                    }
                    setBody(body.toString())
                }
            val text = response.bodyAsText()
            if (!response.status.isSuccess()) {
                Result.failure(parseError(text, response.status.value))
            } else {
                val reply = extractReply(text)
                if (reply.isNullOrBlank()) {
                    Result.failure(AiAssistantException("The assistant returned an empty reply", code = "EMPTY_REPLY"))
                } else {
                    Result.success(reply)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(AiAssistantException(e.message ?: "Network error", code = "NETWORK_ERROR"))
        }
    }

    private fun parseError(
        text: String,
        status: Int,
    ): AiAssistantException {
        val error =
            runCatching {
                Json.parseToJsonElement(text).jsonObject["error"]?.jsonObject
            }.getOrNull()
        val code = error?.get("code")?.jsonPrimitive?.contentOrNull
        val message = error?.get("message")?.jsonPrimitive?.contentOrNull
        return AiAssistantException(
            message = message ?: "Assistant request failed ($status)",
            code = code,
            status = status,
        )
    }

    private fun extractReply(responseText: String): String? =
        runCatching {
            val message =
                Json
                    .parseToJsonElement(responseText)
                    .jsonObject["choices"]
                    ?.jsonArray
                    ?.firstOrNull()
                    ?.jsonObject
                    ?.get("message")
                    ?.jsonObject
                    ?: return null
            message["content"]?.let(::extractTextContent)?.trim()?.takeIf(String::isNotBlank)
        }.getOrNull()

    private fun extractTextContent(element: JsonElement): String? =
        when (element) {
            is JsonPrimitive -> element.contentOrNull
            is JsonArray ->
                element
                    .mapNotNull { item ->
                        when (item) {
                            is JsonPrimitive -> item.contentOrNull
                            is JsonObject -> item["text"]?.let(::extractTextContent)
                            else -> null
                        }
                    }.joinToString("")
                    .takeIf(String::isNotBlank)
            is JsonObject -> element["text"]?.let(::extractTextContent)
            else -> null
        }

    companion object {
        private const val MAX_MESSAGES = 24
        private const val REQUEST_TIMEOUT_MS = 90_000L

        /** Serializes the persisted conversation (last [MAX_STORED_MESSAGES] turns). */
        fun encodeHistory(messages: List<AiChatMessage>): String =
            JsonArray(messages.takeLast(MAX_STORED_MESSAGES).map(AiChatMessage::toJson)).toString()

        fun decodeHistory(json: String): List<AiChatMessage> =
            runCatching {
                Json
                    .parseToJsonElement(json)
                    .jsonArray
                    .mapNotNull(AiChatMessage::fromJson)
                    .takeLast(MAX_STORED_MESSAGES)
            }.getOrDefault(emptyList())

        private const val MAX_STORED_MESSAGES = 40
    }
}
