# Transferee for Android

Send files between your PC and phone with a QR code. By NODE Development.

- Web app: https://nodedevfivem.github.io/qrdrop/
- Download the APK from [Releases](https://github.com/nodedevfivem/transferee/releases).

## What the app adds to the web version
- Animated logo intro
- Built-in QR scanner (scanning with the phone camera also opens the app)
- Received files are saved to **Download/Transferee**
- Share / copy link, keeps the screen on during transfers

## Building
GitHub Actions builds the APK on every push. Pushing a tag like `v1.0.1` publishes a Release.
Signing uses the `KEYSTORE_BASE64` and `KEYSTORE_PASSWORD` repository secrets.
