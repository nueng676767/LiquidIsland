# Liquid Island (LSPosed module)

Liquid-glass restyle for the Dynamic Island window + music bars (accent #F8594E sampled from your video,
bars bounce to the music).

## Target: Android 16 / XOS 16
- compileSdk/targetSdk 36, minSdk 31 (Android 12+ for window blur). Build with Android Studio Ladybug+ (AGP 8.9.1, Gradle 8.11.1+, JDK 17).
- Use the JingMatrix LSPosed fork v1.10.2 or newer (it states full Android 16 support). Old zygisk-lsposed builds crash on Android 16.
- Infinix calls the island "Dynamic Bar"; `Config.MATCH` already includes `dynamic.?bar`.
  Still check the logs (below) because the real window title depends on the XOS build.

## Build
Open in Android Studio (or `gradle assembleRelease`), install the APK.

## In-app screens
- First launch shows a checklist: Xposed framework / Scope / Root access / SystemUI hooked, with Grant and Restart buttons and Continue.
  Reopen it any time from the Status button.
- Settings (applied live, no rebuild): enable switch, blur, darkness, top highlight, edge light, moving shine,
  color (from cover art or a fixed color with hue slider), bar count / thickness / sensitivity, fake-beat option.
- Restart SystemUI button (needs root) at the bottom of Settings.
- Advanced > "Windows seen in System UI": tap the entry that is your island to set the match automatically (no logcat needed).
  The module now works in every app you add to its scope, not only System UI.

## Enable
LSPosed Manager -> Modules -> Liquid Island -> enable -> scope: System UI (or your island app) -> reboot / kill the app.

## First-run tuning (important)
Every island app names its window differently.
1. Enable the module, trigger the island (e.g. start a screen recording like in your video).
2. LSPosed Manager -> Logs -> Module logs, look for lines `LiquidIsland: addView title=... view=...`.
3. Put a word from the island's title/class into `Config.MATCH`, and its package into `Config.TARGETS`
   and `res/values/arrays.xml`. Rebuild.

## Song audio + cover colors
- Colors: taken from the playing song's cover art (MediaSession metadata), blended smoothly; the default red-coral from your video is used when there is no cover.
- Audio: the module measures the real song with Visualizer (FFT -> 5 bands), trying the player's audio session first, then global session 0.
  Module log `REAL audio capture ON` = bars follow the music. `NOT available` = bars only breathe gently
  (set `Config.ALLOW_SYNTHETIC_BEAT = true` for a fixed 199 BPM beat instead - that one is NOT measured).
- If capture is denied: `pm grant com.android.systemui android.permission.RECORD_AUDIO` (adb/root shell).
