package com.junkfood.seal.util

import java.net.URI
import java.util.Locale

data class NetscapeCookie(
    val domain: String,
    val includeSubdomains: Boolean,
    val path: String,
    val secure: Boolean,
    val expiryEpochSec: Long,
    val name: String,
    val value: String,
    val httpOnly: Boolean = false,
) {
    fun isExpired(nowEpochSec: Long): Boolean = expiryEpochSec in 1L until nowEpochSec

    fun toNetscapeLine(): String {
        val domainField =
            if (httpOnly && !domain.startsWith("#HttpOnly_", ignoreCase = true)) {
                "#HttpOnly_$domain"
            } else {
                domain
            }
        val subFlag = if (includeSubdomains) "TRUE" else "FALSE"
        val secFlag = if (secure) "TRUE" else "FALSE"
        val safePath = path.ifBlank { "/" }
        return "$domainField\t$subFlag\t$safePath\t$secFlag\t$expiryEpochSec\t$name\t$value"
    }
}

sealed interface CookieParseResult {
    data class Valid(
        val cookies: List<NetscapeCookie>,
        val normalizedContent: String,
        val domains: List<String>,
        val timedCount: Int,
        val expiredCount: Int,
        val allExpired: Boolean,
        val earliestFutureExpiryEpochSec: Long?,
    ) : CookieParseResult

    data class Invalid(val reason: String) : CookieParseResult
}

object NetscapeCookieParser {
    const val MAX_COOKIE_FILE_BYTES = 2 * 1024 * 1024 // 2 MiB
    private const val NETSCAPE_HEADER = "# Netscape HTTP Cookie File\n"

    private val DOMAIN_LABEL_REGEX = Regex("""^[a-z0-9._-]+$""")

    private val COMPANION_DOMAIN_GROUPS: List<Set<String>> =
        listOf(
            setOf("youtube.com", "youtu.be", "youtube-nocookie.com", "google.com"),
            setOf("x.com", "twitter.com"),
            setOf("tiktok.com", "tiktokv.com"),
            setOf("bilibili.com", "b23.tv"),
            setOf("facebook.com", "fb.com", "fb.watch"),
            setOf("instagram.com", "cdninstagram.com"),
        )

    fun normalizeHost(urlOrHost: String): String? {
        val trimmed = urlOrHost.trim().removePrefix("#HttpOnly_").removePrefix("#httponly_")
        if (trimmed.isBlank()) return null
        val hostCandidate =
            if (trimmed.contains("://")) {
                runCatching { URI(trimmed).host }.getOrNull().orEmpty()
            } else {
                trimmed
                    .substringBefore('/')
                    .substringBefore('?')
                    .substringBefore('#')
                    .substringBefore(':')
            }
        val cleaned = hostCandidate.trim().trimStart('.').lowercase(Locale.ROOT)
        if (cleaned.isBlank() || cleaned.any { it.isWhitespace() } || !DOMAIN_LABEL_REGEX.matches(cleaned)) {
            return null
        }
        return if (cleaned == "localhost" || cleaned.contains('.')) cleaned else null
    }

    fun isSameOrSubdomain(host: String, baseDomain: String): Boolean {
        val h = host.lowercase(Locale.ROOT).trimStart('.')
        val b = baseDomain.lowercase(Locale.ROOT).trimStart('.')
        if (h.isEmpty() || b.isEmpty()) return false
        return h == b || h.endsWith(".$b")
    }

    fun doesCookieDomainMatchHost(
        cookieDomain: String,
        includeSubdomains: Boolean,
        targetHost: String,
    ): Boolean {
        val host = normalizeHost(targetHost) ?: return false
        val stripped =
            cookieDomain
                .trim()
                .removePrefix("#HttpOnly_")
                .removePrefix("#httponly_")
                .lowercase(Locale.ROOT)
        val bare = stripped.trimStart('.')
        if (bare.isEmpty() || !DOMAIN_LABEL_REGEX.matches(bare)) return false
        return if (stripped.startsWith(".") || includeSubdomains) {
            host == bare || host.endsWith(".$bare")
        } else {
            host == bare
        }
    }

    fun allowedDomainsForTargetUrl(targetUrl: String): Set<String> {
        val host = normalizeHost(targetUrl) ?: return emptySet()
        val allowed = linkedSetOf(host)
        COMPANION_DOMAIN_GROUPS.forEach { group ->
            if (group.any { member -> isSameOrSubdomain(host, member) }) {
                allowed.addAll(group)
            }
        }
        return allowed
    }

    fun doesCookieMatchTargetUrl(cookie: NetscapeCookie, targetUrl: String): Boolean {
        val targetHost = normalizeHost(targetUrl) ?: return false
        if (doesCookieDomainMatchHost(cookie.domain, cookie.includeSubdomains, targetHost)) {
            return true
        }
        val cookieBareDomain = normalizeHost(cookie.domain) ?: return false
        val targetGroups =
            COMPANION_DOMAIN_GROUPS.filter { group ->
                group.any { member -> isSameOrSubdomain(targetHost, member) }
            }
        return targetGroups.any { group ->
            group.any { companion ->
                isSameOrSubdomain(cookieBareDomain, companion) ||
                    isSameOrSubdomain(companion, cookieBareDomain)
            }
        }
    }

    fun filterCookiesForUrl(
        cookies: List<NetscapeCookie>,
        targetUrl: String,
        excludeExpired: Boolean = false,
        nowEpochSec: Long = System.currentTimeMillis() / 1000L,
    ): List<NetscapeCookie> {
        return cookies.filter { cookie ->
            doesCookieMatchTargetUrl(cookie, targetUrl) &&
                (!excludeExpired || !cookie.isExpired(nowEpochSec))
        }
    }

    fun formatAsNetscapeFile(cookies: List<NetscapeCookie>): String {
        val sb = StringBuilder(NETSCAPE_HEADER)
        cookies.forEach { cookie -> sb.append(cookie.toNetscapeLine()).append('\n') }
        return sb.toString()
    }

    fun parseNetscapeCookies(
        raw: String,
        nowEpochSec: Long = System.currentTimeMillis() / 1000L,
    ): CookieParseResult {
        if (raw.isBlank()) {
            return CookieParseResult.Invalid("Cookie file is empty.")
        }
        if (raw.length > MAX_COOKIE_FILE_BYTES) {
            return CookieParseResult.Invalid("Cookie file exceeds maximum allowed size (2 MB).")
        }
        if (raw.indexOf('\u0000') >= 0) {
            return CookieParseResult.Invalid("File contains binary data instead of Netscape cookies.")
        }

        val trimmedStart = raw.trimStart()
        val lowerStart = trimmedStart.take(64).lowercase(Locale.ROOT)
        if (
            lowerStart.startsWith("<!doctype") ||
                lowerStart.startsWith("<html") ||
                lowerStart.startsWith("{") ||
                lowerStart.startsWith("[")
        ) {
            return CookieParseResult.Invalid(
                "Unsupported file format. Export cookies in Netscape cookies.txt format."
            )
        }

        val parsed = mutableListOf<NetscapeCookie>()
        var malformedDataLines = 0

        raw.lineSequence().forEach { rawLine ->
            val line = rawLine.trimEnd('\r')
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach

            val isHttpOnlyLine = trimmed.startsWith("#HttpOnly_", ignoreCase = true)
            if (trimmed.startsWith("#") && !isHttpOnlyLine) {
                return@forEach
            }

            val parts = line.split('\t')
            if (parts.size != 7) {
                malformedDataLines++
                return@forEach
            }

            val rawDomainField = parts[0].trim()
            val domainWithoutHttpOnly =
                if (isHttpOnlyLine) {
                    rawDomainField.substring("#HttpOnly_".length).trim()
                } else {
                    rawDomainField
                }
            val normalizedDomain = normalizeHost(domainWithoutHttpOnly)
            val subStr = parts[1].trim().uppercase(Locale.ROOT)
            val path = parts[2].trim()
            val secStr = parts[3].trim().uppercase(Locale.ROOT)
            val expiry = parts[4].trim().toLongOrNull()
            val name = parts[5].trim()
            val value = parts[6]

            val validBooleans =
                (subStr == "TRUE" || subStr == "FALSE") && (secStr == "TRUE" || secStr == "FALSE")
            val validName =
                name.isNotEmpty() && name.none { it.isWhitespace() || it.code < 0x20 || it.code == 0x7F }
            val validValue = value.none { it == '\n' || it == '\r' || it.code == 0 }
            val validPath = path.startsWith("/")

            if (
                normalizedDomain == null ||
                    !validBooleans ||
                    !validPath ||
                    expiry == null ||
                    expiry < 0L ||
                    !validName ||
                    !validValue
            ) {
                malformedDataLines++
                return@forEach
            }

            val finalDomain =
                if (domainWithoutHttpOnly.startsWith(".")) ".$normalizedDomain" else normalizedDomain
            parsed.add(
                NetscapeCookie(
                    domain = finalDomain,
                    includeSubdomains = subStr == "TRUE",
                    path = path,
                    secure = secStr == "TRUE",
                    expiryEpochSec = expiry,
                    name = name,
                    value = value,
                    httpOnly = isHttpOnlyLine,
                )
            )
        }

        if (parsed.isEmpty()) {
            return CookieParseResult.Invalid("No valid Netscape cookie entries found.")
        }
        if (malformedDataLines > parsed.size) {
            return CookieParseResult.Invalid(
                "Too many malformed rows ($malformedDataLines); expected 7-column Netscape cookies.txt."
            )
        }

        val domains =
            parsed
                .mapNotNull { normalizeHost(it.domain) }
                .groupingBy { it }
                .eachCount()
                .entries
                .sortedByDescending { it.value }
                .map { it.key }

        val timed = parsed.filter { it.expiryEpochSec > 0L }
        val expiredCount = timed.count { it.isExpired(nowEpochSec) }
        val allExpired = timed.isNotEmpty() && expiredCount == parsed.size
        val earliestFuture =
            timed
                .map { it.expiryEpochSec }
                .filter { it >= nowEpochSec }
                .minOrNull()

        return CookieParseResult.Valid(
            cookies = parsed,
            normalizedContent = formatAsNetscapeFile(parsed),
            domains = domains,
            timedCount = timed.size,
            expiredCount = expiredCount,
            allExpired = allExpired,
            earliestFutureExpiryEpochSec = earliestFuture,
        )
    }

    fun buildFromWebViewHeaders(
        originUrl: String,
        urlCookieHeaders: Map<String, String>,
        nowEpochSec: Long = System.currentTimeMillis() / 1000L,
    ): CookieParseResult {
        val dedup = linkedMapOf<Triple<String, String, String>, NetscapeCookie>()

        val orderedEntries =
            urlCookieHeaders.entries.sortedBy { (url, _) ->
                if (normalizeHost(url) == normalizeHost(originUrl)) 1 else 0
            }

        for ((url, headerValue) in orderedEntries) {
            val host = normalizeHost(url) ?: normalizeHost(originUrl) ?: continue
            val cookieDomain =
                if (host.count { it == '.' } >= 2 && host.startsWith("www.")) {
                    ".${host.removePrefix("www.")}"
                } else {
                    ".$host"
                }
            val isSecure = url.trim().lowercase(Locale.ROOT).startsWith("https://")
            headerValue.split(';').forEach { pair ->
                val eqIndex = pair.indexOf('=')
                if (eqIndex <= 0) return@forEach
                val name = pair.substring(0, eqIndex).trim()
                val value = pair.substring(eqIndex + 1).trim()
                if (name.isEmpty() || name.any { it.isWhitespace() }) return@forEach
                val key = Triple(cookieDomain, "/", name)
                dedup[key] =
                    NetscapeCookie(
                        domain = cookieDomain,
                        includeSubdomains = true,
                        path = "/",
                        secure = isSecure,
                        expiryEpochSec = 0L,
                        name = name,
                        value = value,
                        httpOnly = false,
                    )
            }
        }

        if (dedup.isEmpty()) {
            return CookieParseResult.Invalid("No cookies found in browser session.")
        }

        return parseNetscapeCookies(formatAsNetscapeFile(dedup.values.toList()), nowEpochSec)
    }
}
