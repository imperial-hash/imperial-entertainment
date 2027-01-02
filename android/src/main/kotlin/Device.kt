package app.bbmplay

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration

/** One app for every Android device: what it runs on is looked up once, as the first thing when the app starts. */
object Device {
    /** A television, a Fire TV stick or a box: worked with a remote, seen from the sofa. */
    var tv = false; private set
    fun look(c: Context) { val p = c.packageManager; fun has(f: String) = p.hasSystemFeature(f)
        tv = c.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_TELEVISION ||
            (c.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager)?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            has(PackageManager.FEATURE_LEANBACK) || has("amazon.hardware.fire_tv") ||
            // Boxes that don't say what they are have no touch at all. Computers and cars can lack it too, and are no televisions.
            !has(PackageManager.FEATURE_TOUCHSCREEN) && !has("android.hardware.faketouch") && !has("org.chromium.arc") && !has("android.hardware.type.pc") && !has("android.hardware.type.automotive") }
}
