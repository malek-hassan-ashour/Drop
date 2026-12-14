package com.junkfood.seal.ui.page.settings.network

import android.content.ContentResolver
import android.net.Uri
import android.webkit.CookieManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.junkfood.seal.database.objects.CookieProfile
import com.junkfood.seal.util.COOKIES
import com.junkfood.seal.util.CookieParseResult
import com.junkfood.seal.util.CookieProfileMeta
import com.junkfood.seal.util.CookieSaveResult
import com.junkfood.seal.util.CookieSource
import com.junkfood.seal.util.CookieVault
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.NetscapeCookieParser
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface CookieActionFeedback {
    data object Idle : CookieActionFeedback

    data object Working : CookieActionFeedback

    data class BrowserSaved(val count: Int, val domain: String) : CookieActionFeedback

    data class Imported(val count: Int, val domain: String) : CookieActionFeedback

    data class Error(val detail: String, val isBrowserEmpty: Boolean = false) : CookieActionFeedback
}

class CookiesViewModel : ViewModel() {
    companion object {
        const val NEW_PROFILE_ID = 0

        fun normalizeBrowserUrl(input: String): String {
            val trimmed = input.trim()
            if (trimmed.isBlank()) return "https://www.youtube.com"
            return if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "https://$trimmed"
            }
        }
    }

    data class ViewState(
        val editingCookieProfile: CookieProfile =
            CookieProfile(id = NEW_PROFILE_ID, url = "", content = ""),
        val replaceTargetProfileId: Int? = null,
    )

    val cookiesFlow = DatabaseUtil.getCookiesFlow()
    val vaultMetaFlow: StateFlow<Map<Int, CookieProfileMeta>> = CookieVault.metaFlow

    private val mutableStateFlow = MutableStateFlow(ViewState())
    val stateFlow = mutableStateFlow.asStateFlow()
    private val state
        get() = stateFlow.value

    private val mutableFeedbackFlow = MutableStateFlow<CookieActionFeedback>(CookieActionFeedback.Idle)
    val feedbackFlow: StateFlow<CookieActionFeedback> = mutableFeedbackFlow.asStateFlow()

    fun clearFeedback() {
        mutableFeedbackFlow.value = CookieActionFeedback.Idle
    }

    fun setEditingProfile(
        cookieProfile: CookieProfile =
            CookieProfile(id = NEW_PROFILE_ID, url = "https://", content = "")
    ) {
        mutableStateFlow.update { it.copy(editingCookieProfile = cookieProfile.copy(content = "")) }
    }

    fun setReplaceTargetProfileId(profileId: Int?) {
        mutableStateFlow.update { it.copy(replaceTargetProfileId = profileId) }
    }

    fun updateUrl(url: String) {
        setEditingProfile(cookieProfile = state.editingCookieProfile.copy(url = url))
    }

    fun prepareProfileForBrowser(rawUrl: String, onReady: () -> Unit = {}) {
        val normalizedUrl = normalizeBrowserUrl(rawUrl)
        viewModelScope.launch(Dispatchers.IO) {
            val current = state.editingCookieProfile
            val profile =
                if (current.id != NEW_PROFILE_ID) {
                    val updated = current.copy(url = normalizedUrl, content = "")
                    DatabaseUtil.updateCookieProfile(updated)
                    updated
                } else {
                    val host = NetscapeCookieParser.normalizeHost(normalizedUrl)
                    val existing =
                        DatabaseUtil.getCookieProfileList().firstOrNull {
                            NetscapeCookieParser.normalizeHost(it.url) == host
                        }
                    if (existing != null) {
                        val updated = existing.copy(url = normalizedUrl, content = "")
                        DatabaseUtil.updateCookieProfile(updated)
                        updated
                    } else {
                        val newId =
                            DatabaseUtil.insertCookieProfile(
                                CookieProfile(id = NEW_PROFILE_ID, url = normalizedUrl, content = "")
                            ).toInt()
                        CookieProfile(id = newId, url = normalizedUrl, content = "")
                    }
                }
            mutableStateFlow.update { it.copy(editingCookieProfile = profile) }
            withContext(Dispatchers.Main) { onReady() }
        }
    }

    fun saveBrowserSessionCookies(
        originUrl: String,
        urlCookieHeaders: Map<String, String>,
        onCompleted: (Boolean) -> Unit = {},
    ) {
        mutableFeedbackFlow.value = CookieActionFeedback.Working
        viewModelScope.launch(Dispatchers.IO) {
            val normalizedOrigin = normalizeBrowserUrl(originUrl)
            val parsed =
                NetscapeCookieParser.buildFromWebViewHeaders(
                    originUrl = normalizedOrigin,
                    urlCookieHeaders = urlCookieHeaders,
                )
            if (parsed is CookieParseResult.Invalid) {
                mutableFeedbackFlow.value =
                    CookieActionFeedback.Error(detail = parsed.reason, isBrowserEmpty = true)
                withContext(Dispatchers.Main) { onCompleted(false) }
                return@launch
            }
            val valid = parsed as CookieParseResult.Valid
            val primaryDomain =
                valid.domains.firstOrNull()
                    ?: NetscapeCookieParser.normalizeHost(normalizedOrigin)
                    ?: "site"
            val displayUrl =
                state.editingCookieProfile.url
                    .takeIf { it.isNotBlank() && it != "https://" }
                    ?: normalizedOrigin

            val profileId = resolveOrCreateProfileId(preferredId = state.editingCookieProfile.id, displayUrl = displayUrl, primaryDomain = primaryDomain)
            val updatedProfile = CookieProfile(id = profileId, url = displayUrl, content = "")
            mutableStateFlow.update { it.copy(editingCookieProfile = updatedProfile) }

            when (
                val saveRes =
                    CookieVault.saveProfilePayload(
                        profileId = profileId,
                        displayUrl = displayUrl,
                        rawNetscapeContent = valid.normalizedContent,
                        source = CookieSource.BROWSER,
                    )
            ) {
                is CookieSaveResult.Success -> {
                    COOKIES.updateBoolean(true)
                    mutableFeedbackFlow.value =
                        CookieActionFeedback.BrowserSaved(
                            count = saveRes.meta.cookieCount,
                            domain = primaryDomain,
                        )
                    withContext(Dispatchers.Main) { onCompleted(true) }
                }
                is CookieSaveResult.InvalidInput -> {
                    mutableFeedbackFlow.value =
                        CookieActionFeedback.Error(detail = saveRes.reason, isBrowserEmpty = false)
                    withContext(Dispatchers.Main) { onCompleted(false) }
                }
                is CookieSaveResult.Error -> {
                    mutableFeedbackFlow.value =
                        CookieActionFeedback.Error(detail = saveRes.reason, isBrowserEmpty = false)
                    withContext(Dispatchers.Main) { onCompleted(false) }
                }
            }
        }
    }

    fun importCookiesFromUri(
        contentResolver: ContentResolver,
        uri: Uri,
        replaceProfileId: Int? = state.replaceTargetProfileId,
    ) {
        mutableFeedbackFlow.value = CookieActionFeedback.Working
        viewModelScope.launch(Dispatchers.IO) {
            setReplaceTargetProfileId(null)
            val rawResult =
                runCatching {
                    contentResolver.openInputStream(uri)?.use { input ->
                        val buffer = ByteArray(8192)
                        val out = ByteArrayOutputStream()
                        var total = 0
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            total += read
                            if (total > NetscapeCookieParser.MAX_COOKIE_FILE_BYTES) {
                                throw IllegalArgumentException(
                                    "File exceeds maximum supported size (2 MB)."
                                )
                            }
                            out.write(buffer, 0, read)
                        }
                        out.toByteArray().toString(Charsets.UTF_8)
                    } ?: throw IllegalStateException("Selected file could not be opened.")
                }

            val raw =
                rawResult.getOrElse { ex ->
                    mutableFeedbackFlow.value =
                        CookieActionFeedback.Error(
                            detail = ex.message ?: "Unable to read selected file."
                        )
                    return@launch
                }

            val parsed = NetscapeCookieParser.parseNetscapeCookies(raw)
            if (parsed is CookieParseResult.Invalid) {
                mutableFeedbackFlow.value = CookieActionFeedback.Error(detail = parsed.reason)
                return@launch
            }
            val valid = parsed as CookieParseResult.Valid
            val primaryDomain = valid.domains.firstOrNull() ?: "imported.cookies"
            val displayUrl =
                if (replaceProfileId != null && replaceProfileId > 0) {
                    DatabaseUtil.getCookieById(replaceProfileId)?.url?.ifBlank { "https://$primaryDomain" }
                        ?: "https://$primaryDomain"
                } else {
                    "https://$primaryDomain"
                }

            val profileId =
                resolveOrCreateProfileId(
                    preferredId = replaceProfileId ?: NEW_PROFILE_ID,
                    displayUrl = displayUrl,
                    primaryDomain = primaryDomain,
                )

            when (
                val saveRes =
                    CookieVault.saveProfilePayload(
                        profileId = profileId,
                        displayUrl = displayUrl,
                        rawNetscapeContent = valid.normalizedContent,
                        source = CookieSource.IMPORTED,
                    )
            ) {
                is CookieSaveResult.Success -> {
                    COOKIES.updateBoolean(true)
                    mutableFeedbackFlow.value =
                        CookieActionFeedback.Imported(
                            count = saveRes.meta.cookieCount,
                            domain = primaryDomain,
                        )
                }
                is CookieSaveResult.InvalidInput -> {
                    mutableFeedbackFlow.value = CookieActionFeedback.Error(detail = saveRes.reason)
                }
                is CookieSaveResult.Error -> {
                    mutableFeedbackFlow.value = CookieActionFeedback.Error(detail = saveRes.reason)
                }
            }
        }
    }

    private suspend fun resolveOrCreateProfileId(
        preferredId: Int,
        displayUrl: String,
        primaryDomain: String,
    ): Int {
        if (preferredId > 0) {
            val existing = DatabaseUtil.getCookieById(preferredId)
            if (existing != null) {
                DatabaseUtil.updateCookieProfile(existing.copy(url = displayUrl, content = ""))
                return existing.id
            }
        }
        val existingByDomain =
            DatabaseUtil.getCookieProfileList().firstOrNull { profile ->
                val host = NetscapeCookieParser.normalizeHost(profile.url)
                host != null &&
                    (NetscapeCookieParser.isSameOrSubdomain(host, primaryDomain) ||
                        NetscapeCookieParser.isSameOrSubdomain(primaryDomain, host))
            }
        if (existingByDomain != null) {
            DatabaseUtil.updateCookieProfile(existingByDomain.copy(url = displayUrl, content = ""))
            return existingByDomain.id
        }
        return DatabaseUtil.insertCookieProfile(
                CookieProfile(id = NEW_PROFILE_ID, url = displayUrl, content = "")
            )
            .toInt()
    }

    fun deleteCookieProfile(cookieProfile: CookieProfile = state.editingCookieProfile) {
        viewModelScope.launch(Dispatchers.IO) { DatabaseUtil.deleteCookieProfile(cookieProfile) }
    }

    fun clearAllCookies() {
        viewModelScope.launch(Dispatchers.IO) {
            DatabaseUtil.clearAllCookieProfiles()
            COOKIES.updateBoolean(false)
            runCatching {
                CookieManager.getInstance().apply {
                    removeAllCookies(null)
                    flush()
                }
            }
        }
    }

    fun updateCookieProfile(profile: CookieProfile = state.editingCookieProfile) {
        viewModelScope.launch(Dispatchers.IO) {
            if (profile.id == NEW_PROFILE_ID) {
                val id = DatabaseUtil.insertCookieProfile(profile.copy(content = "")).toInt()
                mutableStateFlow.update {
                    it.copy(editingCookieProfile = profile.copy(id = id, content = ""))
                }
            } else {
                DatabaseUtil.updateCookieProfile(profile.copy(content = ""))
            }
        }
    }
}
