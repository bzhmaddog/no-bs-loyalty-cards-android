# No BS Loyalty Cards

A simple Android app that replaces your plastic loyalty cards. No accounts, no ads, no tracking, no network access.

## Features

- **Scan to add:** point the camera at a barcode or QR code, type the shop name, done.
- **Show at the checkout:** the code is redrawn in its original format, at full brightness.
- **Recognisable tiles:** built-in logos for many common shops, or use your own picture.
- **Widget:** your most used cards on the home screen, and on the lock screen where the device supports it.
- **Backup:** save your cards to a file and restore them later.
- **18 languages.**

Supported codes: EAN-13, EAN-8, UPC-A, UPC-E, Code 128 (including GS1-128), Code 39, Code 93, ITF, Codabar, QR Code, Aztec, Data Matrix and PDF417.

## Privacy

The app doesn't request internet access, and the camera is only used to scan cards. Cards are stored on the device. Android's own backup is enabled, so your cards may be included in your device's cloud backup if you have that turned on.

Cards opened from the lock screen widget are shown without unlocking the phone.

## Requirements

Android 7.0 (API 24) or later, and a camera.

## Building

Open the project in Android Studio, or use the command line with JDK 17 or later and the Android SDK installed:

```sh
./gradlew assembleDebug          # build the debug APK
./gradlew installDebug           # install it on a connected device
./gradlew testDebugUnitTest      # run the unit tests
./gradlew connectedDebugAndroidTest  # run the tests on a connected device
```

## Built with

Kotlin, Jetpack Compose, Material 3, CameraX and [ZXing](https://github.com/zxing/zxing).

## Trademarks

Shop names and logos belong to their respective owners. This app is not affiliated with or endorsed by them.

## License

[PolyForm Noncommercial 1.0.0](LICENSE.md): you may use, change and share this app for any noncommercial purpose. Commercial use is not permitted.

Shop logos and third-party libraries are not covered by this license and remain under their own terms.
