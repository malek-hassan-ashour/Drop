package com.junkfood.seal.util

import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.player.MediaKind
import com.junkfood.seal.player.PlaybackRepository
import java.io.File

data class DownloadStatisticsSummary(
    val totalFiles: Int,
    val availableFiles: Int,
    val missingFiles: Int,
    val totalSizeBytes: Long,
    val countByKind: Map<MediaKind, Int>,
    val bytesByKind: Map<MediaKind, Long>,
)

object DownloadStatisticsCalculator {
    fun compute(
        history: List<DownloadedVideoInfo>,
        fileSizeMap: Map<Int, Long>,
        fileSizeResolver: (DownloadedVideoInfo) -> Long = { info ->
            val mapped = fileSizeMap[info.id] ?: 0L
            if (mapped > 0L) mapped
            else if (!info.videoPath.startsWith("content://")) {
                runCatching { File(info.videoPath).takeIf { it.exists() }?.length() ?: 0L }
                    .getOrDefault(0L)
            } else {
                0L
            }
        },
        availabilityChecker: (String) -> Boolean = { PlaybackRepository.isFileAvailable(it) },
    ): DownloadStatisticsSummary {
        val countByKind = MediaKind.entries.associateWith { 0 }.toMutableMap()
        val bytesByKind = MediaKind.entries.associateWith { 0L }.toMutableMap()
        var availableFiles = 0
        var totalSizeBytes = 0L

        history.forEach { info ->
            val kind = PlaybackRepository.classifyFileExtension(info.videoPath)
            val size = fileSizeResolver(info).coerceAtLeast(0L)
            countByKind[kind] = (countByKind[kind] ?: 0) + 1
            bytesByKind[kind] = (bytesByKind[kind] ?: 0L) + size
            totalSizeBytes += size
            if (availabilityChecker(info.videoPath)) {
                availableFiles++
            }
        }

        val totalFiles = history.size
        val missingFiles = (totalFiles - availableFiles).coerceAtLeast(0)
        return DownloadStatisticsSummary(
            totalFiles = totalFiles,
            availableFiles = availableFiles,
            missingFiles = missingFiles,
            totalSizeBytes = totalSizeBytes,
            countByKind = countByKind,
            bytesByKind = bytesByKind,
        )
    }
}
