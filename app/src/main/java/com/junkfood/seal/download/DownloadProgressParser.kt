package com.junkfood.seal.download

import java.util.Locale
import kotlin.math.roundToLong

data class ParsedDownloadProgress(
    val percentage: Float? = null,
    val downloadedBytes: Long? = null,
    val totalBytes: Long? = null,
    val speedBytesPerSec: Double = 0.0,
    val etaText: String = "",
)

object DownloadProgressParser {
    private val PERCENT_REGEX = Regex("""(\d+(?:\.\d+)?)\s*%""")
    private val TOTAL_SIZE_REGEX =
        Regex("""\bof\s+~?\s*(\d+(?:\.\d+)?)\s*(TiB|GiB|MiB|KiB|TB|GB|MB|KB|B)\b""", RegexOption.IGNORE_CASE)
    private val DOWNLOADED_DIRECT_REGEX =
        Regex("""\[download]\s+(\d+(?:\.\d+)?)\s*(TiB|GiB|MiB|KiB|TB|GB|MB|KB|B)\s+at\b""", RegexOption.IGNORE_CASE)
    private val SPEED_REGEX =
        Regex("""(\d+(?:\.\d+)?)\s*(TiB|GiB|MiB|KiB|TB|GB|MB|KB|B)/s""", RegexOption.IGNORE_CASE)
    private val ETA_REGEX = Regex("""\bETA\s+([0-9:]+)""", RegexOption.IGNORE_CASE)

    fun parseSizeToBytes(valueText: String, unitText: String): Long? {
        val value = valueText.toDoubleOrNull() ?: return null
        if (value < 0.0) return null
        val multiplier =
            when (unitText.lowercase(Locale.ROOT)) {
                "tib" -> 1024.0 * 1024.0 * 1024.0 * 1024.0
                "gib" -> 1024.0 * 1024.0 * 1024.0
                "mib" -> 1024.0 * 1024.0
                "kib" -> 1024.0
                "tb" -> 1_000_000_000_000.0
                "gb" -> 1_000_000_000.0
                "mb" -> 1_000_000.0
                "kb" -> 1_000.0
                "b" -> 1.0
                else -> return null
            }
        return (value * multiplier).roundToLong()
    }

    fun parseLine(line: String, fallbackPercent: Float? = null): ParsedDownloadProgress {
        val pct =
            PERCENT_REGEX.find(line)?.groupValues?.getOrNull(1)?.toFloatOrNull()?.coerceIn(0f, 100f)
                ?: fallbackPercent?.takeIf { it in 0f..100f }
        val totalMatch = TOTAL_SIZE_REGEX.find(line)
        val totalBytes =
            totalMatch?.let { parseSizeToBytes(it.groupValues[1], it.groupValues[2]) }
        val directDownloaded =
            DOWNLOADED_DIRECT_REGEX.find(line)?.let {
                parseSizeToBytes(it.groupValues[1], it.groupValues[2])
            }
        val downloadedBytes =
            when {
                directDownloaded != null -> directDownloaded
                pct != null && totalBytes != null && totalBytes > 0L ->
                    ((pct / 100.0) * totalBytes).roundToLong().coerceIn(0L, totalBytes)
                else -> null
            }
        val speedMatch = SPEED_REGEX.find(line)
        val speedBytesPerSec =
            speedMatch
                ?.let { parseSizeToBytes(it.groupValues[1], it.groupValues[2])?.toDouble() }
                ?: 0.0
        val eta = ETA_REGEX.find(line)?.groupValues?.getOrNull(1).orEmpty()
        return ParsedDownloadProgress(
            percentage = pct,
            downloadedBytes = downloadedBytes,
            totalBytes = totalBytes,
            speedBytesPerSec = speedBytesPerSec,
            etaText = eta,
        )
    }

    fun formatBytesCompact(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kib = 1024.0
        val mib = kib * 1024.0
        val gib = mib * 1024.0
        return when {
            bytes >= gib -> String.format(Locale.US, "%.2f GB", bytes / gib)
            bytes >= mib -> String.format(Locale.US, "%.1f MB", bytes / mib)
            bytes >= kib -> String.format(Locale.US, "%.0f KB", bytes / kib)
            else -> "$bytes B"
        }
    }
}
