package com.junkfood.seal.util

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Log
import com.junkfood.seal.App
import com.junkfood.seal.database.objects.CookieProfile
import com.tencent.mmkv.MMKV
import java.io.File
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.SecureRandom
import java.security.UnrecoverableKeyException
import java.util.UUID
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class CookieSource {
    BROWSER,
    IMPORTED,
}

@Serializable
data class CookieProfileMeta(
    val id: Int,
    val displayUrl: String,
    val source: CookieSource = CookieSource.BROWSER,
    val domains: List<String> = emptyList(),
    val cookieCount: Int = 0,
    val allExpired: Boolean = false,
    val earliestFutureExpiryEpochSec: Long? = null,
    val updatedAtMillis: Long = 0L,
    val keyResetRequired: Boolean = false,
)

class VaultCryptoException(
    message: String,
    cause: Throwable? = null,
    val keyInvalidated: Boolean = false,
) : Exception(message, cause)

interface VaultCrypto {
    @Throws(VaultCryptoException::class)
    fun encrypt(plainBytes: ByteArray): ByteArray

    @Throws(VaultCryptoException::class)
    fun decrypt(cipherBytes: ByteArray): ByteArray
}

interface VaultStorage {
    fun write(profileId: Int, bytes: ByteArray)

    fun read(profileId: Int): ByteArray?

    fun delete(profileId: Int): Boolean

    fun listProfileIds(): Set<Int>
}

interface VaultMetaStore {
    fun loadAll(): Map<Int, CookieProfileMeta>

    fun saveAll(map: Map<Int, CookieProfileMeta>)
}

sealed interface CookieSaveResult {
    data class Success(val meta: CookieProfileMeta) : CookieSaveResult

    data class InvalidInput(val reason: String) : CookieSaveResult

    data class Error(val reason: String) : CookieSaveResult
}

sealed interface VaultReadResult {
    data class Success(
        val meta: CookieProfileMeta?,
        val cookies: List<NetscapeCookie>,
        val normalizedContent: String,
    ) : VaultReadResult

    data object Empty : VaultReadResult

    data class KeyResetOrCorrupted(val reason: String) : VaultReadResult
}

sealed interface CookieResolution {
    data class Matched(
        val profileId: Int,
        val displayUrl: String,
        val filteredCookies: List<NetscapeCookie>,
        val filteredNetscapeContent: String,
    ) : CookieResolution

    data class Expired(val profileId: Int, val displayUrl: String) : CookieResolution

    data class KeyResetNeeded(val profileId: Int, val displayUrl: String) : CookieResolution

    data object NoMatch : CookieResolution
}

class CookieVaultCore(
    private val crypto: VaultCrypto,
    private val storage: VaultStorage,
    private val metaStore: VaultMetaStore,
    private val tempDirProvider: () -> File,
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
) {
    private val lock = Any()
    private val metaFlowInternal = MutableStateFlow(metaStore.loadAll())
    val metaFlow: StateFlow<Map<Int, CookieProfileMeta>> = metaFlowInternal.asStateFlow()

    fun getAllMeta(): Map<Int, CookieProfileMeta> = synchronized(lock) { metaFlowInternal.value }

    fun getMeta(profileId: Int): CookieProfileMeta? = synchronized(lock) { metaFlowInternal.value[profileId] }

    fun saveProfilePayload(
        profileId: Int,
        displayUrl: String,
        rawNetscapeContent: String,
        source: CookieSource,
    ): CookieSaveResult {
        val nowSec = nowMillisProvider() / 1000L
        val parsed =
            when (val res = NetscapeCookieParser.parseNetscapeCookies(rawNetscapeContent, nowSec)) {
                is CookieParseResult.Invalid -> return CookieSaveResult.InvalidInput(res.reason)
                is CookieParseResult.Valid -> res
            }

        return synchronized(lock) {
            runCatching {
                    val plain = parsed.normalizedContent.toByteArray(Charsets.UTF_8)
                    val cipherBytes = crypto.encrypt(plain)
                    plain.fill(0)
                    storage.write(profileId, cipherBytes)
                    val meta =
                        CookieProfileMeta(
                            id = profileId,
                            displayUrl = displayUrl,
                            source = source,
                            domains = parsed.domains,
                            cookieCount = parsed.cookies.size,
                            allExpired = parsed.allExpired,
                            earliestFutureExpiryEpochSec = parsed.earliestFutureExpiryEpochSec,
                            updatedAtMillis = nowMillisProvider(),
                            keyResetRequired = false,
                        )
                    updateMetaLocked(profileId, meta)
                    CookieSaveResult.Success(meta)
                }
                .getOrElse { th ->
                    CookieSaveResult.Error(th.message ?: "Failed to encrypt cookie session.")
                }
        }
    }

    fun readProfile(profileId: Int): VaultReadResult {
        val bytes =
            synchronized(lock) {
                storage.read(profileId)
            } ?: return VaultReadResult.Empty

        if (bytes.isEmpty()) return VaultReadResult.Empty

        val plainBytes =
            try {
                crypto.decrypt(bytes)
            } catch (ex: VaultCryptoException) {
                markKeyResetLocked(profileId)
                return VaultReadResult.KeyResetOrCorrupted(
                    ex.message ?: "Saved cookie session could not be decrypted."
                )
            } catch (ex: Exception) {
                markKeyResetLocked(profileId)
                return VaultReadResult.KeyResetOrCorrupted(
                    ex.message ?: "Saved cookie session could not be decrypted."
                )
            }

        val text =
            try {
                String(plainBytes, Charsets.UTF_8)
            } finally {
                plainBytes.fill(0)
            }

        val nowSec = nowMillisProvider() / 1000L
        return when (val parsed = NetscapeCookieParser.parseNetscapeCookies(text, nowSec)) {
            is CookieParseResult.Invalid -> {
                markKeyResetLocked(profileId)
                VaultReadResult.KeyResetOrCorrupted(parsed.reason)
            }
            is CookieParseResult.Valid -> {
                val updatedMeta =
                    synchronized(lock) {
                        val existing = metaFlowInternal.value[profileId]
                        if (existing != null) {
                            val refreshed =
                                existing.copy(
                                    domains = parsed.domains,
                                    cookieCount = parsed.cookies.size,
                                    allExpired = parsed.allExpired,
                                    earliestFutureExpiryEpochSec = parsed.earliestFutureExpiryEpochSec,
                                    keyResetRequired = false,
                                )
                            updateMetaLocked(profileId, refreshed)
                            refreshed
                        } else {
                            null
                        }
                    }
                VaultReadResult.Success(
                    meta = updatedMeta,
                    cookies = parsed.cookies,
                    normalizedContent = parsed.normalizedContent,
                )
            }
        }
    }

    fun deleteProfile(profileId: Int) {
        synchronized(lock) {
            storage.delete(profileId)
            val next = metaFlowInternal.value.toMutableMap().apply { remove(profileId) }
            metaStore.saveAll(next)
            metaFlowInternal.value = next
        }
    }

    fun clearAll(profileIds: Iterable<Int> = emptyList()) {
        synchronized(lock) {
            val allIds = (storage.listProfileIds() + profileIds + metaFlowInternal.value.keys).toSet()
            allIds.forEach { storage.delete(it) }
            metaStore.saveAll(emptyMap())
            metaFlowInternal.value = emptyMap()
        }
        purgeStaleTempFiles()
    }

    fun resolveCookiesForUrl(
        targetUrl: String,
        preferredProfileId: Int? = null,
        knownProfileUrls: Map<Int, String> = emptyMap(),
    ): CookieResolution {
        val targetHost = NetscapeCookieParser.normalizeHost(targetUrl) ?: return CookieResolution.NoMatch
        val metaSnapshot = getAllMeta()
        val storedIds = synchronized(lock) { storage.listProfileIds() }
        val candidateOrder =
            buildList {
                if (preferredProfileId != null && preferredProfileId > 0) {
                    add(preferredProfileId)
                }
                metaSnapshot.values
                    .sortedByDescending { it.updatedAtMillis }
                    .forEach { meta ->
                        if (meta.id != preferredProfileId && isMetaRelevantToUrl(meta, targetUrl, targetHost)) {
                            add(meta.id)
                        }
                    }
                storedIds.forEach { id ->
                    if (!contains(id)) {
                        val urlHint = knownProfileUrls[id].orEmpty()
                        if (urlHint.isBlank() || isHostRelevant(urlHint, targetUrl, targetHost)) {
                            add(id)
                        }
                    }
                }
            }

        var firstExpired: CookieResolution.Expired? = null
        var firstKeyReset: CookieResolution.KeyResetNeeded? = null
        val nowSec = nowMillisProvider() / 1000L

        for (profileId in candidateOrder) {
            val meta = metaSnapshot[profileId]
            val displayUrl = meta?.displayUrl ?: knownProfileUrls[profileId].orEmpty().ifBlank { targetHost }
            if (preferredProfileId == profileId && meta != null && !isMetaRelevantToUrl(meta, targetUrl, targetHost)) {
                continue
            }

            when (val read = readProfile(profileId)) {
                is VaultReadResult.Empty -> continue
                is VaultReadResult.KeyResetOrCorrupted -> {
                    if (firstKeyReset == null && (meta == null || isMetaRelevantToUrl(meta, targetUrl, targetHost))) {
                        firstKeyReset = CookieResolution.KeyResetNeeded(profileId, displayUrl)
                    }
                }
                is VaultReadResult.Success -> {
                    val matchedForHost =
                        NetscapeCookieParser.filterCookiesForUrl(
                            cookies = read.cookies,
                            targetUrl = targetUrl,
                            excludeExpired = false,
                            nowEpochSec = nowSec,
                        )
                    if (matchedForHost.isEmpty()) continue

                    val nonExpired = matchedForHost.filter { !it.isExpired(nowSec) }
                    if (nonExpired.isEmpty()) {
                        if (firstExpired == null) {
                            firstExpired = CookieResolution.Expired(profileId, displayUrl)
                        }
                        continue
                    }

                    val content = NetscapeCookieParser.formatAsNetscapeFile(nonExpired)
                    return CookieResolution.Matched(
                        profileId = profileId,
                        displayUrl = displayUrl,
                        filteredCookies = nonExpired,
                        filteredNetscapeContent = content,
                    )
                }
            }
        }

        return firstExpired ?: firstKeyReset ?: CookieResolution.NoMatch
    }

    inline fun <T> withTempCookieFileForUrl(
        targetUrl: String,
        preferredProfileId: Int? = null,
        knownProfileUrls: Map<Int, String> = emptyMap(),
        block: (resolution: CookieResolution, tempCookieFile: File?) -> T,
    ): T {
        val resolution = resolveCookiesForUrl(targetUrl, preferredProfileId, knownProfileUrls)
        if (resolution !is CookieResolution.Matched) {
            return block(resolution, null)
        }
        val tempFile = createTempCookieFile(resolution.filteredNetscapeContent)
        return try {
            block(resolution, tempFile)
        } finally {
            secureDeleteTempFile(tempFile)
        }
    }

    fun createTempCookieFile(content: String): File {
        val dir = tempDirProvider().apply { mkdirs() }
        applyOwnerOnlyDirPermissions(dir)
        val file = File(dir, "sc_${UUID.randomUUID()}.txt")
        file.writeText(content, Charsets.UTF_8)
        applyOwnerOnlyFilePermissions(file)
        return file
    }

    fun secureDeleteTempFile(file: File?) {
        if (file == null) return
        runCatching {
            if (file.exists()) {
                val len = file.length().coerceIn(0L, 4L * 1024L * 1024L).toInt()
                if (len > 0) {
                    file.writeBytes(ByteArray(len))
                }
                file.delete()
            }
        }
    }

    fun purgeStaleTempFiles(): Int {
        val dir = tempDirProvider()
        if (!dir.exists() || !dir.isDirectory) return 0
        var count = 0
        dir.listFiles()?.forEach { child ->
            if (child.isFile) {
                secureDeleteTempFile(child)
                count++
            }
        }
        return count
    }

    private fun isMetaRelevantToUrl(
        meta: CookieProfileMeta,
        targetUrl: String,
        targetHost: String,
    ): Boolean {
        val allowed = NetscapeCookieParser.allowedDomainsForTargetUrl(targetUrl)
        val domainMatched =
            meta.domains.any { d ->
                allowed.any { allowedDomain ->
                    NetscapeCookieParser.isSameOrSubdomain(d, allowedDomain) ||
                        NetscapeCookieParser.isSameOrSubdomain(allowedDomain, d)
                }
            }
        if (domainMatched) return true
        return isHostRelevant(meta.displayUrl, targetUrl, targetHost)
    }

    private fun isHostRelevant(urlOrHost: String, targetUrl: String, targetHost: String): Boolean {
        val h = NetscapeCookieParser.normalizeHost(urlOrHost) ?: return false
        val allowed = NetscapeCookieParser.allowedDomainsForTargetUrl(targetUrl)
        return allowed.any { allowedDomain ->
            NetscapeCookieParser.isSameOrSubdomain(h, allowedDomain) ||
                NetscapeCookieParser.isSameOrSubdomain(allowedDomain, h)
        } || NetscapeCookieParser.isSameOrSubdomain(targetHost, h)
    }

    private fun markKeyResetLocked(profileId: Int) {
        synchronized(lock) {
            val existing = metaFlowInternal.value[profileId] ?: return
            if (!existing.keyResetRequired) {
                updateMetaLocked(profileId, existing.copy(keyResetRequired = true))
            }
        }
    }

    private fun updateMetaLocked(profileId: Int, meta: CookieProfileMeta) {
        val next = metaFlowInternal.value.toMutableMap().apply { this[profileId] = meta }
        metaStore.saveAll(next)
        metaFlowInternal.value = next
    }
}

internal fun applyOwnerOnlyDirPermissions(dir: File) {
    runCatching {
        dir.setReadable(false, false)
        dir.setReadable(true, true)
        dir.setWritable(false, false)
        dir.setWritable(true, true)
        dir.setExecutable(false, false)
        dir.setExecutable(true, true)
    }
}

internal fun applyOwnerOnlyFilePermissions(file: File) {
    runCatching {
        file.setReadable(false, false)
        file.setReadable(true, true)
        file.setWritable(false, false)
        file.setWritable(true, true)
    }
}

class AndroidKeyStoreVaultCrypto(
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
) : VaultCrypto {
    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val DEFAULT_KEY_ALIAS = "drop_cookie_vault_aes_gcm_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val FORMAT_VERSION: Byte = 1
        private const val IV_LENGTH = 12
        private const val GCM_TAG_BITS = 128
    }

    private val secureRandom = SecureRandom()

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing =
            try {
                keyStore.getKey(keyAlias, null) as? SecretKey
            } catch (ex: UnrecoverableKeyException) {
                throw VaultCryptoException(
                    "Android Keystore key is no longer recoverable.",
                    ex,
                    keyInvalidated = true,
                )
            }
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec =
            KeyGenParameterSpec.Builder(
                    keyAlias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(false)
                .build()
        generator.init(spec)
        return generator.generateKey()
    }

    override fun encrypt(plainBytes: ByteArray): ByteArray {
        return try {
            val key = getOrCreateKey()
            val iv = ByteArray(IV_LENGTH).also { secureRandom.nextBytes(it) }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            val encrypted = cipher.doFinal(plainBytes)
            ByteArray(2 + iv.size + encrypted.size).apply {
                this[0] = FORMAT_VERSION
                this[1] = iv.size.toByte()
                System.arraycopy(iv, 0, this, 2, iv.size)
                System.arraycopy(encrypted, 0, this, 2 + iv.size, encrypted.size)
            }
        } catch (ex: KeyPermanentlyInvalidatedException) {
            throw VaultCryptoException("Keystore key invalidated.", ex, keyInvalidated = true)
        } catch (ex: GeneralSecurityException) {
            throw VaultCryptoException("Unable to encrypt cookie vault payload.", ex)
        }
    }

    override fun decrypt(cipherBytes: ByteArray): ByteArray {
        if (cipherBytes.size < 4) {
            throw VaultCryptoException("Corrupted vault payload.")
        }
        val version = cipherBytes[0]
        if (version != FORMAT_VERSION) {
            throw VaultCryptoException("Unsupported vault format version: $version.")
        }
        val ivLen = cipherBytes[1].toInt() and 0xFF
        if (ivLen <= 0 || cipherBytes.size <= 2 + ivLen) {
            throw VaultCryptoException("Corrupted vault header.")
        }
        val iv = cipherBytes.copyOfRange(2, 2 + ivLen)
        val payload = cipherBytes.copyOfRange(2 + ivLen, cipherBytes.size)
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val key =
                (keyStore.getKey(keyAlias, null) as? SecretKey)
                    ?: throw VaultCryptoException(
                        "Encryption key missing (key reset or backup restore).",
                        keyInvalidated = true,
                    )
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(payload)
        } catch (ex: KeyPermanentlyInvalidatedException) {
            throw VaultCryptoException("Keystore key permanently invalidated.", ex, keyInvalidated = true)
        } catch (ex: UnrecoverableKeyException) {
            throw VaultCryptoException("Keystore key cannot be recovered.", ex, keyInvalidated = true)
        } catch (ex: AEADBadTagException) {
            throw VaultCryptoException(
                "Cookie vault authentication failed (tampered or key mismatch).",
                ex,
                keyInvalidated = true,
            )
        } catch (ex: GeneralSecurityException) {
            throw VaultCryptoException("Unable to decrypt cookie vault payload.", ex)
        }
    }
}

class AppPrivateVaultStorage(
    private val vaultDir: File,
) : VaultStorage {
    private fun ensureDir(): File = vaultDir.apply { mkdirs(); applyOwnerOnlyDirPermissions(this) }

    private fun fileFor(profileId: Int): File = File(ensureDir(), "profile_$profileId.enc")

    override fun write(profileId: Int, bytes: ByteArray) {
        val target = fileFor(profileId)
        val tmp = File(ensureDir(), "profile_${profileId}.tmp")
        tmp.writeBytes(bytes)
        applyOwnerOnlyFilePermissions(tmp)
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            target.writeBytes(bytes)
            applyOwnerOnlyFilePermissions(target)
            tmp.delete()
        }
    }

    override fun read(profileId: Int): ByteArray? {
        val target = fileFor(profileId)
        if (!target.exists() || !target.isFile) return null
        return runCatching { target.readBytes() }.getOrNull()
    }

    override fun delete(profileId: Int): Boolean {
        val target = fileFor(profileId)
        if (!target.exists()) return false
        runCatching {
            val len = target.length().coerceIn(0L, 4L * 1024L * 1024L).toInt()
            if (len > 0) target.writeBytes(ByteArray(len))
        }
        return target.delete()
    }

    override fun listProfileIds(): Set<Int> {
        val dir = vaultDir
        if (!dir.exists() || !dir.isDirectory) return emptySet()
        return dir.listFiles()
            ?.mapNotNull { file ->
                val name = file.name
                if (name.startsWith("profile_") && name.endsWith(".enc")) {
                    name.removePrefix("profile_").removeSuffix(".enc").toIntOrNull()
                } else {
                    null
                }
            }
            ?.toSet()
            ?: emptySet()
    }
}

private class MmkvVaultMetaStore : VaultMetaStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val key = "drop_cookie_vault_meta_json"

    override fun loadAll(): Map<Int, CookieProfileMeta> {
        val raw = MMKV.defaultMMKV().decodeString(key).orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching { json.decodeFromString<Map<Int, CookieProfileMeta>>(raw) }
            .getOrDefault(emptyMap())
    }

    override fun saveAll(map: Map<Int, CookieProfileMeta>) {
        MMKV.defaultMMKV().encode(key, json.encodeToString(map))
    }
}

object CookieVault {
    private const val TAG = "CookieVault"

    val core: CookieVaultCore by lazy {
        val appCtx: Context = App.context
        val vaultRoot = File(appCtx.noBackupFilesDir ?: appCtx.filesDir, "cookies_vault")
        val tempRoot = File(appCtx.cacheDir, "temp_cookies")
        CookieVaultCore(
            crypto = AndroidKeyStoreVaultCrypto(),
            storage = AppPrivateVaultStorage(vaultRoot),
            metaStore = MmkvVaultMetaStore(),
            tempDirProvider = { tempRoot },
        )
    }

    val metaFlow: StateFlow<Map<Int, CookieProfileMeta>>
        get() = core.metaFlow

    fun getAllMeta(): Map<Int, CookieProfileMeta> = core.getAllMeta()

    fun getMeta(profileId: Int): CookieProfileMeta? = core.getMeta(profileId)

    fun saveProfilePayload(
        profileId: Int,
        displayUrl: String,
        rawNetscapeContent: String,
        source: CookieSource,
    ): CookieSaveResult = core.saveProfilePayload(profileId, displayUrl, rawNetscapeContent, source)

    fun readProfile(profileId: Int): VaultReadResult = core.readProfile(profileId)

    fun deleteProfile(profileId: Int) = core.deleteProfile(profileId)

    fun clearAll(profileIds: Iterable<Int> = emptyList()) = core.clearAll(profileIds)

    fun resolveCookiesForUrl(
        targetUrl: String,
        preferredProfileId: Int? = null,
        knownProfileUrls: Map<Int, String> = emptyMap(),
    ): CookieResolution = core.resolveCookiesForUrl(targetUrl, preferredProfileId, knownProfileUrls)

    inline fun <T> withTempCookieFileForUrl(
        targetUrl: String,
        preferredProfileId: Int? = null,
        knownProfileUrls: Map<Int, String> = emptyMap(),
        block: (resolution: CookieResolution, tempCookieFile: File?) -> T,
    ): T = core.withTempCookieFileForUrl(targetUrl, preferredProfileId, knownProfileUrls, block)

    fun purgeStaleTempFiles(): Int = core.purgeStaleTempFiles()

    suspend fun migrateLegacyProfiles() {
        val profiles = runCatching { DatabaseUtil.getCookieProfileList() }.getOrDefault(emptyList())
        profiles.forEach { profile: CookieProfile ->
            if (profile.content.isNotBlank()) {
                val res =
                    saveProfilePayload(
                        profileId = profile.id,
                        displayUrl = profile.url,
                        rawNetscapeContent = profile.content,
                        source = CookieSource.IMPORTED,
                    )
                if (res is CookieSaveResult.Success) {
                    Log.i(TAG, "Migrated legacy cookie profile id=${profile.id} to encrypted vault")
                }
                // Always scrub plaintext from Room cookie_profile table
                runCatching { DatabaseUtil.updateCookieProfile(profile.copy(content = "")) }
            }
        }
    }
}
