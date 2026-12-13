# SADR Android SDK — 0.1.0-beta.1, IPC v1

Install/update SADR Manager (com.sadr.posscale) before the client application. Configure USB and enable/start the weighing service in Manager. The AAR binds to a separate IPC bridge: no USB access, no second serial runtime, no auto-start of the weighing service, no maintenance or calibration.

Build the independent public project: `gradlew.bat :sdk:assembleRelease :samples:android:assembleDebug testDebugUnitTest`. The Manager is supplied only as a signed APK in Releases.
AAR: `sdk/build/outputs/aar/sdk-release.aar`. Sample APK: `samples/android/build/outputs/apk/debug/android-debug.apk` (check output directory if AGP names differ).

In an Android client put the AAR in libs and add `implementation(files("libs/SadrPosScaleSDK-0.1.0-beta.1.aar"))`. minSdk 26. No USB or other third-party library dependencies. For a local AAR in a Java-only project, also add `implementation("org.jetbrains.kotlin:kotlin-stdlib:2.2.10")` (Kotlin Android projects normally already include it). Read permission and package visibility merge from the AAR. For controls add to the client manifest:
```xml
<uses-permission android:name="com.sadr.posscale.permission.CONTROL_SCALE" />
```
Request the dangerous control permission at runtime, with operator consent. Read permission is normal: any installed app declaring it may read. This is local IPC, not authentication or a network API; control permission is checked on every command. Install the provider first so Android knows the custom permissions.

```kotlin
import com.sadr.posscale.sdk.ScaleClient

val client = ScaleClient(this)
client.connect() // asynchronous; true only means bind requested
// Call on main thread after isConnected is true (e.g. every 250 ms while UI visible).
client.read { reply ->
    val reading = reply.reading
    val grams = reading?.takeIf { it.isFreshAt(android.os.SystemClock.elapsedRealtime()) }?.weightGrams
    // null = unavailable, 0 = measured zero. stable applies only to a fresh reading.
}
// After control permission and a fresh reading with supportsZero:
client.zero { reply -> /* accepted = queued, not physical ACK */ }
// On lifecycle stop: client.close()
```

Also available: tare, clearTare, manualTare(grams, callback), supportsZero/Tare/ClearTare/ManualTare. POS supports all four; T-PLUS/Vista PL supports Zero/Tare; Vista B and LSG passive, no writes. Manual tare 1–9990 g. Link status and USB status are separate. Negative grams retained. Hardware stability nullable. Always use isFreshAt before consuming a cached snapshot (400 ms validity). The SDK invalidates stale weight on receipt. Client calls and callbacks use main thread; never block waiting for a response. No automatic command retry; TIMEOUT does not prove a command was not queued. No more than eight outstanding requests per client. If the bridge disconnects, discard last display and wait for a new valid reading; close unbinds, not stops the weighing service. For Java, ScaleCallback is a SAM interface and properties have getters.

The operator confirmed reference-device SDK operation, concurrent clients and the longer-running Beta.1 test without observed issues. Full compatibility/security qualification remains open. See samples/android and the public README.

## Java example

```java
ScaleClient client = new ScaleClient(this);
client.connect();
// On main thread, after client.isConnected():
client.read(reply -> {
    ScaleReading r = reply.getReading();
    Integer grams = r != null && r.isFreshAt(android.os.SystemClock.elapsedRealtime())
        ? r.getWeightGrams() : null;
});
// On lifecycle stop: client.close();
```
