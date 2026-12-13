package com.junkfood.seal.util

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.annotation.CheckResult
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.junkfood.seal.App.Companion.context
import com.junkfood.seal.R
import java.io.File
import java.util.Locale

const val AUDIO_REGEX = "(mp3|aac|opus|m4a)$"
const val THUMBNAIL_REGEX = "\\.(jpg|jpeg|png|webp)$"
const val SUBTITLE_REGEX = "\\.(lrc|vtt|srt|ass|json3|srv.|ttml)$"
private const val PRIVATE_DIRECTORY_SUFFIX = ".Drop"

object FileUtil {
    fun openFileFromResult(downloadResult: Result<List<String>>) {
        val filePaths = downloadResult.getOrNull()
        if (filePaths.isNullOrEmpty()) return
        openFile(filePaths.first()) {
            ToastUtil.makeToastSuspend(context.getString(R.string.file_unavailable))
        }
    }

    inline fun openFile(path: String, onFailureCallback: (Throwable) -> Unit) =
        path
            .runCatching {
                createIntentForOpeningFile(this)?.run { context.startActivity(this) }
                    ?: throw Exception()
            }
            .onFailure { onFailureCallback(it) }

    private fun createIntentForFile(path: String?): Intent? {
        if (path == null) return null

        val uri =
            path
                .runCatching {
                    DocumentFile.fromSingleUri(context, Uri.parse(path)).run {
                        if (this?.exists() == true) {
                            this.uri
                        } else if (File(this@runCatching).exists()) {
                            FileProvider.getUriForFile(
                                context,
                                context.getFileProvider(),
                                File(this@runCatching),
                            )
                        } else null
                    }
                }
                .getOrNull() ?: return null

        return Intent().apply {
            flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            data = uri
        }
    }

    fun createIntentForOpeningFile(path: String?): Intent? =
        createIntentForFile(path)?.let {
            it.apply {
                action = (Intent.ACTION_VIEW)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

    fun createIntentForSharingFile(path: String?): Intent? =
        createIntentForFile(path)?.apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_STREAM, data)
            val mimeType = data?.let { context.contentResolver.getType(it) } ?: "media/*"
            setDataAndType(this.data, mimeType)
            clipData = ClipData(null, arrayOf(mimeType), ClipData.Item(data))
        }

    fun Context.getFileProvider() = "$packageName.provider"

    fun String.getFileSize(): Long =
        this.run {
            val length = File(this).length()
            if (length == 0L) DocumentFile.fromSingleUri(context, Uri.parse(this))?.length() ?: 0L
            else length
        }

    fun String.getFileName(): String =
        this.run {
            File(this).nameWithoutExtension.ifEmpty {
                DocumentFile.fromSingleUri(context, Uri.parse(this))?.name ?: "video"
            }
        }

    fun deleteFile(path: String) =
        path.runCatching {
            if (!File(path).delete()) DocumentFile.fromSingleUri(context, Uri.parse(this))?.delete()
        }

    internal fun isValidFinalMediaFile(file: File): Boolean =
        file.exists() &&
            file.isFile &&
            file.length() > 0L &&
            !file.isHidden &&
            !isTemporaryOrAuxiliaryFile(file.name)

    internal fun selectValidMediaPathsInDir(
        title: String,
        downloadDir: String,
        videoId: String = "",
        minLastModifiedMs: Long = 0L,
        preferredPaths: List<String> = emptyList(),
    ): List<String> {
        val preferredValid =
            preferredPaths
                .distinct()
                .map(::File)
                .filter(::isValidFinalMediaFile)
                .map { it.absolutePath }

        val root = File(downloadDir)
        val scannedMatched =
            if (root.exists() && root.isDirectory) {
                val candidateFiles =
                    root
                        .walkTopDown()
                        .filter(::isValidFinalMediaFile)
                        .toList()

                val idMarker = if (videoId.isNotBlank()) "[$videoId]" else ""
                candidateFiles
                    .filter { file ->
                        (idMarker.isNotEmpty() && file.name.contains(idMarker)) ||
                            (title.isNotBlank() && file.absolutePath.contains(title)) ||
                            (minLastModifiedMs > 0L && file.lastModified() >= minLastModifiedMs)
                    }
                    .sortedByDescending { it.lastModified() }
                    .map { it.absolutePath }
            } else {
                emptyList()
            }

        return (preferredValid.asReversed() + scannedMatched).distinct()
    }

    @CheckResult
    fun scanFileToMediaLibraryPostDownload(
        title: String,
        downloadDir: String,
        videoId: String = "",
        minLastModifiedMs: Long = 0L,
        preferredPaths: List<String> = emptyList(),
    ): List<String> {
        val matched =
            selectValidMediaPathsInDir(
                    title = title,
                    downloadDir = downloadDir,
                    videoId = videoId,
                    minLastModifiedMs = minLastModifiedMs,
                    preferredPaths = preferredPaths,
                )
                .toMutableList()

        if (matched.isNotEmpty()) {
            MediaScannerConnection.scanFile(context, matched.toTypedArray(), null, null)
            matched.removeAll {
                it.contains(Regex(THUMBNAIL_REGEX, RegexOption.IGNORE_CASE)) ||
                    it.contains(Regex(SUBTITLE_REGEX, RegexOption.IGNORE_CASE))
            }
        }
        return matched
    }

    private fun isTemporaryOrAuxiliaryFile(fileName: String): Boolean {
        val lower = fileName.lowercase()
        return lower.endsWith(".part") ||
            lower.endsWith(".ytdl") ||
            lower.endsWith(".temp") ||
            lower.endsWith(".tmp") ||
            lower.endsWith(".aria2") ||
            lower == ".nomedia" ||
            lower.contains(Regex(THUMBNAIL_REGEX, RegexOption.IGNORE_CASE)) ||
            lower.contains(Regex(SUBTITLE_REGEX, RegexOption.IGNORE_CASE))
    }

    fun isDirectoryWritable(dir: File): Boolean {
        return runCatching {
                if (!dir.exists() && !dir.mkdirs()) {
                    return@runCatching false
                }
                if (!dir.isDirectory) return@runCatching false
                val probe = File(dir, ".drop_write_probe_${System.nanoTime()}")
                if (probe.createNewFile()) {
                    probe.delete()
                    true
                } else {
                    false
                }
            }
            .getOrDefault(false)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    @CheckResult
    fun publishFilesToMediaStore(
        stagingDir: File,
        relativeSubDir: String,
    ): Result<List<String>> {
        val uriList = mutableListOf<String>()
        val cleanSubDir =
            relativeSubDir.trim('/').ifBlank { "Drop" }
        val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$cleanSubDir"
        val resolver = context.contentResolver

        val result =
            stagingDir.runCatching {
                walkTopDown()
                    .filter { it.isFile && it.length() > 0L && !it.isHidden && !isTemporaryOrAuxiliaryFile(it.name) }
                    .sortedByDescending { it.lastModified() }
                    .forEach { file ->
                        val mimeType = resolveMimeType(file)
                        val values =
                            ContentValues().apply {
                                put(MediaStore.Downloads.DISPLAY_NAME, file.name)
                                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                                put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
                                put(MediaStore.Downloads.IS_PENDING, 1)
                            }
                        val collection =
                            MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                        val destUri = resolver.insert(collection, values) ?: return@forEach
                        try {
                            resolver.openOutputStream(destUri)?.use { outputStream ->
                                file.inputStream().use { inputStream ->
                                    inputStream.copyTo(outputStream)
                                }
                            }
                                ?: throw IllegalStateException("Unable to open MediaStore output stream")
                            values.clear()
                            values.put(MediaStore.Downloads.IS_PENDING, 0)
                            resolver.update(destUri, values, null, null)
                            uriList.add(destUri.toString())
                        } catch (th: Throwable) {
                            resolver.delete(destUri, null, null)
                            throw th
                        }
                    }
                if (uriList.isEmpty()) {
                    throw IllegalStateException("Download completed without producing a non-empty media file.")
                }
                uriList.toList()
            }
        stagingDir.deleteRecursively()
        return result
    }

    fun scanDownloadDirectoryToMediaLibrary(downloadDir: String) =
        File(downloadDir)
            .walkTopDown()
            .filter { it.isFile }
            .map { it.absolutePath }
            .run {
                MediaScannerConnection.scanFile(context, this.toList().toTypedArray(), null, null)
            }

    @CheckResult
    fun moveFilesToSdcard(tempPath: File, sdcardUri: String): Result<List<String>> {
        val uriList = mutableListOf<String>()
        val destDir =
            Uri.parse(sdcardUri).run {
                DocumentsContract.buildDocumentUriUsingTree(
                    this,
                    DocumentsContract.getTreeDocumentId(this),
                )
            }
        val res =
            tempPath.runCatching {
                walkTopDown().forEach {
                    if (it.isDirectory) return@forEach
                    if (it.length() <= 0L) return@forEach
                    if (isTemporaryOrAuxiliaryFile(it.name)) return@forEach
                    val mimeType = resolveMimeType(it)

                    val destUri =
                        DocumentsContract.createDocument(
                            context.contentResolver,
                            destDir,
                            mimeType,
                            it.name,
                        ) ?: return@forEach

                    context.contentResolver.openOutputStream(destUri)?.use { outputStream ->
                        it.inputStream().use { inputStream ->
                            inputStream.copyTo(outputStream)
                        }
                    } ?: return@forEach
                    uriList.add(destUri.toString())
                }
                if (uriList.isEmpty()) {
                    throw IllegalStateException("Download completed without producing a non-empty media file.")
                }
                uriList
            }
        tempPath.deleteRecursively()
        return res
    }

    private fun resolveMimeType(file: File): String {
        val ext = file.extension.lowercase(Locale.US)
        val platformMime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        if (!platformMime.isNullOrBlank()) return platformMime
        return when (ext) {
            "mp4", "m4v" -> "video/mp4"
            "mov" -> "video/quicktime"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "3gp" -> "video/3gpp"
            "avi" -> "video/x-msvideo"
            "flv" -> "video/x-flv"
            "ts" -> "video/mp2t"
            "m4a" -> "audio/mp4"
            "mp3" -> "audio/mpeg"
            "opus" -> "audio/opus"
            "ogg" -> "audio/ogg"
            "aac" -> "audio/aac"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            else -> "application/octet-stream"
        }
    }

    fun clearTempFiles(downloadDir: File): Int {
        if (!downloadDir.exists()) return 0
        var count = 0
        downloadDir.walkTopDown().forEach {
            if (it.isFile && !it.isHidden) {
                if (it.delete()) count++
            }
        }
        return count
    }

    fun clearAllTaskTempFiles(activeTaskIds: Set<String> = emptySet()): Int {
        val activeHashes = activeTaskIds.map { it.hashCode().toString() }.toSet()
        val activeStagingNames = activeTaskIds.map { "task_${it.hashCode()}" }.toSet()
        var count = 0

        count += clearTempFiles(getExternalTempDir())
        count += clearTempFiles(context.getInternalTempDir())

        val ytdlpTmpRoot = File(context.cacheDir, "ytdlp_tmp")
        if (ytdlpTmpRoot.exists() && ytdlpTmpRoot.isDirectory) {
            ytdlpTmpRoot.listFiles()?.forEach { child ->
                if (child.name !in activeHashes) {
                    if (child.isDirectory) {
                        count += child.walkTopDown().count { it.isFile && !it.isHidden }
                        child.deleteRecursively()
                    } else if (child.isFile && !child.isHidden && child.delete()) {
                        count++
                    }
                }
            }
        }

        listOfNotNull(
                context.getExternalFilesDir("DropStaging"),
                File(context.filesDir, "DropStaging"),
            )
            .distinctBy { it.absolutePath }
            .forEach { stagingRoot ->
                if (stagingRoot.exists() && stagingRoot.isDirectory) {
                    stagingRoot.listFiles()?.forEach { child ->
                        if (child.name !in activeStagingNames) {
                            if (child.isDirectory) {
                                count += child.walkTopDown().count { it.isFile && !it.isHidden }
                                child.deleteRecursively()
                            } else if (child.isFile && !child.isHidden && child.delete()) {
                                count++
                            }
                        }
                    }
                }
            }

        return count
    }

    fun Context.getConfigDirectory(): File = cacheDir

    fun Context.getConfigFile(suffix: String = "") = File(getConfigDirectory(), "config$suffix.txt")

    fun Context.getCookiesFile() = File(getConfigDirectory(), "cookies.txt")

    fun getTaskTempDir(taskId: String): File =
        File(context.cacheDir, "ytdlp_tmp/${taskId.hashCode()}").apply { mkdirs() }

    fun getStagingDownloadDir(taskId: String): File =
        (context.getExternalFilesDir("DropStaging") ?: File(context.filesDir, "DropStaging"))
            .resolve("task_${taskId.hashCode()}")
            .apply { mkdirs() }

    fun getExternalTempDir() =
        File(getExternalDownloadDirectory(), "tmp").apply {
            mkdirs()
            createEmptyFile(".nomedia")
        }

    fun Context.getSdcardTempDir(child: String?): File =
        getExternalTempDir().run { child?.let { resolve(it) } ?: this }

    fun Context.getArchiveFile(): File = filesDir.createEmptyFile("archive.txt").getOrThrow()

    fun Context.getInternalTempDir() = File(filesDir, "tmp")

    internal fun getExternalDownloadDirectory() =
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Drop")
            .also { it.mkdirs() }

    internal fun getExternalPrivateDownloadDirectory() =
        File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            PRIVATE_DIRECTORY_SUFFIX,
        )

    fun File.createEmptyFile(fileName: String): Result<File> =
        this.runCatching {
                mkdirs()
                resolve(fileName).apply { this@apply.createNewFile() }
            }
            .onFailure { it.printStackTrace() }

    fun writeContentToFile(content: String, file: File): File = file.apply { writeText(content) }

    fun getRealPath(treeUri: Uri): String {
        val path: String = treeUri.path.toString()
        Log.d(TAG, path)
        if (!path.contains("primary:")) {
            ToastUtil.makeToast("This directory is not supported")
            return getExternalDownloadDirectory().absolutePath
        }
        val last: String = path.split("primary:").last()
        return Environment.getExternalStorageDirectory().absolutePath + "/$last"
    }

    private const val TAG = "FileUtil"
}
