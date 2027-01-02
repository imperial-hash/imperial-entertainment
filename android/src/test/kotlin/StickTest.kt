package app.bbmplay
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
/** The one app opens on every kind of device, from Android 7.1 and Fire OS 6 (25) on, and knows a television from a phone. */
@RunWith(RobolectricTestRunner::class)
class StickTest {
    @Test @Config(sdk = [25, 28, 30, 36], qualifiers = "w960dp-h540dp-television-xhdpi") fun television() = opens(Form.Tv)
    @Test @Config(sdk = [25, 30, 36], qualifiers = "w411dp-h891dp-xxhdpi") fun phone() = opens(Form.Phone)
    @Test @Config(sdk = [30], qualifiers = "w1280dp-h800dp-xhdpi") fun tablet() = opens(Form.Phone)
    private fun opens(form: Form) { val n = android.os.Build.VERSION.SDK_INT
        // A device gives an app its own permissions when it is installed; here that has to be said.
        val own = RuntimeEnvironment.getApplication(); Shadows.shadowOf(own).grantPermissions(own.packageName + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
        val c = Robolectric.buildActivity(MainActivity::class.java).setup(); Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); assertFalse(c.get().isFinishing)
        val app = c.get().application as BbmApplication; assertNotNull(app.getDrawable(app.applicationInfo.icon)); assertEquals(form, app.bbm.platform.form); assertEquals(form == Form.Tv, Device.tv)
        val key = app.packageManager.getComponentEnabledSetting(android.content.ComponentName(app, HeadsetKey::class.java)); assertEquals(form == Form.Tv, key == android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
        println("stick $n $form open"); c.pause().stop().destroy() }
}
