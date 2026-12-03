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
GitHub Actions builds the APK on every push. Every push to main publishes (or refreshes) the Release named after `version.txt`. Bump it, e.g. to 1.0.1, to ship an update.
Signing: the first build creates `signing/transferee.p12`, locked with the owner's `KEYSTORE_PASSWORD` repository secret. Keep that password safe; every update must be signed with it.
