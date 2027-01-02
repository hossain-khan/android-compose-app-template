# Android signing keystore

## Debug signing

The bundled [debug.keystore](debug.keystore) signs debug builds. Local release builds and GitHub Actions snapshots also use it when production signing is unconfigured.

- Store password and key password — `android`
- Key alias — `androiddebugkey`

## Production signing

Follow the [release setup guide](../RELEASE.md) to create a production keystore and configure the repository secrets. Keep the production keystore outside the repository.

- [Test APK Signing Using Keystore](../.github/workflows/test-keystore-apk-signing.yml) checks the signing configuration and verifies the APK certificate.
- [Android Release Build](../.github/workflows/android-release.yml) builds APK and AAB artifacts and attaches them to published GitHub releases. Publishing requires production signing credentials.
