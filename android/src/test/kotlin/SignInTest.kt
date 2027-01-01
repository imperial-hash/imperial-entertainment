package app.bbmplay
import android.webkit.CookieManager
import app.bbmplay.data.YouTube
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class) @Config(sdk = [36])
class SignInTest {
    @Test fun opensGoogleAndClosesWhenSignedIn() {
        val a = Robolectric.buildActivity(SignInActivity::class.java).setup().get()
        fun find(v: android.view.View): android.webkit.WebView? = v as? android.webkit.WebView ?: (v as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it)) } }
        val w = find(a.window.decorView)!!; val s = Shadows.shadowOf(w); println("opened ${s.lastLoadedUrl}")
        assertTrue(s.lastLoadedUrl.startsWith("https://accounts.google.com/"))
        s.webViewClient.onPageFinished(w, "https://www.youtube.com/"); assertFalse(a.isFinishing); assertFalse(YouTube.signed.value)
        CookieManager.getInstance().setCookie("https://www.youtube.com", "SAPISID=abc/def")
        s.webViewClient.onPageFinished(w, "https://evil.example/?youtube.com"); assertFalse(a.isFinishing)
        s.webViewClient.onPageFinished(w, "https://www.youtube.com/"); assertTrue(a.isFinishing); assertTrue(YouTube.signed.value)
        (YouTube.account as YouTubeAccount).leave(); assertFalse(YouTube.signed.value); println("signed out ok")
    }
}
