package app.wavepulse.wifi.ui.components

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.http.SslError
import android.view.ViewGroup
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.wavepulse.wifi.domain.NetworkFormatters
import app.wavepulse.wifi.ui.haptics.LocalWaveHaptics
import app.wavepulse.wifi.ui.theme.LocalWaveColors

/**
 * Hardened in-app Router Admin Portal locked exclusively to the connected private LAN gateway host.
 * Never loads external/public websites, disables file/content/geo access, and never silently
 * bypasses TLS certificate errors.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun RouterWebPortalDialog(
    initialUrl: String,
    routerBrand: String,
    suggestedUsername: String,
    onDismiss: () -> Unit,
    onCopied: (String) -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalWaveHaptics.current
    val waveColors = LocalWaveColors.current

    val allowedHost = remember(initialUrl) {
        runCatching { Uri.parse(initialUrl).host?.lowercase() }.getOrNull().orEmpty()
    }
    val safeStartUrl = remember(initialUrl, allowedHost) {
        if (NetworkFormatters.isSafeHttpUrl(initialUrl) && NetworkFormatters.isPrivateLanHost(initialUrl)) {
            initialUrl
        } else ""
    }

    var progress by remember { mutableIntStateOf(0) }
    var currentUrl by remember { mutableStateOf(safeStartUrl) }
    var blockedNotice by remember { mutableStateOf<String?>(null) }
    var sslWarning by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Compact Top Header
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 2.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalIconButton(onClick = { haptics.tap(); onDismiss() }) {
                            Icon(Icons.Rounded.Close, "Close portal")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = routerBrand,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Lock, null, tint = waveColors.good, modifier = Modifier.size(12.dp))
                                Text(
                                    text = currentUrl.ifBlank { "Local router only" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        FilledTonalIconButton(onClick = { haptics.tap(); webViewRef?.goBack() }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                        }
                        FilledTonalIconButton(onClick = { haptics.tap(); blockedNotice = null; sslWarning = false; webViewRef?.reload() }) {
                            Icon(Icons.Rounded.Refresh, "Reload")
                        }
                    }

                    // 1-Tap Login Helper Chips (Copy URL / User ID / External Browser)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistChip(
                            onClick = {
                                haptics.tap()
                                copyText(context, "Router URL", safeStartUrl)
                                onCopied("Copied $safeStartUrl")
                            },
                            label = { Text("Copy URL") },
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(15.dp)) },
                            shape = CircleShape
                        )
                        val cleanUser = suggestedUsername.substringBefore(" ").trim()
                        if (cleanUser.isNotBlank() && !cleanUser.startsWith("(")) {
                            AssistChip(
                                onClick = {
                                    haptics.tap()
                                    copyText(context, "Router User ID", cleanUser)
                                    onCopied("Copied username: $cleanUser")
                                },
                                label = { Text("Copy User: $cleanUser") },
                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(15.dp)) },
                                shape = CircleShape
                            )
                        }
                        AssistChip(
                            onClick = {
                                haptics.tap()
                                if (safeStartUrl.isNotBlank()) {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeStartUrl))) }
                                }
                            },
                            label = { Text("Open in Browser") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(15.dp)) },
                            shape = CircleShape
                        )
                    }

                    if (progress in 1..99) {
                        LinearProgressIndicator(
                            progress = { progress / 100f },
                            modifier = Modifier.fillMaxWidth().height(3.dp)
                        )
                    }
                }
            }

            blockedNotice?.let { notice ->
                Surface(
                    color = waveColors.warnContainer,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Warning, null, tint = waveColors.warn, modifier = Modifier.size(18.dp))
                        Text(notice, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            if (sslWarning) {
                Surface(
                    color = waveColors.badContainer,
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "This router uses a self-signed local HTTPS certificate.",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "For security, WavePulse blocks untrusted HTTPS certificates inside the app. Try http://$allowedHost or open the page in your browser.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    sslWarning = false
                                    val httpUrl = "http://$allowedHost"
                                    currentUrl = httpUrl
                                    webViewRef?.loadUrl(httpUrl)
                                },
                                shape = CircleShape
                            ) { Text("Try HTTP") }
                            OutlinedButton(
                                onClick = {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeStartUrl))) }
                                },
                                shape = CircleShape
                            ) { Text("Open Browser") }
                        }
                    }
                }
            }

            if (safeStartUrl.isBlank()) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("No Local Router Address Found", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Connect to a private Wi-Fi network (such as 192.168.x.x or 10.x.x.x) to open its admin login page.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(onClick = onDismiss, shape = CircleShape) { Text("Close") }
                    }
                }
            } else {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                allowFileAccess = false
                                allowContentAccess = false
                                setGeolocationEnabled(false)
                                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                cacheMode = WebSettings.LOAD_NO_CACHE
                                builtInZoomControls = true
                                displayZoomControls = false
                                useWideViewPort = true
                                loadWithOverviewMode = true
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val target = request?.url ?: return true
                                    val scheme = target.scheme?.lowercase()
                                    val host = target.host?.lowercase()
                                    val isAllowed = (scheme == "http" || scheme == "https") &&
                                        host == allowedHost &&
                                        NetworkFormatters.isPrivateLanHost(target.toString())
                                    if (!isAllowed) {
                                        blockedNotice = "Blocked external link ($host) — portal stays on $allowedHost."
                                        return true
                                    }
                                    currentUrl = target.toString()
                                    blockedNotice = null
                                    return false
                                }

                                override fun onReceivedSslError(
                                    view: WebView?,
                                    handler: SslErrorHandler?,
                                    error: SslError?
                                ) {
                                    handler?.cancel()
                                    sslWarning = true
                                }
                            }
                            webViewRef = this
                            loadUrl(safeStartUrl)
                        }
                    }
                )
            }
        }
    }
}

private fun copyText(context: Context, label: String, value: String) {
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cb.setPrimaryClip(ClipData.newPlainText(label, value))
}
