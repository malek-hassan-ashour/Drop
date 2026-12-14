package com.junkfood.seal

import com.junkfood.seal.util.AppPrivateVaultStorage
import com.junkfood.seal.util.CookieParseResult
import com.junkfood.seal.util.CookieProfileMeta
import com.junkfood.seal.util.CookieResolution
import com.junkfood.seal.util.CookieSaveResult
import com.junkfood.seal.util.CookieSource
import com.junkfood.seal.util.CookieVaultCore
import com.junkfood.seal.util.NetscapeCookieParser
import com.junkfood.seal.util.VaultCrypto
import com.junkfood.seal.util.VaultCryptoException
import com.junkfood.seal.util.VaultMetaStore
import com.junkfood.seal.util.VaultReadResult
import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CookieSupportTests {

    private lateinit var rootDir: File

    @Before
    fun setUp() {
        rootDir = Files.createTempDirectory("drop_cookie_vault_test").toFile()
    }

    @After
    fun tearDown() {
        rootDir.deleteRecursively()
    }

    private class TestXorCrypto(var keyVersion: Int = 1, var failDecrypt: Boolean = false) : VaultCrypto {
        override fun encrypt(plainBytes: ByteArray): ByteArray {
            val mask = (0x5A + keyVersion).toByte()
            return byteArrayOf(keyVersion.toByte()) + plainBytes.map { (it.toInt() xor mask.toInt()).toByte() }.toByteArray()
        }

        override fun decrypt(cipherBytes: ByteArray): ByteArray {
            if (failDecrypt || cipherBytes.isEmpty() || cipherBytes[0].toInt() != keyVersion) {
                throw VaultCryptoException("Key invalidated or tampered", keyInvalidated = true)
            }
            val mask = (0x5A + keyVersion).toByte()
            return cipherBytes.drop(1).map { (it.toInt() xor mask.toInt()).toByte() }.toByteArray()
        }
    }

    private class InMemoryMetaStore : VaultMetaStore {
        private var data: Map<Int, CookieProfileMeta> = emptyMap()
        override fun loadAll(): Map<Int, CookieProfileMeta> = data
        override fun saveAll(map: Map<Int, CookieProfileMeta>) {
            data = map
        }
    }

    @Test
    fun netscapeParser_acceptsValidAndHttpOnlyLines() {
        val nowSec = 1_750_000_000L
        val futureSec = nowSec + 86_400L
        val raw =
            """
            # Netscape HTTP Cookie File
            # This is a comment

            .youtube.com	TRUE	/	TRUE	$futureSec	SAPISID	abc_secret_1
            #HttpOnly_.youtube.com	TRUE	/	TRUE	$futureSec	__Secure-3PSID	xyz_secret_2
            instagram.com	FALSE	/	TRUE	0	sessionid	ig_session_3
            """
                .trimIndent()

        val result = NetscapeCookieParser.parseNetscapeCookies(raw, nowEpochSec = nowSec)
        assertTrue(result is CookieParseResult.Valid)
        val valid = result as CookieParseResult.Valid
        assertEquals(3, valid.cookies.size)
        assertFalse(valid.allExpired)
        assertTrue(valid.normalizedContent.contains("#HttpOnly_.youtube.com"))
        assertTrue(valid.domains.contains("youtube.com"))
        assertTrue(valid.domains.contains("instagram.com"))
    }

    @Test
    fun netscapeParser_rejectsEmptyHtmlJsonBinaryAndMalformedInputs() {
        assertTrue(NetscapeCookieParser.parseNetscapeCookies("") is CookieParseResult.Invalid)
        assertTrue(NetscapeCookieParser.parseNetscapeCookies("   \n\t ") is CookieParseResult.Invalid)
        assertTrue(NetscapeCookieParser.parseNetscapeCookies("<!DOCTYPE html><html></html>") is CookieParseResult.Invalid)
        assertTrue(NetscapeCookieParser.parseNetscapeCookies("""{"cookies": []}""") is CookieParseResult.Invalid)
        assertTrue(NetscapeCookieParser.parseNetscapeCookies("binary\u0000data") is CookieParseResult.Invalid)
        assertTrue(
            NetscapeCookieParser.parseNetscapeCookies(".youtube.com\tTRUE\t/\tNOT_A_BOOL\t12345\tSID\tval")
                is CookieParseResult.Invalid
        )
    }

    @Test
    fun netscapeParser_detectsAllExpiredSessionsCorrectly() {
        val nowSec = 1_800_000_000L
        val pastSec = nowSec - 3600L
        val raw =
            """
            .youtube.com	TRUE	/	TRUE	$pastSec	SAPISID	expired_val_1
            .youtube.com	TRUE	/	TRUE	$pastSec	SID	expired_val_2
            """
                .trimIndent()
        val res = NetscapeCookieParser.parseNetscapeCookies(raw, nowEpochSec = nowSec) as CookieParseResult.Valid
        assertTrue(res.allExpired)
        assertEquals(2, res.expiredCount)
    }

    @Test
    fun webViewHeaderBuilder_preservesEqualsSignsInCookieValues() {
        val parsed =
            NetscapeCookieParser.buildFromWebViewHeaders(
                originUrl = "https://www.youtube.com",
                urlCookieHeaders =
                    mapOf(
                        "https://www.youtube.com" to "PREF=tz=America.Los_Angeles; VISITOR_INFO1_LIVE=tokenBase64==; SID=abc123",
                        "https://accounts.google.com" to "SAPISID=gauth_val/123=",
                    ),
            )
        assertTrue(parsed is CookieParseResult.Valid)
        val valid = parsed as CookieParseResult.Valid
        val visitor = valid.cookies.first { it.name == "VISITOR_INFO1_LIVE" }
        assertEquals("tokenBase64==", visitor.value)
        val pref = valid.cookies.first { it.name == "PREF" }
        assertEquals("tz=America.Los_Angeles", pref.value)
    }

    @Test
    fun domainScopeMatcher_isolatesCookiesAcrossUnrelatedSites() {
        val futureSec = 2_000_000_000L
        val raw =
            """
            .youtube.com	TRUE	/	TRUE	$futureSec	YSC	yt_val
            .google.com	TRUE	/	TRUE	$futureSec	SAPISID	google_val
            .instagram.com	TRUE	/	TRUE	$futureSec	sessionid	ig_val
            .evil-youtube.com	TRUE	/	TRUE	$futureSec	trap	evil_val
            .github.com	TRUE	/	TRUE	$futureSec	user_session	gh_val
            """
                .trimIndent()
        val parsed = NetscapeCookieParser.parseNetscapeCookies(raw, nowEpochSec = 1_700_000_000L) as CookieParseResult.Valid

        val ytCookies =
            NetscapeCookieParser.filterCookiesForUrl(
                parsed.cookies,
                "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                excludeExpired = true,
                nowEpochSec = 1_700_000_000L,
            )
        val ytDomains = ytCookies.map { it.domain }.toSet()
        assertTrue(ytDomains.contains(".youtube.com"))
        assertTrue(ytDomains.contains(".google.com"))
        assertFalse(ytDomains.contains(".instagram.com"))
        assertFalse(ytDomains.contains(".evil-youtube.com"))
        assertFalse(ytDomains.contains(".github.com"))

        val igCookies =
            NetscapeCookieParser.filterCookiesForUrl(
                parsed.cookies,
                "https://www.instagram.com/reel/abc/",
                excludeExpired = true,
                nowEpochSec = 1_700_000_000L,
            )
        assertEquals(listOf(".instagram.com"), igCookies.map { it.domain })
    }

    @Test
    fun cookieVaultCore_encryptsAtRestAndWipesTempFileUnconditionally() {
        val nowMs = 1_700_000_000_000L
        val futureSec = 1_900_000_000L
        val crypto = TestXorCrypto()
        val vaultDir = File(rootDir, "vault")
        val tempDir = File(rootDir, "temp")
        val storage = AppPrivateVaultStorage(vaultDir)
        val metaStore = InMemoryMetaStore()
        val vault =
            CookieVaultCore(
                crypto = crypto,
                storage = storage,
                metaStore = metaStore,
                tempDirProvider = { tempDir },
                nowMillisProvider = { nowMs },
            )

        val raw =
            """
            .youtube.com	TRUE	/	TRUE	$futureSec	SAPISID	super_secret_yt_token
            .instagram.com	TRUE	/	TRUE	$futureSec	sessionid	super_secret_ig_token
            """
                .trimIndent()

        val saveRes = vault.saveProfilePayload(1, "https://www.youtube.com", raw, CookieSource.IMPORTED)
        assertTrue(saveRes is CookieSaveResult.Success)

        // Verify stored .enc file does not expose plaintext secrets on disk
        val encFile = File(vaultDir, "profile_1.enc")
        assertTrue(encFile.exists())
        val onDiskText = encFile.readBytes().toString(Charsets.UTF_8)
        assertFalse(onDiskText.contains("super_secret_yt_token"))
        assertFalse(onDiskText.contains("super_secret_ig_token"))

        // Verify scoped temp file contains ONLY youtube cookies and is deleted after use
        var observedTempFile: File? = null
        try {
            vault.withTempCookieFileForUrl("https://youtu.be/dQw4w9WgXcQ") { res, file ->
                assertTrue(res is CookieResolution.Matched)
                assertNotNull(file)
                observedTempFile = file
                val tempContent = file!!.readText()
                assertTrue(tempContent.contains("super_secret_yt_token"))
                assertFalse(tempContent.contains("super_secret_ig_token"))
                throw RuntimeException("Simulated download failure")
            }
        } catch (_: RuntimeException) {
            // expected
        }
        assertNotNull(observedTempFile)
        assertFalse("Temp cookie file must be wiped and deleted even on failure", observedTempFile!!.exists())

        // Verify unrelated URL returns NoMatch even if preferredProfileId=1 is passed
        val unrelatedRes =
            vault.resolveCookiesForUrl("https://vimeo.com/123456", preferredProfileId = 1)
        assertTrue(unrelatedRes is CookieResolution.NoMatch)

        // Verify key invalidation marks keyResetRequired cleanly without crash
        crypto.keyVersion = 2
        val invalidatedRead = vault.readProfile(1)
        assertTrue(invalidatedRead is VaultReadResult.KeyResetOrCorrupted)
        assertTrue(vault.getMeta(1)?.keyResetRequired == true)

        // Verify profile deletion removes encrypted storage & metadata
        vault.deleteProfile(1)
        assertFalse(encFile.exists())
        assertTrue(vault.getAllMeta().isEmpty())
    }
}
