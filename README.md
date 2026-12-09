# Road Rage

Road Rage is a local push-to-talk radio for Android. Nearby opens by default. Tap **Tune in**, hold **Talk** for up to seven seconds, and release to broadcast to the listeners currently connected. Incoming clips play automatically. Each tune-in session gets a temporary nickname.

The first test uses Google Nearby Connections over local radios. It needs no Road Rage account, shared Wi-Fi network, or server. The app does not collect GPS coordinates or show a map or distance. Actual range depends on the phones, vehicles, and surroundings. This build tunes out when the app leaves the foreground.

## Two-phone test

1. Give testers access to the private GitHub repository and share the prerelease link. Download and open `RoadRage-test.apk` on each Android phone. Android may ask you to allow APK installs from your browser or file manager.
2. Use phones with Android 8 or later and Google Play services. Turn on Bluetooth and Wi-Fi. Open Road Rage, tap **Tune in** on both phones, and grant the requested permissions. On older Android versions local radio discovery requires location permission and the system Location setting.
3. Keep both apps open and wait for **1 listener nearby**. Hold **Hold to talk**, speak, and release. The other phone should play the clip. Repeat in both directions. With a third phone, check that both listeners hear one broadcast.
4. Start in the same room, then repeat while parked in separate vehicles. Check how far apart you can go, whether audio plays through the connected car stereo, and whether tuning out stops incoming audio.

## Build

Use JDK 17, Gradle 8.9 and Android SDK 35. Run `gradle :app:lintDebug :app:assembleDebug`. The APK is in `app/build/outputs/apk/debug/`. GitHub Actions verifies the APK signature and attaches the APK to a prerelease for version tags.
