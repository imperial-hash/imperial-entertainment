# Imperial Entertainment

Music, YouTube and Trinidad & Tobago radio in one app, for Android phones, Fire TV and Windows.

## Download

Get the newest version from [Releases](https://github.com/imperial-hash/imperial-entertainment/releases/latest):

| Device | File |
| --- | --- |
| Android phones, tablets, Android TV, and Fire TV (Fire OS 6, 7 or 8) | `Imperial-Entertainment-<version>.apk` |
| Windows 10 or 11, 64-bit | `Imperial-Entertainment-<version>-Setup.exe` |

The app recognises the device by itself; it needs Android 7.1 or later. Fire TV sticks that run Vega OS can't install Android apps.

After the first install, the app looks for new versions on this page by itself. You can also check in **Settings > Updates**.

## Build

You need JDK 21 and the Android SDK.

```
./gradlew :android:assembleRelease
./gradlew -Pdesktop -Pwindows :desktop:classpath    # then packaging/windows.sh
```

Release builds are signed with `keystore/keystore.properties`, which is not part of this repository. Without the same key, a build can't be installed over the released app.

## Licence

GPL-3.0, see [LICENSE](LICENSE). This is a modified version of another GPL-3.0 app. Its copyright notice and the licences of all the parts are in [licences/LICENCES.txt](licences/LICENCES.txt).
