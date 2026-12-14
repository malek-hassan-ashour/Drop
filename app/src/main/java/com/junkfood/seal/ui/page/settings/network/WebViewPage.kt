package com.junkfood.seal.ui.page.settings.network

import android.annotation.SuppressLint
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.accompanist.web.AccompanistWebChromeClient
import com.google.accompanist.web.AccompanistWebViewClient
import com.google.accompanist.web.WebView
import com.google.accompanist.web.rememberWebViewState
import com.junkfood.seal.R
import com.junkfood.seal.ui.theme.DropTheme
import com.junkfood.seal.util.NetscapeCookieParser
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.junkfood.seal.util.USER_AGENT_STRING
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "WebViewPage"

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebViewPage(cookiesViewModel: CookiesViewModel, onDismissRequest: () -> Unit) {
    val state by cookiesViewModel.stateFlow.collectAsStateWithLifecycle()
    val feedback by cookiesViewModel.feedbackFlow.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val colors = DropTheme.colors

    val profileUrl =
        CookiesViewModel.normalizeBrowserUrl(
            state.editingCookieProfile.url.ifBlank { "https://www.youtube.com" }
        )
    val cookieManager = remember { CookieManager.getInstance() }
    val webViewState = rememberWebViewState(profileUrl)
    val visitedUrls = remember(profileUrl) { mutableStateListOf(profileUrl) }
    var browserBlockedHint by remember(profileUrl) { mutableStateOf(false) }

    LaunchedEffect(profileUrl) {
        cookiesViewModel.clearFeedback()
        val host = NetscapeCookieParser.normalizeHost(profileUrl).orEmpty()
        Log.d(TAG, "Opening internal sign-in browser for host=$host")
    }

    val isSaving = feedback is CookieActionFeedback.Working

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text =
                                webViewState.pageTitle
                                    ?.takeIf { it.isNotBlank() }
                                    ?: NetscapeCookieParser.normalizeHost(profileUrl)
                                    ?: stringResource(R.string.drop_cookies_method_browser),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        NetscapeCookieParser.normalizeHost(
                                webViewState.lastLoadedUrl ?: profileUrl
                            )
                            ?.let { currentHost ->
                                Text(
                                    text = currentHost,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onDismissRequest,
                        modifier = Modifier.testTag("webview_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(id = R.string.close),
                        )
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 3.dp,
            ) {
                Column(
                    modifier =
                        Modifier.fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (feedback is CookieActionFeedback.Error) {
                        val err = feedback as CookieActionFeedback.Error
                        Text(
                            text =
                                if (err.isBrowserEmpty) {
                                    stringResource(R.string.drop_cookies_browser_empty)
                                } else {
                                    err.detail
                                },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                val currentUrl =
                                    webViewState.lastLoadedUrl?.takeIf { it.isNotBlank() }
                                        ?: profileUrl
                                val urlMap =
                                    withContext(Dispatchers.IO) {
                                        runCatching { cookieManager.flush() }
                                        val candidateUrls =
                                            (visitedUrls + listOf(profileUrl, currentUrl))
                                                .map { it.trim() }
                                                .filter {
                                                    it.startsWith("http://", ignoreCase = true) ||
                                                        it.startsWith("https://", ignoreCase = true)
                                                }
                                                .distinct()
                                        buildMap {
                                            for (u in candidateUrls) {
                                                val rawHeader =
                                                    runCatching { cookieManager.getCookie(u) }
                                                        .getOrNull()
                                                if (!rawHeader.isNullOrBlank()) {
                                                    put(u, rawHeader)
                                                }
                                            }
                                        }
                                    }
                                cookiesViewModel.saveBrowserSessionCookies(
                                    originUrl = profileUrl,
                                    urlCookieHeaders = urlMap,
                                ) { success ->
                                    if (success) {
                                        onDismissRequest()
                                    }
                                }
                            }
                        },
                        enabled = !isSaving,
                        modifier =
                            Modifier.fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("webview_save_cookies_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = colors.ctaContainer,
                                contentColor = colors.onCta,
                            ),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = colors.onCta,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.drop_cookies_saving),
                                fontWeight = FontWeight.SemiBold,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Cookie,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.drop_cookies_save_session),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        },
    ) { paddingValues ->
        Column(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
            Surface(
                color =
                    if (browserBlockedHint) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector =
                            if (browserBlockedHint) Icons.Outlined.WarningAmber else Icons.Outlined.Info,
                        contentDescription = null,
                        tint =
                            if (browserBlockedHint) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text =
                            stringResource(
                                if (browserBlockedHint) {
                                    R.string.drop_cookies_browser_blocked
                                } else {
                                    R.string.drop_cookies_browser_compat_note
                                }
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        color =
                            if (browserBlockedHint) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                }
            }

            val webViewClient = remember {
                object : AccompanistWebViewClient() {
                    override fun onPageFinished(view: WebView, url: String?) {
                        super.onPageFinished(view, url)
                        if (url.isNullOrBlank()) return
                        if (!visitedUrls.contains(url)) {
                            visitedUrls.add(url)
                        }
                        val lower = url.lowercase(Locale.ROOT)
                        if (
                            lower.contains("disallowed_useragent") ||
                                lower.contains("signin/rejected")
                        ) {
                            browserBlockedHint = true
                        }
                    }

                    override fun onReceivedHttpError(
                        view: WebView,
                        request: WebResourceRequest?,
                        errorResponse: WebResourceResponse?,
                    ) {
                        super.onReceivedHttpError(view, request, errorResponse)
                        if (request?.isForMainFrame == true && errorResponse?.statusCode == 403) {
                            browserBlockedHint = true
                        }
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?,
                    ): Boolean {
                        val scheme = request?.url?.scheme?.lowercase(Locale.ROOT).orEmpty()
                        return if (scheme == "http" || scheme == "https") {
                            super.shouldOverrideUrlLoading(view, request)
                        } else {
                            true
                        }
                    }
                }
            }
            val webViewChromeClient = remember { object : AccompanistWebChromeClient() {} }

            WebView(
                state = webViewState,
                client = webViewClient,
                chromeClient = webViewChromeClient,
                modifier = Modifier.fillMaxSize(),
                captureBackPresses = true,
                factory = { context ->
                    WebView(context).apply {
                        settings.run {
                            javaScriptCanOpenWindowsAutomatically = true
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            USER_AGENT_STRING.updateString(userAgentString)
                        }
                        cookieManager.setAcceptCookie(true)
                        cookieManager.setAcceptThirdPartyCookies(this, true)
                    }
                },
            )
        }
    }
}
