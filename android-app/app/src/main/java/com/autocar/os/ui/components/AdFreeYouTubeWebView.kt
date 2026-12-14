package com.autocar.os.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.autocar.os.domain.model.YouTubeAdBlockRules
import java.io.ByteArrayInputStream

/**
 * 3-Layer Ad-Free YouTube WebView optimized for landscape car head units:
 * 1. Network interception in shouldInterceptRequest (blocks ad domains)
 * 2. JS injection detecting `.ad-showing` -> mute, 16x playbackRate, jump to end, auto-click skip
 * 3. Dynamic rules loaded from remote `youtube_adblock_rules.json` with offline defaults
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AdFreeYouTubeWebView(
    rules: YouTubeAdBlockRules,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val adBlockJs = remember(rules) {
        val adSelectorsJs = rules.adSelectors.joinToString(",") { "'$it'" }
        val skipSelectorsJs = rules.skipButtonSelectors.joinToString(",") { "'$it'" }
        """
        (function() {
            if (window.__autoCarAdBlockInstalled) return;
            window.__autoCarAdBlockInstalled = true;
            const adSelectors = [$adSelectorsJs];
            const skipSelectors = [$skipSelectorsJs];

            function cleanAds() {
                const player = document.querySelector('#movie_player, .html5-video-player');
                const video = document.querySelector('video');
                const isAdPlaying = player && (
                    player.classList.contains('ad-showing') ||
                    player.classList.contains('ad-interrupting')
                );
                if (isAdPlaying && video) {
                    video.muted = true;
                    try { video.playbackRate = 16.0; } catch(e) {}
                    if (isFinite(video.duration) && video.duration > 0.5) {
                        video.currentTime = Math.max(0, video.duration - 0.1);
                    }
                } else if (video && video.playbackRate > 4.0) {
                    video.playbackRate = 1.0;
                    video.muted = false;
                }
                for (const sel of skipSelectors) {
                    const btn = document.querySelector(sel);
                    if (btn) btn.click();
                }
                for (const sel of adSelectors) {
                    if (sel === '.ad-showing' || sel === '.ad-interrupting') continue;
                    document.querySelectorAll(sel).forEach(el => { el.style.display = 'none'; });
                }
            }

            setInterval(cleanAds, 350);
        })();
        """.trimIndent()
    }

    val webView = remember {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                userAgentString =
                    "Mozilla/5.0 (Linux; Android 14; AutoCarOS) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            }
            val wv = this
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(wv, true)
            }
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val url = request?.url?.toString() ?: return null
                    if (isAdUrl(url, rules.blockedUrlPatterns)) {
                        return WebResourceResponse(
                            "text/plain",
                            "utf-8",
                            ByteArrayInputStream(ByteArray(0))
                        )
                    }
                    return super.shouldInterceptRequest(view, request)
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    view?.evaluateJavascript(adBlockJs, null)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    view?.evaluateJavascript(adBlockJs, null)
                }
            }
            loadUrl("https://m.youtube.com")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            // Keep WebView alive for background audio if needed, or pause only on full exit
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { webView },
            modifier = Modifier.fillMaxSize()
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xB80A0D12))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Tải lại",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { webView.reload() }
            )
            Text(
                text = "Đăng nhập",
                color = Color(0xFF00E5FF),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable {
                    webView.loadUrl("https://accounts.google.com/ServiceLogin?service=youtube&continue=https://m.youtube.com")
                }
            )
            Text(
                text = "App ngoài",
                color = Color(0xFFFF9500),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable {
                    openExternalYouTubeApp(context)
                }
            )
        }
    }
}

private fun openExternalYouTubeApp(context: android.content.Context) {
    val candidates = listOf(
        "com.liskovsoft.smarttubetv.beta",
        "com.liskovsoft.smarttubetv",
        "app.revanced.android.youtube",
        "com.vanced.android.youtube",
        "com.google.android.youtube"
    )
    for (pkg in candidates) {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            return
        }
    }
    Toast.makeText(context, "Chưa cài app YouTube / SmartTube trên đầu xe", Toast.LENGTH_SHORT).show()
}

private fun isAdUrl(url: String, patterns: List<String>): Boolean {
    val lower = url.lowercase()
    val host = Uri.parse(lower).host ?: ""
    return patterns.any { pattern ->
        val p = pattern.lowercase()
        lower.contains(p) || host.contains(p)
    }
}
