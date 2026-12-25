package com.music.bitchord.auth

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.net.http.SslError
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.music.bitchord.R
import com.music.bitchord.data.DebugLog as Log
import com.music.bitchord.data.web.QuietWebChromeClient

private const val EXTRA_MODE = "mode"
private const val EXTRA_COOKIE = "cookie"
private const val EXTRA_PAGE_ID = "pageId"
private const val EXTRA_DATA_SYNC_ID = "dataSyncId"
private const val EXTRA_AUTH_USER = "authUser"
private const val EXTRA_VISITOR_DATA = "visitorData"
private const val EXTRA_CLIENT_VERSION = "clientVersion"

/** How long a page may take before the screen offers a way out. */
private const val SLOW_AFTER_MS = 20_000L

/** Opens [GoogleSignInActivity] whenever [mode] is set, and hands back what it read. */
@Composable
fun GoogleSignInHost(
    mode: WebSessionMode?,
    cookie: () -> String?,
    onResult: (CapturedSession?, WebSessionMode) -> Unit,
) {
    val context = LocalContext.current
    // Saved, so a recreated app does not open a second copy over the first.
    var open by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        open = false
        val data = result.data
        val which = WebSessionMode.entries.firstOrNull { it.name == data?.getStringExtra(EXTRA_MODE) }
        val session = data?.takeIf { result.resultCode == Activity.RESULT_OK }?.let(::sessionFrom)
        onResult(session, which ?: mode ?: WebSessionMode.SIGN_IN)
    }
    LaunchedEffect(mode) {
        if (mode != null && !open) {
            open = true
            launcher.launch(
                Intent(context, GoogleSignInActivity::class.java)
                    .putExtra(EXTRA_MODE, mode.name)
                    .putExtra(EXTRA_COOKIE, if (mode == WebSessionMode.SWITCH_CHANNEL) cookie() else null),
            )
        }
    }
}

private fun sessionFrom(data: Intent): CapturedSession? {
    val cookie = data.getStringExtra(EXTRA_COOKIE) ?: return null
    return CapturedSession(
        cookie = cookie,
        pageId = data.getStringExtra(EXTRA_PAGE_ID),
        dataSyncId = data.getStringExtra(EXTRA_DATA_SYNC_ID),
        authUser = data.getStringExtra(EXTRA_AUTH_USER),
        visitorData = data.getStringExtra(EXTRA_VISITOR_DATA),
        clientVersion = data.getStringExtra(EXTRA_CLIENT_VERSION),
        loggedIn = true,
    )
}

/**
 * Google sign-in in a plain window: a bar, a progress line and the page, with
 * nothing of the app's own drawing underneath or on top of it. It says how far
 * the page got, so a page that will not load is not just a black screen.
 */
class GoogleSignInActivity : ComponentActivity() {
    private var web: WebView? = null
    private lateinit var status: TextView
    private lateinit var progress: ProgressBar
    private lateinit var use: Button
    private lateinit var help: LinearLayout
    private var mode = WebSessionMode.SIGN_IN

    private val slow = Runnable {
        val version = runCatching { WebView.getCurrentWebViewPackage()?.versionName }.getOrNull() ?: "?"
        offerHelp(getString(R.string.login_slow, progress.progress, version))
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mode = WebSessionMode.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_MODE) }
            ?: WebSessionMode.SIGN_IN
        setResult(Activity.RESULT_CANCELED, Intent().putExtra(EXTRA_MODE, mode.name))

        val dp = resources.displayMetrics.density
        fun px(value: Int) = (value * dp).toInt()
        fun button(text: Int, onClick: () -> Unit) = Button(this).apply {
            setText(text)
            isAllCaps = false
            setOnClickListener { onClick() }
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
        }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        bar.addView(button(R.string.close) { finish() })
        bar.addView(
            TextView(this).apply {
                setText(if (mode == WebSessionMode.SIGN_IN) R.string.sign_in_youtube_music else R.string.choose_profile)
                setTextColor(Color.BLACK)
                textSize = 16f
                setPadding(px(8), 0, px(8), 0)
            },
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f),
        )
        use = button(R.string.use_this_profile) { capture() }.apply { visibility = View.GONE }
        bar.addView(use)
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        status = TextView(this).apply {
            setTextColor(Color.DKGRAY)
            textSize = 12f
            setPadding(px(12), px(2), px(12), px(2))
        }
        help = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        help.addView(button(R.string.login_retry) { web?.reload() })
        help.addView(button(R.string.login_try_site) { web?.loadUrl("$YT_MUSIC_ORIGIN/") })

        root.addView(bar, MATCH_PARENT, WRAP_CONTENT)
        root.addView(progress, MATCH_PARENT, WRAP_CONTENT)
        root.addView(status, MATCH_PARENT, WRAP_CONTENT)
        root.addView(help, MATCH_PARENT, WRAP_CONTENT)
        setContentView(root)
        WindowCompat.getInsetsController(window, root).isAppearanceLightStatusBars = true
        WindowCompat.getInsetsController(window, root).isAppearanceLightNavigationBars = true
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        val page = runCatching { WebView(this) }.getOrElse {
            Log.w("BitChord", "no WebView for sign-in: ${it.message}")
            status.text = getString(R.string.login_page_failed)
            progress.visibility = View.GONE
            return
        }
        web = page
        if (mode == WebSessionMode.SIGN_IN) {
            BrowserSession.clearGoogleCookies()
            page.clearCache(true)
            page.clearHistory()
        } else {
            intent.getStringExtra(EXTRA_COOKIE)?.let(BrowserSession::installGoogleCookies)
        }
        configure(page)
        root.addView(page, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (web?.canGoBack() == true) web?.goBack() else finish()
                }
            },
        )
        page.loadUrl(if (mode == WebSessionMode.SIGN_IN) GOOGLE_LOGIN_URL else "$YT_MUSIC_ORIGIN/")
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configure(page: WebView) {
        page.settings.javaScriptEnabled = true
        page.settings.domStorageEnabled = true
        // Google turns away a browser that says it is embedded in an app.
        page.settings.userAgentString = page.settings.userAgentString
            .replace("; wv", "")
            .replace(Regex("Version/\\d+\\.\\d+ "), "")
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(page, true)
        page.webChromeClient = object : QuietWebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progress.progress = newProgress
            }
        }
        page.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                // intent:// and friends would otherwise end in an error page.
                val scheme = request?.url?.scheme
                return scheme != "https" && scheme != "http"
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                use.visibility = View.GONE
                help.visibility = View.GONE
                progress.visibility = View.VISIBLE
                status.text = url?.let { Uri.parse(it).host }.orEmpty()
                page.removeCallbacks(slow)
                page.postDelayed(slow, SLOW_AFTER_MS)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                page.removeCallbacks(slow)
                progress.visibility = View.INVISIBLE
                if (url?.startsWith(YT_MUSIC_ORIGIN) == true) use.visibility = View.VISIBLE
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                if (request?.isForMainFrame != true) return
                page.removeCallbacks(slow)
                offerHelp("${getString(R.string.login_page_failed)} ${error?.description} (${error?.errorCode})")
            }

            override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                handler?.cancel()
                page.removeCallbacks(slow)
                offerHelp("${getString(R.string.login_page_failed)} SSL ${error?.primaryError}")
            }

            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                Log.w("BitChord", "the sign-in page's process went away")
                Toast.makeText(this@GoogleSignInActivity, R.string.login_page_failed, Toast.LENGTH_LONG).show()
                finish()
                return true
            }
        }
    }

    private fun offerHelp(reason: String) {
        Log.w("BitChord", "sign-in page: $reason")
        status.text = reason
        help.visibility = View.VISIBLE
    }

    private fun capture() {
        val page = web ?: return
        use.isEnabled = false
        captureFrom(
            page,
            onCaptured = { session ->
                setResult(
                    Activity.RESULT_OK,
                    Intent()
                        .putExtra(EXTRA_MODE, mode.name)
                        .putExtra(EXTRA_COOKIE, session.cookie)
                        .putExtra(EXTRA_PAGE_ID, session.pageId)
                        .putExtra(EXTRA_DATA_SYNC_ID, session.dataSyncId)
                        .putExtra(EXTRA_AUTH_USER, session.authUser)
                        .putExtra(EXTRA_VISITOR_DATA, session.visitorData)
                        .putExtra(EXTRA_CLIENT_VERSION, session.clientVersion),
                )
                finish()
            },
            onUnavailable = {
                use.isEnabled = true
                Toast.makeText(this, R.string.profile_unavailable, Toast.LENGTH_LONG).show()
            },
        )
    }

    override fun onDestroy() {
        web?.let {
            it.removeCallbacks(slow)
            (it.parent as? android.view.ViewGroup)?.removeView(it)
            it.destroy()
        }
        web = null
        super.onDestroy()
    }
}
