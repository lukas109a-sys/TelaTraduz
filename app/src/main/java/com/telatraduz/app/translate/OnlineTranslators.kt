package com.telatraduz.app.translate

import com.telatraduz.app.data.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Lightweight, zero-dependency HTTP translation clients:
 * 1) MyMemory free REST API (100+ languages, no API key required)
 * 2) Custom AI endpoint (Gemini OpenAI-compat, OpenAI, Groq, OpenRouter, Ollama, etc.)
 */
object OnlineTranslators {

    suspend fun translateWithMyMemory(
        text: String,
        sourceLang: String,
        targetLang: String
    ): String = withContext(Dispatchers.IO) {
        val clean = text.trim()
        if (clean.isEmpty()) return@withContext ""
        val src = if (sourceLang.equals("auto", ignoreCase = true)) "en" else sourceLang
        val q = URLEncoder.encode(clean.take(480), "UTF-8")
        val langPair = URLEncoder.encode("$src|$targetLang", "UTF-8")
        val endpoint = "https://api.mymemory.translated.net/get?q=$q&langpair=$langPair"

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 9000
            readTimeout = 9000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "TelaTraduz-Android/1.0")
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            if (code !in 200..299) {
                throw IllegalStateException("Erro MyMemory ($code)")
            }
            val json = JSONObject(body)
            val responseData = json.optJSONObject("responseData")
            val translated = responseData?.optString("translatedText", "").orEmpty()
            if (translated.isBlank()) {
                throw IllegalStateException("Resposta vazia do MyMemory")
            }
            htmlUnescape(translated)
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Translates a batch of lines in a single AI request for much better comic/game context
     * and lower latency. Compatible with OpenAI Chat Completions and Gemini OpenAI-compat endpoints.
     */
    suspend fun translateBatchWithCustomAi(
        texts: List<String>,
        sourceLang: String,
        targetLang: String,
        settings: AppSettings
    ): List<String> = withContext(Dispatchers.IO) {
        if (texts.isEmpty()) return@withContext emptyList()
        val apiKey = settings.customAiApiKey.trim()
        require(apiKey.isNotEmpty()) {
            "Configure sua chave API nas Configurações para usar o motor IA Contextual."
        }
        val endpoint = settings.customAiEndpoint.trim()
            .ifEmpty { "https://api.openai.com/v1/chat/completions" }
        require(endpoint.startsWith("https://")) {
            "Use um endpoint HTTPS seguro."
        }

        val inputJson = JSONArray().apply {
            texts.forEach { put(it) }
        }
        val systemPrompt = buildString {
            append("You are an expert screen translator for games, manga, comics, shopping apps, and chat. ")
            append("Translate every string in the JSON array from '$sourceLang' to '$targetLang'. ")
            append("Keep translations natural, concise so they fit UI/speech bubbles, and return ONLY a JSON array of translated strings with the exact same length and order. No markdown fences.")
        }

        val payload = JSONObject().apply {
            put("model", settings.customAiModel.ifBlank { "gpt-4o-mini" })
            put("temperature", 0.2)
            put("messages", JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", systemPrompt))
                put(JSONObject().put("role", "user").put("content", inputJson.toString()))
            })
        }

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 20000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Authorization", "Bearer $apiKey")
        }

        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
                it.write(payload.toString())
                it.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            if (code !in 200..299) {
                throw IllegalStateException("Erro API IA ($code): ${body.take(120)}")
            }

            val root = JSONObject(body)
            val content = root
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
                .trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            val outArray = JSONArray(content)
            List(texts.size) { i ->
                if (i < outArray.length()) outArray.optString(i, texts[i]) else texts[i]
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun htmlUnescape(input: String): String {
        return input
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
    }
}
