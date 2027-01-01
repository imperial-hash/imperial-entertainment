package app.bbmplay

import android.accounts.*
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import app.bbmplay.data.YouTube
import app.bbmplay.ui.forgetPages
import java.io.IOException
import kotlinx.coroutines.*

/** One Google account of this device, picked in Android's own window. The system hands out a pass that reads YouTube and is good for an hour; no password comes near the app. */
class DeviceAccount(private val c: Context) : YouTube.Device {
    private val box = c.getSharedPreferences("youtube", Context.MODE_PRIVATE)
    override val name: String? get() = box.getString("device", null)
    fun set(to: String?) { box.edit().putString("device", to).apply(); forgetPages(); YouTube.refresh() }
    override suspend fun pass(): String = withContext(Dispatchers.IO) { val n = name ?: throw IOException(AGAIN)
        val b = try { runInterruptible { AccountManager.get(c).getAuthToken(Account(n, GOOGLE), READ, null, false, null, null).result } } catch (e: AuthenticatorException) { throw IOException(plain(e)) } catch (e: OperationCanceledException) { throw IOException(AGAIN) } catch (e: SecurityException) { throw IOException(AGAIN) }
        // Without a pass Google wants to ask the user something first.
        b.getString(AccountManager.KEY_AUTHTOKEN) ?: throw IOException(AGAIN) }
    override suspend fun spoil(pass: String) { AccountManager.get(c).invalidateAuthToken(GOOGLE, pass) }
    companion object { const val GOOGLE = "com.google"; const val READ = "oauth2:https://www.googleapis.com/auth/youtube.readonly"; const val AGAIN = "Google wants your permission again. Choose your account in Settings, Music"
        fun plain(e: Throwable): String { val m = e.message.orEmpty(); return when {
            m.contains("UNREGISTERED", true) || m.contains("INVALID_AUDIENCE", true) -> "Google doesn't know this app yet. Check the package name and the SHA-1 of the Android client in the Google Cloud project, then wait a few minutes"
            m.contains("Restricted", true) || m.contains("denied", true) -> "Google refused. If the project is in testing, add this account to its test users"
            e is IOException || m.contains("Network", true) -> "No connection to Google. Try again"
            else -> "Google refused: ${m.ifEmpty { e.javaClass.simpleName }}" } } }
}

/** Android's account window, Google's question, and one try at the playlists, so that a mistake in the set-up shows here and not later. */
class LinkActivity : ComponentActivity() {
    private val scope = MainScope()
    private val pick = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> val n = r.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME); if (r.resultCode == Activity.RESULT_OK && n != null) allow(n) else finish() }
    override fun onCreate(b: Bundle?) { super.onCreate(b)
        if (b == null) choose() }
    private fun choose() { try { pick.launch(AccountManager.newChooseAccountIntent(null, null, arrayOf(DeviceAccount.GOOGLE), null, null, null, null)) } catch (_: android.content.ActivityNotFoundException) { fail("This device has no window for choosing accounts") } }
    private fun allow(n: String) { AccountManager.get(this).getAuthToken(Account(n, DeviceAccount.GOOGLE), DeviceAccount.READ, null, this, { f ->
        try { if (f.result.getString(AccountManager.KEY_AUTHTOKEN) == null) fail("Google gave no permission") else check(n) } catch (_: OperationCanceledException) { finish() } catch (e: Exception) { fail(DeviceAccount.plain(e)) } }, null) }
    private fun check(n: String) { val d = YouTube.device as? DeviceAccount ?: return finish(); val before = d.name; d.set(n)
        scope.launch { try { YouTube.tryDevice(); (application as BbmApplication).bbm.say("Your YouTube playlists are here"); finish() } catch (e: CancellationException) { throw e } catch (e: Exception) { d.set(before); fail(e.message ?: "It didn't work") } } }
    private fun fail(why: String) { if (isFinishing || isDestroyed) return; AlertDialog.Builder(this).setTitle("The account couldn't be used").setMessage(why).setPositiveButton("Close") { _, _ -> finish() }.setOnCancelListener { finish() }.apply { if (why == YouTube.NO_CHANNEL) { setNeutralButton("Other account") { _, _ -> choose() }; setNegativeButton("Full sign-in") { _, _ -> startActivity(android.content.Intent(this@LinkActivity, SignInActivity::class.java)); finish() } } }.show() }
    override fun onDestroy() { scope.cancel(); super.onDestroy() }
}
