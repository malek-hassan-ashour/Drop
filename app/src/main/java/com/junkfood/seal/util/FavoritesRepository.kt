package com.junkfood.seal.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class FavoriteLink(
    val url: String,
    val title: String = "",
    val addedAtMillis: Long = 0L,
)

interface FavoritesStore {
    fun loadJson(): String?

    fun saveJson(json: String)

    fun loadLegacySavedLinks(): Set<String> = emptySet()

    fun saveLegacySavedLinks(links: Set<String>) {}
}

private object MmkvFavoritesStore : FavoritesStore {
    override fun loadJson(): String? = PreferenceUtil.getFavoritesJson()

    override fun saveJson(json: String) {
        PreferenceUtil.saveFavoritesJson(json)
    }

    override fun loadLegacySavedLinks(): Set<String> = PreferenceUtil.getSavedLinks()

    override fun saveLegacySavedLinks(links: Set<String>) {
        PreferenceUtil.updateSavedLinks(links)
    }
}

class FavoritesRepository(
    private val store: FavoritesStore = MmkvFavoritesStore,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val lock = Any()
    private val mFavoritesFlow = MutableStateFlow(loadInitial())
    val favoritesFlow: StateFlow<List<FavoriteLink>> = mFavoritesFlow.asStateFlow()

    fun getFavorites(): List<FavoriteLink> = mFavoritesFlow.value

    fun isFavorite(rawUrl: String): Boolean {
        val normalized = normalizeSingleUrl(rawUrl) ?: return false
        return mFavoritesFlow.value.any { it.url == normalized }
    }

    fun addFavorite(rawUrl: String, title: String = ""): Boolean {
        val normalized = normalizeSingleUrl(rawUrl) ?: return false
        val cleanTitle = title.trim()
        synchronized(lock) {
            val current = mFavoritesFlow.value.toMutableList()
            val existingIndex = current.indexOfFirst { it.url == normalized }
            val updated =
                if (existingIndex >= 0) {
                    val existing = current.removeAt(existingIndex)
                    existing.copy(
                        title = cleanTitle.ifBlank { existing.title },
                        addedAtMillis =
                            if (existing.addedAtMillis > 0L) existing.addedAtMillis else clock(),
                    )
                } else {
                    FavoriteLink(url = normalized, title = cleanTitle, addedAtMillis = clock())
                }
            current.add(0, updated)
            val finalList = current.take(MAX_FAVORITES)
            persistLocked(finalList)
            return true
        }
    }

    fun removeFavorite(rawUrl: String): Boolean {
        val normalized = normalizeSingleUrl(rawUrl) ?: rawUrl.trim()
        if (normalized.isBlank()) return false
        synchronized(lock) {
            val current = mFavoritesFlow.value
            val filtered = current.filterNot { it.url == normalized }
            if (filtered.size == current.size) return false
            persistLocked(filtered)
            return true
        }
    }

    fun toggleFavorite(rawUrl: String, title: String = ""): Boolean {
        val normalized = normalizeSingleUrl(rawUrl) ?: return false
        return if (isFavorite(normalized)) {
            removeFavorite(normalized)
            false
        } else {
            addFavorite(normalized, title)
            true
        }
    }

    fun clearAll() {
        synchronized(lock) { persistLocked(emptyList()) }
    }

    private fun loadInitial(): List<FavoriteLink> {
        val stored = store.loadJson()
        if (!stored.isNullOrBlank()) {
            val decoded =
                runCatching { json.decodeFromString<List<FavoriteLink>>(stored) }.getOrNull()
            if (decoded != null) return decoded
        }
        val legacy = store.loadLegacySavedLinks()
        if (legacy.isNotEmpty()) {
            val migrated =
                legacy.mapNotNull { normalizeSingleUrl(it) }
                    .distinct()
                    .map { FavoriteLink(url = it, title = "", addedAtMillis = clock()) }
            runCatching { store.saveJson(json.encodeToString(migrated)) }
            return migrated
        }
        return emptyList()
    }

    private fun persistLocked(items: List<FavoriteLink>) {
        mFavoritesFlow.value = items
        runCatching {
            store.saveJson(json.encodeToString(items))
            store.saveLegacySavedLinks(items.map { it.url }.toSet())
        }
    }

    companion object {
        private const val MAX_FAVORITES = 100

        internal fun normalizeSingleUrl(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return null
            val candidate = normalizeInputUrls(trimmed).firstOrNull()?.trim() ?: return null
            return candidate.takeIf { isValidSupportedUrl(it) }
        }

        internal fun isValidSupportedUrl(url: String): Boolean {
            val trimmed = url.trim()
            return trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("magnet:", ignoreCase = true)
        }
    }
}

object FavoritesManager {
    private val repository by lazy { FavoritesRepository() }

    val favoritesFlow: StateFlow<List<FavoriteLink>>
        get() = repository.favoritesFlow

    fun isFavorite(url: String): Boolean = repository.isFavorite(url)

    fun addFavorite(url: String, title: String = ""): Boolean = repository.addFavorite(url, title)

    fun removeFavorite(url: String): Boolean = repository.removeFavorite(url)

    fun toggleFavorite(url: String, title: String = ""): Boolean =
        repository.toggleFavorite(url, title)

    fun clearAll() = repository.clearAll()
}
