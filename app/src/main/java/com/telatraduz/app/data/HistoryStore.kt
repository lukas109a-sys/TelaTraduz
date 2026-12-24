package com.telatraduz.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Local-only translation history stored in app private storage. Zero cloud sync, zero tracking.
 */
class HistoryStore(context: Context) {
    private val file = File(context.filesDir, "translation_history.json")
    private val maxItems = 250

    private val _items = MutableStateFlow<List<HistoryItem>>(emptyList())
    val items: StateFlow<List<HistoryItem>> = _items.asStateFlow()

    init {
        _items.value = readFromDisk()
    }

    suspend fun add(
        sourceText: String,
        translatedText: String,
        sourceLang: String,
        targetLang: String,
        engine: String,
        origin: String = "screen"
    ) {
        val cleanSource = sourceText.trim()
        val cleanTarget = translatedText.trim()
        if (cleanSource.isEmpty() || cleanTarget.isEmpty()) return

        // Avoid cluttering history with exact consecutive duplicates
        val existing = _items.value
        if (existing.firstOrNull()?.let { it.sourceText == cleanSource && it.targetLang == targetLang } == true) {
            return
        }

        val item = HistoryItem(
            id = UUID.randomUUID().toString(),
            sourceText = cleanSource,
            translatedText = cleanTarget,
            sourceLang = sourceLang,
            targetLang = targetLang,
            engine = engine,
            timestampMs = System.currentTimeMillis(),
            origin = origin
        )
        val updated = (listOf(item) + existing).take(maxItems)
        _items.value = updated
        withContext(Dispatchers.IO) { writeToDisk(updated) }
    }

    suspend fun toggleFavorite(id: String) {
        val updated = _items.value.map {
            if (it.id == id) it.copy(favorite = !it.favorite) else it
        }
        _items.value = updated
        withContext(Dispatchers.IO) { writeToDisk(updated) }
    }

    suspend fun delete(id: String) {
        val updated = _items.value.filterNot { it.id == id }
        _items.value = updated
        withContext(Dispatchers.IO) { writeToDisk(updated) }
    }

    suspend fun clearNonFavorites() {
        val updated = _items.value.filter { it.favorite }
        _items.value = updated
        withContext(Dispatchers.IO) { writeToDisk(updated) }
    }

    private fun readFromDisk(): List<HistoryItem> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        HistoryItem(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            sourceText = o.optString("sourceText"),
                            translatedText = o.optString("translatedText"),
                            sourceLang = o.optString("sourceLang"),
                            targetLang = o.optString("targetLang"),
                            engine = o.optString("engine"),
                            timestampMs = o.optLong("timestampMs"),
                            favorite = o.optBoolean("favorite", false),
                            origin = o.optString("origin", "screen")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeToDisk(list: List<HistoryItem>) {
        runCatching {
            val arr = JSONArray()
            list.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("sourceText", item.sourceText)
                        put("translatedText", item.translatedText)
                        put("sourceLang", item.sourceLang)
                        put("targetLang", item.targetLang)
                        put("engine", item.engine)
                        put("timestampMs", item.timestampMs)
                        put("favorite", item.favorite)
                        put("origin", item.origin)
                    }
                )
            }
            file.writeText(arr.toString())
        }
    }
}
