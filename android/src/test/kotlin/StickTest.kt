package app.bbmplay
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
/** The television app opens on what Fire TV sticks run: Fire OS 6 (25), 7 (28) and 8 (30). */
@RunWith(RobolectricTestRunner::class) @Config(sdk = [25, 28, 30], qualifiers = "w960dp-h540dp-television-xhdpi")
class StickTest {
    @Test fun opens() { assumeTrue(BuildConfig.TV); val n = android.os.Build.VERSION.SDK_INT
        // A device gives an app its own permissions when it is installed; here that has to be said.
        val own = RuntimeEnvironment.getApplication(); Shadows.shadowOf(own).grantPermissions(own.packageName + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
        val c = Robolectric.buildActivity(MainActivity::class.java).setup(); Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); assertFalse(c.get().isFinishing)
        val app = c.get().application as BbmApplication; assertNotNull(app.getDrawable(app.applicationInfo.icon))
        val e = ExoEngine::class.java.declaredMethods.first { it.name.startsWith("focus") }; println("stick $n open ${c.get().window.decorView.width} light=${app.bbm.light} focus=${e.name}")
        c.pause().stop().destroy() }
}
