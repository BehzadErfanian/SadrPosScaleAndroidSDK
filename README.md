# SADR POS Scale — Android SDK

Official developer integration for SADR weighing scales | توزین صدر

**Developer: Behzad Erfanian (بهزاد عرفانیان) · SADR**

Public preview: **0.1.0-beta.1** (Android SDK IPC v1, HTTP API v1).

The SADR POS Scale Android app runs the weighing service. Your Android application binds through the SDK AAR or uses the optional HTTP API. There is one serial-port owner; the SDK never opens USB or starts/stops the scale service.

## Downloads

Source and documentation are available now. Signed binaries will appear in [Releases](https://github.com/BehzadErfanian/SadrPosScaleAndroidSDK/releases) under v0.1.0-beta.1 after verification; until then, the APK/AAR downloads are pending.

| File | Purpose |
| --- | --- |
| SadrPosScale-0.1.0-beta.1.apk | Signed Manager and weighing service; install first |
| SadrPosScaleSDK-0.1.0-beta.1.aar | Android integration library |
| SadrSdkSample-0.1.0-beta.1.apk | Signed sample client |
| SHA256SUMS.txt | File integrity manifest |

When the signed binaries are available, install the Manager, configure the scale and start its service before using the sample. Android 8.0 (API 26) minimum; reference device Z100, Android 11/API 30, 32-bit. Other devices and adapters require qualification.

## Documentation

- [راهنمای نصب و استفاده (فارسی)](docs/USER_GUIDE_FA.md)
- [راهنمای توسعه‌دهندگان SDK (فارسی)](docs/SDK_FA.md)
- [Android SDK reference and examples (English)](sdk/README.md)
- [REST API, WebSocket and mobile pairing](api/README.md)
- [Sample source](samples/android)

## Build the public project

Install Android SDK 36 and the compatible Android Studio/JDK (Java 17 bytecode). On Windows run:

    .\gradlew.bat testDebugUnitTest :sdk:assembleRelease :samples:android:assembleDebug

The public source contains only the client SDK, sample, and documentation. The Manager/service APK is distributed as a binary; its internal communication engine and technician tooling are not published. The public sample uses system typography.

## Preview status

The operator reported successful weighing, calibration/support acceptance (internal), local APK installation, SDK/Web App/overlay integration, and no observed issue in the subsequent long-running test on the reference setup. Exact soak metrics and the full security/device matrix were not supplied. This is a prerelease, not a blanket compatibility or production certification.

SADR branding and SDK are provided for SADR integration. No open-source license or unrestricted redistribution permission is declared by this preview; contact SADR for applicable distribution terms.
