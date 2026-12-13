package com.junkfood.seal.ui.page.downloadv2.configure

import com.junkfood.seal.util.Format
import com.junkfood.seal.util.VideoInfo
import java.util.Locale
import kotlin.math.roundToInt

enum class MediaSelectionType {
    VIDEO,
    AUDIO,
}

data class VideoQualityOption(
    val id: String,
    val height: Int,
    val label: String,
    val fpsLabel: String?,
    val containerLabel: String,
    val codecLabel: String,
    val bitrateKbps: Int?,
    val estimatedSizeBytes: Double?,
    val videoFormat: Format,
    val pairedAudioFormat: Format?,
    val isBest: Boolean,
) {
    val formatList: List<Format> = listOfNotNull(videoFormat, pairedAudioFormat)

    val formatIdString: String =
        formatList.mapNotNull { it.formatId?.takeIf(String::isNotBlank) }.joinToString("+")

    val hasAudioStream: Boolean =
        pairedAudioFormat != null ||
            (videoFormat.acodec != null && videoFormat.acodec != "none") ||
            (videoFormat.audioExt != null && videoFormat.audioExt != "none")
}

data class AudioQualityOption(
    val id: String,
    val formatLabel: String,
    val codecLabel: String,
    val bitrateKbps: Int?,
    val bitrateLabel: String,
    val estimatedSizeBytes: Double?,
    val format: Format,
    val isBest: Boolean,
    val isFromMuxedFallback: Boolean = false,
) {
    val formatList: List<Format> = listOf(format)

    val formatIdString: String = format.formatId.orEmpty()
}

data class ExtractedFormatCatalog(
    val videoOptions: List<VideoQualityOption>,
    val audioOptions: List<AudioQualityOption>,
    val defaultMediaType: MediaSelectionType,
    val defaultVideoOptionId: String?,
    val defaultAudioOptionId: String?,
)

object FormatSelectionCatalog {
    private val RESOLUTION_REGEX = Regex("""(\d{2,4})\s*[xX×]\s*(\d{2,4})""")
    private val P_HEIGHT_REGEX = Regex("""(\d{3,4})p""", RegexOption.IGNORE_CASE)

    fun build(
        videoInfo: VideoInfo,
        preferAv1Hardware: Boolean = false,
        preferAudioDefault: Boolean = false,
    ): ExtractedFormatCatalog {
        val rawFormats = resolveSourceFormats(videoInfo)
        val duration = videoInfo.duration

        val audioOnlyFormats =
            rawFormats
                .filter { isAudioOnlyFormat(it) && !it.formatId.isNullOrBlank() }
                .distinctBy { it.formatId }
                .sortedWith(
                    compareByDescending<Format> { if (it.formatId.orEmpty().endsWith("-drc")) 0 else 1 }
                        .thenByDescending { it.abr ?: it.tbr ?: 0.0 }
                        .thenByDescending { audioCodecScore(it) }
                        .thenByDescending { it.fileSize ?: it.fileSizeApprox ?: 0.0 }
                )

        val videoCandidateFormats =
            rawFormats
                .filter { hasVideoStream(it) && !it.formatId.isNullOrBlank() }
                .distinctBy { it.formatId }

        val groupedByBucket =
            videoCandidateFormats.groupBy { format ->
                val height = extractResolutionHeight(format)
                if (height > 0) "h_$height" else "id_${format.formatId}"
            }

        val provisionalVideoOptions =
            groupedByBucket.values
                .mapNotNull { candidates ->
                    val chosen =
                        candidates.maxWithOrNull(
                            compareBy<Format> {
                                videoCompatibilityScore(
                                    format = it,
                                    hasAudioPool = audioOnlyFormats.isNotEmpty(),
                                    preferAv1Hardware = preferAv1Hardware,
                                )
                            }
                                .thenBy { it.fps ?: 0.0 }
                                .thenBy { it.tbr ?: it.vbr ?: 0.0 }
                                .thenBy { it.fileSize ?: it.fileSizeApprox ?: 0.0 }
                        ) ?: return@mapNotNull null

                    val height = extractResolutionHeight(chosen)
                    val pairedAudio =
                        if (hasAudioStream(chosen)) null
                        else pickCompatibleAudio(chosen, audioOnlyFormats)

                    val label =
                        when {
                            height > 0 -> "${height}p"
                            !chosen.formatNote.isNullOrBlank() -> chosen.formatNote.trim()
                            !chosen.resolution.isNullOrBlank() -> chosen.resolution.trim()
                            else -> chosen.format?.trim().orEmpty().ifBlank { chosen.formatId.orEmpty() }
                        }

                    val fpsVal = chosen.fps?.roundToInt() ?: 0
                    val fpsLabel = if (fpsVal >= 48) "${fpsVal}fps" else null
                    val container =
                        (chosen.videoExt?.takeIf { it != "none" } ?: chosen.ext)
                            ?.uppercase(Locale.US)
                            .orEmpty()
                            .ifBlank { "MP4" }
                    val codec = cleanCodecName(chosen.vcodec)
                    val totalTbr = ((chosen.tbr ?: chosen.vbr ?: 0.0) + (pairedAudio?.abr ?: pairedAudio?.tbr ?: 0.0))
                    val bitrateKbps = totalTbr.roundToInt().takeIf { it > 0 }

                    val sizeBytes =
                        estimateCombinedSizeBytes(
                            formats = listOfNotNull(chosen, pairedAudio),
                            durationSec = duration,
                        )

                    VideoQualityOption(
                        id = if (height > 0) "res_$height" else "fmt_${chosen.formatId}",
                        height = height,
                        label = label,
                        fpsLabel = fpsLabel,
                        containerLabel = container,
                        codecLabel = codec,
                        bitrateKbps = bitrateKbps,
                        estimatedSizeBytes = sizeBytes,
                        videoFormat = chosen,
                        pairedAudioFormat = pairedAudio,
                        isBest = false,
                    )
                }
                .sortedWith(
                    compareByDescending<VideoQualityOption> { it.height }
                        .thenByDescending { it.bitrateKbps ?: 0 }
                )

        val bestVideoId =
            (provisionalVideoOptions.firstOrNull { it.hasAudioStream }
                    ?: provisionalVideoOptions.firstOrNull())
                ?.id

        val videoOptions =
            provisionalVideoOptions.map { option ->
                option.copy(isBest = option.id == bestVideoId)
            }

        val audioSourceFormats =
            if (audioOnlyFormats.isNotEmpty()) {
                audioOnlyFormats.map { it to false }
            } else {
                val explicitMuxedAudio = videoCandidateFormats.filter { hasAudioStream(it) }
                val fallbackCandidates =
                    explicitMuxedAudio.ifEmpty {
                        videoCandidateFormats.filter { it.acodec != "none" }
                    }
                fallbackCandidates
                    .sortedByDescending { it.abr ?: it.tbr ?: 0.0 }
                    .take(3)
                    .map { it to true }
            }

        val audioOptions =
            audioSourceFormats.mapIndexed { index, (format, isMuxedFallback) ->
                val formatId = format.formatId.orEmpty()
                val rawExt =
                    (format.audioExt?.takeIf { it != "none" } ?: format.ext)
                        ?.uppercase(Locale.US)
                        .orEmpty()
                val codec = cleanCodecName(format.acodec)
                val formatLabel =
                    when {
                        rawExt.isNotBlank() && rawExt != "NONE" -> rawExt
                        codec.isNotBlank() -> codec
                        else -> "AUDIO"
                    }
                val kbps = (format.abr ?: format.tbr)?.roundToInt()?.takeIf { it > 0 }
                val bitrateLabel =
                    when {
                        kbps != null -> "$kbps kbps"
                        !format.formatNote.isNullOrBlank() -> format.formatNote.trim()
                        codec.isNotBlank() -> codec
                        else -> formatLabel
                    }
                val sizeBytes =
                    estimateCombinedSizeBytes(
                        formats = listOf(format),
                        durationSec = duration,
                    )
                AudioQualityOption(
                    id = formatId,
                    formatLabel = formatLabel,
                    codecLabel = codec,
                    bitrateKbps = kbps,
                    bitrateLabel = bitrateLabel,
                    estimatedSizeBytes = sizeBytes,
                    format = format,
                    isBest = index == 0,
                    isFromMuxedFallback = isMuxedFallback,
                )
            }

        val defaultMediaType =
            when {
                preferAudioDefault && audioOptions.isNotEmpty() -> MediaSelectionType.AUDIO
                videoOptions.isNotEmpty() -> MediaSelectionType.VIDEO
                else -> MediaSelectionType.AUDIO
            }

        return ExtractedFormatCatalog(
            videoOptions = videoOptions,
            audioOptions = audioOptions,
            defaultMediaType = defaultMediaType,
            defaultVideoOptionId = videoOptions.firstOrNull { it.isBest }?.id,
            defaultAudioOptionId = audioOptions.firstOrNull { it.isBest }?.id,
        )
    }

    private fun resolveSourceFormats(videoInfo: VideoInfo): List<Format> {
        val explicit = videoInfo.formats.orEmpty().filter { !it.formatId.isNullOrBlank() }
        if (explicit.isNotEmpty()) return explicit

        val requested =
            (videoInfo.requestedFormats
                    ?: videoInfo.requestedDownloads?.map { it.toFormat() }
                    ?: emptyList())
                .filter { !it.formatId.isNullOrBlank() }
        if (requested.isNotEmpty()) return requested

        val fallbackId = videoInfo.formatId?.takeIf { it.isNotBlank() } ?: return emptyList()
        return listOf(
            Format(
                formatId = fallbackId,
                formatNote = videoInfo.formatNote,
                ext = videoInfo.ext,
                acodec = videoInfo.acodec,
                vcodec = videoInfo.vcodec,
                width = videoInfo.width,
                height = videoInfo.height,
                fps = videoInfo.fps,
                format = videoInfo.format,
                resolution = videoInfo.resolution,
                vbr = videoInfo.vbr,
                abr = videoInfo.abr,
                tbr = videoInfo.tbr,
                fileSize = videoInfo.fileSize,
                fileSizeApprox = videoInfo.fileSizeApprox,
            )
        )
    }

    internal fun hasVideoStream(format: Format): Boolean = format.containsVideo()

    internal fun hasAudioStream(format: Format): Boolean = format.containsAudio()

    internal fun isAudioOnlyFormat(format: Format): Boolean = format.isAudioOnly()

    internal fun extractResolutionHeight(format: Format): Int {
        format.height?.roundToInt()?.takeIf { it > 0 }?.let { return it }
        format.resolution?.let { res ->
            RESOLUTION_REGEX.find(res)?.groupValues?.getOrNull(2)?.toIntOrNull()?.let {
                if (it > 0) return it
            }
        }
        val textCandidates = listOfNotNull(format.formatNote, format.format, format.resolution)
        for (text in textCandidates) {
            P_HEIGHT_REGEX.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let {
                if (it > 0) return it
            }
        }
        val lowerNote = textCandidates.joinToString(" ").lowercase(Locale.US)
        return when {
            "4k" in lowerNote -> 2160
            "2k" in lowerNote -> 1440
            else -> 0
        }
    }

    private fun pickCompatibleAudio(videoFormat: Format, audioFormats: List<Format>): Format? {
        if (audioFormats.isEmpty()) return null
        val videoExt = (videoFormat.videoExt ?: videoFormat.ext).orEmpty().lowercase(Locale.US)
        val compatibleMatches =
            when {
                videoExt == "mp4" || videoExt == "m4v" || videoExt == "mov" ->
                    audioFormats.filter {
                        val aExt = (it.audioExt ?: it.ext).orEmpty().lowercase(Locale.US)
                        val aCodec = it.acodec.orEmpty().lowercase(Locale.US)
                        aExt == "m4a" || aExt == "mp4" || aCodec.startsWith("mp4a") || aCodec == "aac"
                    }
                videoExt == "webm" ->
                    audioFormats.filter {
                        val aExt = (it.audioExt ?: it.ext).orEmpty().lowercase(Locale.US)
                        val aCodec = it.acodec.orEmpty().lowercase(Locale.US)
                        aExt == "webm" || aCodec.contains("opus") || aCodec.contains("vorbis")
                    }
                else -> emptyList()
            }
        return compatibleMatches.firstOrNull() ?: audioFormats.firstOrNull()
    }

    private fun videoCompatibilityScore(
        format: Format,
        hasAudioPool: Boolean,
        preferAv1Hardware: Boolean,
    ): Int {
        var score = 0
        val muxed = hasAudioStream(format)
        if (!hasAudioPool && muxed) {
            score += 1000
        }
        val vcodec = format.vcodec.orEmpty().lowercase(Locale.US)
        score +=
            when {
                vcodec.startsWith("avc") || vcodec.contains("h264") -> 40
                vcodec.startsWith("vp9") || vcodec.startsWith("vp09") -> 30
                vcodec.startsWith("av01") -> if (preferAv1Hardware) 35 else 20
                else -> 15
            }
        val ext = (format.videoExt ?: format.ext).orEmpty().lowercase(Locale.US)
        score +=
            when (ext) {
                "mp4" -> 15
                "webm" -> 10
                else -> 5
            }
        val proto = format.protocol.orEmpty().lowercase(Locale.US)
        if (proto.contains("m3u8")) {
            score -= 8
        } else if (proto == "https" || proto == "http_dash_segments") {
            score += 8
        }
        if (muxed && hasAudioPool) {
            // Slight tiebreaker for muxed at equal codec when no higher bitrate DASH exists
            score += 2
        }
        return score
    }

    private fun audioCodecScore(format: Format): Int {
        val acodec = format.acodec.orEmpty().lowercase(Locale.US)
        val ext = (format.audioExt ?: format.ext).orEmpty().lowercase(Locale.US)
        return when {
            acodec.contains("flac") || ext == "flac" -> 50
            acodec.contains("opus") -> 40
            acodec.startsWith("mp4a") || acodec.contains("aac") || ext == "m4a" -> 35
            ext == "mp3" || acodec.contains("mp3") -> 25
            else -> 10
        }
    }

    private fun cleanCodecName(raw: String?): String {
        val cleaned = raw?.takeIf { it.isNotBlank() && it != "none" } ?: return ""
        return cleaned.substringBefore('.').uppercase(Locale.US)
    }

    private fun estimateCombinedSizeBytes(formats: List<Format>, durationSec: Double?): Double? {
        var total = 0.0
        var hasAnySize = false
        for (f in formats) {
            val direct = f.fileSize ?: f.fileSizeApprox
            if (direct != null && direct > 0.0) {
                total += direct
                hasAnySize = true
            } else if (durationSec != null && durationSec > 0.0 && f.tbr != null && f.tbr > 0.0) {
                total += durationSec * f.tbr * 125.0
                hasAnySize = true
            }
        }
        return total.takeIf { hasAnySize && it > 0.0 }
    }
}
