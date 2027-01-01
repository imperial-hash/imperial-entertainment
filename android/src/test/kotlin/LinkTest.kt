package app.bbmplay
import android.accounts.AccountManager
import android.app.Activity
import android.content.Intent
import app.bbmplay.data.YouTube
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class) @Config(sdk = [36])
class LinkTest {
    @Test fun opensTheAccountWindowAndCloses() {
        val a = Robolectric.buildActivity(LinkActivity::class.java).setup().get(); val s = Shadows.shadowOf(a)
        val i = s.nextStartedActivityForResult; println("asked ${i.intent.component ?: i.intent.action}"); assertNotNull(i)
        s.receiveResult(i.intent, Activity.RESULT_CANCELED, null); assertTrue(a.isFinishing); assertNull(YouTube.linked.value)
        val d = YouTube.device as DeviceAccount; d.set("me@example.com"); assertEquals("me@example.com", YouTube.linked.value); d.set(null); assertNull(YouTube.linked.value)
        assertTrue(DeviceAccount.plain(android.accounts.AuthenticatorException("UNREGISTERED_ON_API_CONSOLE")).contains("SHA-1"))
    }
}
