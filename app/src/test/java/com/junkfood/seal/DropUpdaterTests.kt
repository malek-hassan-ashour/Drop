package com.junkfood.seal

import com.junkfood.seal.util.UpdateUtil
import com.junkfood.seal.util.UpdateUtil.AssetsItem
import com.junkfood.seal.util.UpdateUtil.Release
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DropUpdaterTests {

    @get:Rule val tempFolder = TemporaryFolder()

    @Test
    fun selectLatestRelease_filtersDraftsAndHonorsStableOnly() {
        val draft = Release(tagName = "v9.9.9", draft = true, preRelease = false)
        val stable = Release(tagName = "v2.1.0", draft = false, preRelease = false)
        val beta = Release(tagName = "v2.2.0-beta.1", draft = false, preRelease = true)

        val stablePick = UpdateUtil.selectLatestRelease(listOf(draft, stable, beta), stableOnly = true)
        assertEquals("v2.1.0", stablePick?.tagName)

        val previewPick = UpdateUtil.selectLatestRelease(listOf(draft, stable, beta), stableOnly = false)
        assertEquals("v2.2.0-beta.1", previewPick?.tagName)
    }

    @Test
    fun isNewerRelease_checksVersionCodeAndSemverFallback() {
        val codeNewer =
            Release(
                tagName = "v2.0.0",
                body = "Release notes\n- versionCode: 200_000_200",
                draft = false,
            )
        assertTrue(UpdateUtil.isNewerRelease("2.0.0", 200_000_150L, codeNewer))
        assertFalse(UpdateUtil.isNewerRelease("2.0.0", 200_000_200L, codeNewer))

        val semverNewer = Release(tagName = "v2.1.0", body = "Bug fixes", draft = false)
        assertTrue(UpdateUtil.isNewerRelease("2.0.0", 200_000_150L, semverNewer))
        assertFalse(UpdateUtil.isNewerRelease("2.1.0", 200_000_150L, semverNewer))

        val draftNewer = Release(tagName = "v3.0.0", draft = true)
        assertFalse(UpdateUtil.isNewerRelease("2.0.0", 200_000_150L, draftNewer))
    }

    @Test
    fun parseVersionCodeFromText_handlesSeparators() {
        assertEquals(
            200000300L,
            UpdateUtil.parseVersionCodeFromText(null, "versionCode: 200_000_300"),
        )
        assertEquals(
            200000400L,
            UpdateUtil.parseVersionCodeFromText("version_code=200000400"),
        )
        assertNull(UpdateUtil.parseVersionCodeFromText("no version code here"))
    }

    @Test
    fun selectCompatibleApkAsset_prefersSupportedAbiThenUniversalAndIgnoresNonApk() {
        val shaAsset =
            AssetsItem(
                name = "Drop-Downloader-v2.1.0-arm64-v8a.apk.sha256",
                browserDownloadUrl = "https://example.com/sha",
            )
        val universal =
            AssetsItem(
                name = "Drop-Downloader-v2.1.0-universal-release.apk",
                browserDownloadUrl = "https://example.com/universal.apk",
            )
        val arm64 =
            AssetsItem(
                name = "Drop-Downloader-v2.1.0-arm64-v8a-release.apk",
                browserDownloadUrl = "https://example.com/arm64.apk",
            )
        val x86 =
            AssetsItem(
                name = "Drop-Downloader-v2.1.0-x86_64-release.apk",
                browserDownloadUrl = "https://example.com/x86_64.apk",
            )

        val pickedArm64 =
            UpdateUtil.selectCompatibleApkAsset(
                assets = listOf(shaAsset, universal, x86, arm64),
                supportedAbis = listOf("arm64-v8a", "armeabi-v7a"),
            )
        assertEquals(arm64.name, pickedArm64?.name)

        val pickedUniversal =
            UpdateUtil.selectCompatibleApkAsset(
                assets = listOf(shaAsset, x86, universal),
                supportedAbis = listOf("arm64-v8a"),
            )
        assertEquals(universal.name, pickedUniversal?.name)

        val noApk = UpdateUtil.selectCompatibleApkAsset(listOf(shaAsset), listOf("arm64-v8a"))
        assertNull(noApk)
    }

    @Test
    fun sha256ExtractionAndFileVerification_detectTampering() {
        val sampleFile: File = tempFolder.newFile("drop-test.apk")
        sampleFile.writeText("drop-downloader-binary-payload")
        val actualHash = UpdateUtil.computeSha256Hex(sampleFile)
        assertEquals(64, actualHash.length)

        val checksumBody =
            """
            ### Drop Downloader v2.1.0
            - SHA-256: $actualHash
            """.trimIndent()
        val extracted =
            UpdateUtil.extractExpectedSha256(
                releaseBody = checksumBody,
                checksumFileContent = null,
                assetName = "Drop-Downloader-v2.1.0-universal-release.apk",
            )
        assertNotNull(extracted)
        assertEquals(actualHash, extracted)
        assertTrue(UpdateUtil.verifySha256(sampleFile, extracted))

        val tamperedHash = "0".repeat(64)
        assertFalse(UpdateUtil.verifySha256(sampleFile, tamperedHash))
        assertTrue(UpdateUtil.verifySha256(sampleFile, null))
    }

    @Test
    fun verifyPackageArchiveInfo_enforcesPackageIdAndSigningCertMatch() {
        assertTrue(
            UpdateUtil.verifyPackageArchiveInfo(
                expectedPackageName = "com.malek.dropdownloader",
                archivePackageName = "com.malek.dropdownloader",
                expectedCertDigests = setOf("abc123"),
                archiveCertDigests = setOf("abc123"),
            )
        )
        assertFalse(
            UpdateUtil.verifyPackageArchiveInfo(
                expectedPackageName = "com.malek.dropdownloader",
                archivePackageName = "com.other.app",
                expectedCertDigests = setOf("abc123"),
                archiveCertDigests = setOf("abc123"),
            )
        )
        assertFalse(
            UpdateUtil.verifyPackageArchiveInfo(
                expectedPackageName = "com.malek.dropdownloader",
                archivePackageName = "com.malek.dropdownloader",
                expectedCertDigests = setOf("abc123"),
                archiveCertDigests = setOf("different"),
            )
        )
        assertFalse(
            UpdateUtil.verifyPackageArchiveInfo(
                expectedPackageName = "com.malek.dropdownloader",
                archivePackageName = "com.malek.dropdownloader",
                expectedCertDigests = emptySet(),
                archiveCertDigests = setOf("abc123"),
            )
        )
    }
}
