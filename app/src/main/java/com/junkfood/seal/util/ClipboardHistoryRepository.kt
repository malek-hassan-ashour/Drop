package com.junkfood.seal.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ClipboardHistoryEntry(
    val url: String,
    val copiedAtMillis: Long,
)

interface ClipboardHistoryStore {
    fun loadJson(): String?

    fun saveJson(json: String)
}

private object MmkvClipboardHistoryStore : ClipboardHistoryStore {
    override fun loadJson(): String? = PreferenceUtil.getClipboardHistoryJson()

    override fun saveJson(json: String) {
        PreferenceUtil.saveClipboardHistoryJson(json)
    }
}

class ClipboardHistoryRepository(
    private val store: ClipboardHistoryStore = MmkvClipboardHistoryStore,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val maxEntries: Int = MAX_CLIPBOARD_HISTORY,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val lock = Any()
    private val mHistoryFlow = MutableStateFlow(loadInitial())
    val historyFlow: StateFlow<List<ClipboardHistoryEntry>> = mHistoryFlow.asStateFlow()

    fun getEntries(): List<ClipboardHistoryEntry> = mHistoryFlow.value

    fun recordFromRawText(rawText: String?): Int {
        if (rawText.isNullOrBlank()) return 0
        val extracted =
            findURLsFromString(rawText)
                .ifEmpty { normalizeInputUrls(rawText) }
                .mapNotNull { FavoritesRepository.normalizeSingleUrl(it) }
                .distinct()
        if (extracted.isEmpty()) return 0

        var addedCount = 0
        synchronized(lock) {
            val current = mHistoryFlow.value.toMutableList()
            var changed = false
            val now = clock()
            extracted.forEach { url ->
                val existingTop = current.firstOrNull()?.url == url
                if (!existingTop) {
                    val removed = current.removeAll { it.url == url }
                    current.add(0, ClipboardHistoryEntry(url = url, copiedAtMillis = now))
                    if (!removed) addedCount++
                    changed = true
                }
            }
            if (changed) {
                persistLocked(current.take(maxEntries))
            }
        }
        return addedCount
    }

    fun recordUrl(rawUrl: String): Boolean {
        val normalized = FavoritesRepository.normalizeSingleUrl(rawUrl) ?: return false
        synchronized(lock) {
            val current = mHistoryFlow.value.toMutableList()
            if (current.firstOrNull()?.url == normalized) return false
            current.removeAll { it.url == normalized }
            current.add(0, ClipboardHistoryEntry(url = normalized, copiedAtMillis = clock()))
            persistLocked(current.take(maxEntries))
            return true
        }
    }

    fun removeEntry(rawUrl: String): Boolean {
        val target = FavoritesRepository.normalizeSingleUrl(rawUrl) ?: rawUrl.trim()
        synchronized(lock) {
            val current = mHistoryFlow.value
            val filtered = current.filterNot { it.url == target }
            if (filtered.size == current.size) return false
            persistLocked(filtered)
            return true
        }
    }

    fun clearHistory() {
        synchronized(lock) { persistLocked(emptyList()) }
    }

    private fun loadInitial(): List<ClipboardHistoryEntry> {
        val stored = store.loadJson() ?: return emptyList()
        return runCatching { json.decodeFromString<List<ClipboardHistoryEntry>>(stored) }
            .getOrElse { emptyList() }
    }

    private fun persistLocked(entries: List<ClipboardHistoryEntry>) {
        mHistoryFlow.value = entries
        runCatching { store.saveJson(json.encodeToString(entries)) }
    }

    companion object {
        private const val MAX_CLIPBOARD_HISTORY = 30
    }
}

object ClipboardHistoryManager {
    private val repository by lazy { ClipboardHistoryRepository() }

    val historyFlow: StateFlow<List<ClipboardHistoryEntry>>
        get() = repository.historyFlow

    fun recordFromRawText(rawText: String?): Int = repository.recordFromRawText(rawText)

    fun recordUrl(url: String): Boolean = repository.recordUrl(url)

    fun removeEntry(url: String): Boolean = repository.removeEntry(url)

    fun clearHistory() = repository.clearHistory()
}
