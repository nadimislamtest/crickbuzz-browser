package com.allinone.browser

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*

class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private var web: WebView? = null
    private var browserBar: LinearLayout? = null
    private val bg = 0xFF10101A.toInt()
    private val panel = 0xFF201D30.toInt()
    private val accent = 0xFF9B7BFF.toInt()
    private val white = 0xFFF7F5FF.toInt()

    data class Site(val name: String, val url: String)
    private val groups = linkedMapOf(
        "🏏  Sports" to listOf(
            Site("Cricbuzz","https://www.cricbuzz.com/"), Site("ESPN","https://www.espn.com/"),
            Site("SofaScore","https://www.sofascore.com/"), Site("Flashscore","https://www.flashscore.com/"),
            Site("Goal","https://www.goal.com/"), Site("FIFA","https://www.fifa.com/"),
            Site("All Football","https://www.allfootballapp.com/"), Site("ICC","https://www.icc-cricket.com/")
        ),
        "🎬  Movies & Video" to listOf(
            Site("Plex","https://watch.plex.tv/"), Site("Tubi","https://tubitv.com/"),
            Site("Pluto TV","https://pluto.tv/"), Site("YouTube","https://m.youtube.com/"),
            Site("Internet Archive","https://archive.org/details/feature_films")
        ),
        "🎵  Music" to listOf(
            Site("Spotify","https://open.spotify.com/"), Site("YouTube Music","https://music.youtube.com/"),
            Site("SoundCloud","https://soundcloud.com/"), Site("Audiomack","https://audiomack.com/"),
            Site("Bandcamp","https://bandcamp.com/")
        ),
        "🎮  Games" to listOf(
            Site("Poki","https://poki.com/"), Site("CrazyGames","https://www.crazygames.com/"),
            Site("Y8","https://www.y8.com/"), Site("itch.io","https://itch.io/games/free")
        ),
        "📺  Free Live TV" to listOf(
            Site("BTV","https://www.btv.gov.bd/"), Site("DW English","https://www.dw.com/en/live-tv/s-100825"),
            Site("Al Jazeera English","https://www.aljazeera.com/live/"), Site("NASA TV","https://www.nasa.gov/nasatv/"),
            Site("France 24","https://www.france24.com/en/live")
        ),
        "🌐  Internet & Tools" to listOf(
            Site("Google","https://www.google.com/"), Site("Wikipedia","https://www.wikipedia.org/"),
            Site("Reddit","https://www.reddit.com/"), Site("ChatGPT","https://chatgpt.com/"),
            Site("Translate","https://translate.google.com/"), Site("Gmail","https://mail.google.com/")
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        showHome()
    }

    private fun base(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(18, 18, 18, 12)
        setBackgroundColor(bg)
    }

    private fun text(value: String, size: Float, color: Int = white): TextView =
        TextView(this).apply { text = value; textSize = size; setTextColor(color); setPadding(4, 8, 4, 8) }

    private fun button(label: String, action: () -> Unit): Button = Button(this).apply {
        text = label; setTextColor(white); setBackgroundColor(panel); isAllCaps = false
        setOnClickListener { action() }
    }

    private fun showHome() {
        destroyWeb()
        root = base()
        root.addView(text("✦  ALL IN ONE", 25f))
        root.addView(text("Your lightweight entertainment hub", 13f, 0xFFB9B2CC.toInt()))
        val search = EditText(this).apply {
            hint = "Search Google or enter website address"
            setSingleLine(true); imeOptions = EditorInfo.IME_ACTION_GO
            setTextColor(white); setHintTextColor(0xFFAAA3BB.toInt())
            setPadding(16, 12, 16, 12); setBackgroundColor(panel)
            setOnEditorActionListener { _, _, _ -> openUrl(text.toString()); true }
        }
        root.addView(search)
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        groups.forEach { (title, sites) ->
            content.addView(text(title, 19f))
            val grid = GridLayout(this).apply { columnCount = 2 }
            sites.forEach { site ->
                val b = button("✧  " + site.name) { openUrl(site.url) }
                val lp = GridLayout.LayoutParams().apply {
                    width = 0; height = 58; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(4, 4, 4, 4)
                }
                grid.addView(b, lp)
            }
            content.addView(grid)
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val browser = button("＋  Open Incognito Browser") { openUrl("https://www.google.com/") }
        root.addView(browser)
        setContentView(root)
    }

    private fun openUrl(raw: String) {
        val url = if (raw.startsWith("http://") || raw.startsWith("https://")) raw
                  else if (raw.contains(".") && !raw.contains(" ")) "https://$raw"
                  else "https://www.google.com/search?q=" + android.net.Uri.encode(raw)
        root = base()
        browserBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(button("←") { if (web?.canGoBack() == true) web?.goBack() else showHome() }, LinearLayout.LayoutParams(48, 52))
            addView(button("⌂") { showHome() }, LinearLayout.LayoutParams(48, 52))
            addView(button("↻") { web?.reload() }, LinearLayout.LayoutParams(48, 52))
            addView(button("×") { showHome() }, LinearLayout.LayoutParams(48, 52))
        }
        root.addView(browserBar)
        val address = EditText(this).apply {
            setText(url); setTextColor(white); setSingleLine(true); imeOptions = EditorInfo.IME_ACTION_GO
            setBackgroundColor(panel)
            setOnEditorActionListener { _, _, _ -> web?.loadUrl(text.toString()); true }
        }
        root.addView(address)
        web = WebView(this).apply {
            setBackgroundColor(bg)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = false
            settings.cacheMode = WebSettings.LOAD_NO_CACHE
            settings.setSupportMultipleWindows(false)
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.saveFormData = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
                    view.loadUrl(url); address.setText(url); return true
                }
                override fun onPageFinished(view: WebView, url: String) { address.setText(url) }
            }
            webChromeClient = WebChromeClient()
            loadUrl(url)
        }
        root.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun destroyWeb() {
        web?.apply { stopLoading(); loadUrl("about:blank"); clearHistory(); clearCache(true); removeAllViews(); destroy() }
        web = null
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorageClear.clear()
    }

    override fun onStop() {
        super.onStop()
        destroyWeb()
    }

    override fun onDestroy() {
        destroyWeb()
        super.onDestroy()
    }

    override fun onBackPressed() {
        if (web?.canGoBack() == true) web?.goBack() else showHome()
    }

    private object WebStorageClear {
        fun clear() { android.webkit.WebStorage.getInstance().deleteAllData() }
    }
}
