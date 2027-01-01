package app.bbmplay

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.*
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import app.bbmplay.data.YouTube
import app.bbmplay.ui.forgetPages

/** The sign-in lives in Android's own cookie store of this app. Nothing else keeps it, and backups of the library do not hold it. */
class YouTubeAccount(c: Context) : YouTube.Account {
    // Asking the cookie store loads the whole browser, so the start of the app only reads this mark.
    private val box = c.getSharedPreferences("youtube", Context.MODE_PRIVATE)
    override val signed get() = box.getBoolean("signed", false)
    override fun cookies(): String? = runCatching { CookieManager.getInstance().getCookie(AT) }.getOrNull()
    override fun keep(fresh: List<String>) { runCatching { CookieManager.getInstance().let { m -> fresh.forEach { m.setCookie(AT, it) }; m.flush() } } }
    fun mark(on: Boolean) { box.edit().putBoolean("signed", on).apply(); forgetPages(); YouTube.refresh() }
    fun leave() { runCatching { CookieManager.getInstance().let { it.removeAllCookies(null); it.flush() }; WebStorage.getInstance().deleteAllData() }; mark(false) }
    companion object { const val AT = "https://www.youtube.com" }
}

/** Google's own sign-in page. The password is typed there; the app never sees it. The address stands above, so that one can check it. */
class SignInActivity : ComponentActivity() {
    private var web: WebView? = null; private var done = false
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val dp = resources.displayMetrics.density; fun px(n: Int) = (n * dp).toInt()
        val address = TextView(this).apply { setTextColor(Color.WHITE); textSize = 14f; maxLines = 1; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        val close = TextView(this).apply { text = "Cancel"; setTextColor(Color.WHITE); textSize = 15f; setPadding(px(16), px(14), px(16), px(14)); isClickable = true; isFocusable = true; setOnClickListener { finish() } }
        val w = try { WebView(this) } catch (_: Exception) { android.widget.Toast.makeText(this, "Android System WebView is missing or switched off", android.widget.Toast.LENGTH_LONG).show(); finish(); return }
        web = w
        val bar = LinearLayout(this).apply { gravity = android.view.Gravity.CENTER_VERTICAL; setPadding(px(16), 0, 0, 0); addView(address); addView(close) }
        val all = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(24, 24, 27)); addView(bar); addView(w, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)) }
        ViewCompat.setOnApplyWindowInsetsListener(all) { v: View, i -> val s = i.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime()); v.setPadding(s.left, s.top, s.right, s.bottom); WindowInsetsCompat.CONSUMED }
        setContentView(all)
        w.settings.apply { javaScriptEnabled = true; domStorageEnabled = true; allowFileAccess = false; allowContentAccess = false }
        w.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) = r.url.scheme != "https"
            override fun onPageStarted(v: WebView, url: String?, icon: android.graphics.Bitmap?) { address.text = android.net.Uri.parse(url.orEmpty()).host.orEmpty() }
            override fun onPageFinished(v: WebView, url: String?) { check(url) }
        }
        onBackPressedDispatcher.addCallback(this) { if (w.canGoBack()) w.goBack() else finish() }
        w.loadUrl("https://accounts.google.com/ServiceLogin?service=youtube&continue=" + android.net.Uri.encode("https://www.youtube.com/signin?action_handle_signin=true&app=desktop&next=%2F"))
    }
    private fun check(url: String?) {
        val host = android.net.Uri.parse(url.orEmpty()).host.orEmpty(); if (done || host != "youtube.com" && !host.endsWith(".youtube.com")) return
        val account = YouTube.account as? YouTubeAccount ?: return
        if (YouTube.key(account.cookies()) == null) return
        done = true; CookieManager.getInstance().flush(); account.mark(true); (application as BbmApplication).bbm.say("Signed in to YouTube"); setResult(Activity.RESULT_OK); finish()
    }
    override fun onDestroy() { web?.let { (it.parent as? ViewGroup)?.removeView(it); it.destroy() }; web = null; super.onDestroy() }
}
