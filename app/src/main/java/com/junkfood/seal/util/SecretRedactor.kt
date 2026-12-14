package com.junkfood.seal.util

object SecretRedactor {
    private const val REDACTED = "[REDACTED]"

    private val HEADER_QUOTED_DOUBLE_REGEX =
        Regex(
            """(--add-header(?:\s+|=)")((?:Cookie|Set-Cookie|Authorization|Proxy-Authorization|X-Auth-Token|X-Cookie|X-Session-Token|X-Api-Key)\s*:\s*)([^"]*)(")""",
            RegexOption.IGNORE_CASE,
        )

    private val HEADER_QUOTED_SINGLE_REGEX =
        Regex(
            """(--add-header(?:\s+|=)')((?:Cookie|Set-Cookie|Authorization|Proxy-Authorization|X-Auth-Token|X-Cookie|X-Session-Token|X-Api-Key)\s*:\s*)([^']*)(')""",
            RegexOption.IGNORE_CASE,
        )

    private val HEADER_LINE_REGEX =
        Regex(
            """\b(Cookie|Set-Cookie|Authorization|Proxy-Authorization|X-Auth-Token|X-Cookie|X-Session-Token|X-Api-Key)(\s*:\s*)([^\r\n]+)""",
            RegexOption.IGNORE_CASE,
        )

    private val COOKIE_FLAG_REGEX =
        Regex(
            """(--cookies(?:\s+|=))(?:"[^"]*"|'[^']*'|\S+)""",
            RegexOption.IGNORE_CASE,
        )

    private val URL_CREDENTIALS_REGEX =
        Regex(
            """((?:https?|socks[45]?)://)([^\s/@:]+:[^\s/@]+)(@)""",
            RegexOption.IGNORE_CASE,
        )

    private val SENSITIVE_QUERY_PARAM_REGEX =
        Regex(
            """([?&](?:token|access_token|refresh_token|id_token|auth|auth_token|oauth_token|key|api_key|apikey|sig|signature|password|passwd|pwd|secret|client_secret|session|sessionid|sid|cookie|cookies|sapisid|hsid|ssid|lsid|phpsessid|x-goog-credential|x-goog-signature|x-amz-credential|x-amz-signature|x-amz-security-token|credential|credentials|bearer)=)([^&#\s"']+)""",
            RegexOption.IGNORE_CASE,
        )

    private val NETSCAPE_COOKIE_LINE_REGEX =
        Regex(
            """^((?:#HttpOnly_)?[^\t\r\n]+\t(?:TRUE|FALSE)\t[^\t\r\n]+\t(?:TRUE|FALSE)\t\d+\t[^\t\r\n]+\t)([^\r\n]+)$""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE),
        )

    fun redact(input: String): String {
        if (input.isEmpty()) return input
        var out = input
        out = COOKIE_FLAG_REGEX.replace(out) { mr -> "${mr.groupValues[1]}[COOKIE_FILE]" }
        out =
            HEADER_QUOTED_DOUBLE_REGEX.replace(out) { mr ->
                "${mr.groupValues[1]}${mr.groupValues[2]}$REDACTED${mr.groupValues[4]}"
            }
        out =
            HEADER_QUOTED_SINGLE_REGEX.replace(out) { mr ->
                "${mr.groupValues[1]}${mr.groupValues[2]}$REDACTED${mr.groupValues[4]}"
            }
        out =
            HEADER_LINE_REGEX.replace(out) { mr ->
                val value = mr.groupValues[3]
                if (value.startsWith(REDACTED)) mr.value
                else "${mr.groupValues[1]}${mr.groupValues[2]}$REDACTED"
            }
        out =
            URL_CREDENTIALS_REGEX.replace(out) { mr ->
                "${mr.groupValues[1]}$REDACTED${mr.groupValues[3]}"
            }
        out =
            SENSITIVE_QUERY_PARAM_REGEX.replace(out) { mr ->
                "${mr.groupValues[1]}$REDACTED"
            }
        out =
            NETSCAPE_COOKIE_LINE_REGEX.replace(out) { mr ->
                "${mr.groupValues[1]}$REDACTED"
            }
        return out
    }

    fun redactLine(line: String): String = redact(line)
}
