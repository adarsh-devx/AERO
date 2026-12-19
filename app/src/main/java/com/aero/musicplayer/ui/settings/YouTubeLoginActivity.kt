package com.aero.musicplayer.ui.settings

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.viewinterop.AndroidView
import com.aero.musicplayer.data.Pills
import com.aero.musicplayer.data.account.AccountStore
import com.aero.musicplayer.data.settings.AppSettings
import com.aero.musicplayer.ui.spotify.SignInPage
import com.aero.musicplayer.ui.spotify.YouTubeMusicRed
import com.aero.musicplayer.ui.spotify.addressLabel
import com.aero.musicplayer.ui.spotify.probePageColor
import com.aero.musicplayer.ui.theme.AeroTheme
import com.aero.musicplayer.ui.theme.AppIcons

/**
 * YouTube Music sign-in in its own screen (like Spotify's): the app's glass
 * effects redraw what's behind them through graphics layers, which can leave
 * an embedded WebView showing a stale frame after it navigates.
 *
 * Once Google redirects back to YouTube Music with a valid SAPISID session
 * cookie, the cookie is handed to [AccountStore.signIn] and the screen closes.
 */
class YouTubeLoginActivity : ComponentActivity() {
    private var frame: FrameLayout? = null
    private var web: WebView? = null
    private var popup: WebView? = null
    private var done = false
    private var loading by mutableStateOf(true)
    private var unavailable by mutableStateOf(false)
    private var pageAddress by mutableStateOf<String?>(null)
    private var pageColor by mutableStateOf<androidx.compose.ui.graphics.Color?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val page = runCatching { newWebView() }.getOrNull()
        if (page == null) {
            unavailable = true
        } else {
            web = page
            frame = FrameLayout(this).apply {
                addView(
                    page,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    ),
                )
            }
            val startUrl = if (AccountStore.signedIn.value) ADD_ACCOUNT_URL else LOGIN_URL
            page.post {
                if (savedInstanceState == null) page.loadUrl(startUrl) else page.restoreState(savedInstanceState)
            }
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val w = web
                when {
                    popup != null -> closePopup()
                    w != null && w.canGoBack() -> w.goBack()
                    else -> finish()
                }
            }
        })
        setContent {
            val theme by AppSettings.theme.collectAsState()
            AeroTheme(theme) {
                com.aero.musicplayer.ui.theme.SystemBars(androidx.compose.material3.MaterialTheme.colorScheme.background)
                SignInPage(
                    service = "YouTube Music",
                    brand = YouTubeMusicRed,
                    icon = ImageVector.vectorResource(AppIcons.GraphicEq),
                    gives = "Your playlists, liked songs, listening history and personalized recommendations.",
                    loading = loading,
                    onBack = { finish() },
                    unavailable = if (unavailable) {
                        "This phone's web view isn't working, so Google's sign-in page can't open. Update Android System WebView in the Play Store and try again."
                    } else null,
                    url = pageAddress,
                    pageColor = pageColor,
                ) { modifier ->
                    frame?.let { f -> AndroidView(factory = { f }, modifier = modifier) }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web?.saveState(outState)
    }

    override fun onDestroy() {
        popup?.destroy()
        web?.destroy()
        super.onDestroy()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun newWebView(): WebView = WebView(this).apply {
        visibility = View.INVISIBLE
        setBackgroundColor(Color.WHITE)
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.javaScriptCanOpenWindowsAutomatically = true
        settings.setSupportMultipleWindows(true)
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.userAgentString = settings.userAgentString
            .replace("; wv", "")
            .replace(Regex("""Version/\d+\.\d+ """), "")
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
        webViewClient = Client()
        webChromeClient = Chrome()
    }

    private inner class Client : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val scheme = request.url.scheme
            return scheme != "https" && scheme != "http"
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
            pageAddress = addressLabel(url)
            view.visibility = View.VISIBLE
        }

        override fun onPageFinished(view: WebView, url: String?) {
            loading = false
            view.visibility = View.VISIBLE
            pageAddress = addressLabel(url)
            view.probePageColor { pageColor = it }
            checkSignedIn(url)
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
            pageAddress = addressLabel(url)
            checkSignedIn(url)
        }
    }

    private fun checkSignedIn(url: String?) {
        if (done || url == null) return
        val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull() ?: return
        if (host != "music.youtube.com" && host != "m.music.youtube.com" && host != "www.youtube.com" && host != "youtube.com") return
        val cm = CookieManager.getInstance()
        val cookie = cm.getCookie("https://music.youtube.com").orEmpty()
            .takeIf { AccountStore.hasSession(it) }
            ?: cm.getCookie("https://www.youtube.com").orEmpty()
        if (!AccountStore.hasSession(cookie)) return
        done = true
        cm.flush()
        AccountStore.signIn(cookie)
        Pills.info("Signed in to YouTube Music", this)
        finish()
    }

    private inner class Chrome : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            loading = newProgress < 100
        }

        override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
            val container = frame ?: return false
            val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
            val child = runCatching { newWebView() }.getOrNull() ?: return false
            popup = child
            container.addView(
                child,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
            transport.webView = child
            resultMsg.sendToTarget()
            return true
        }

        override fun onCloseWindow(window: WebView) {
            if (window == popup) closePopup()
        }
    }

    private fun closePopup() {
        val child = popup ?: return
        popup = null
        (child.parent as? ViewGroup)?.removeView(child)
        child.destroy()
        checkSignedIn(web?.url)
    }

    companion object {
        private const val LOGIN_URL =
            "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F"
        private const val ADD_ACCOUNT_URL =
            "https://accounts.google.com/AddSession?service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F"
    }
}
