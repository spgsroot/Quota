# Releasing Quota

1. Before making the repository public, review the complete history (old commits include local Kotlin compiler logs), CI artifacts, old debug releases and author metadata. Removing a file from the tip does not remove its history. Confirm asset rights, retain third-party notices and enable private vulnerability reporting. Suggested About text: **Source Available Android budget tracker. Daily limits, split receipts and local spending reports. PolyForm Noncommercial 1.0.0.**
2. Confirm the permanent application ID (`com.example.quota` is the current ID), increment `versionCode` and `versionName`, and commit the reviewed release. A new ID or signing key prevents an in-place update from a debug install. Back up test data before uninstalling. Run the Android checks in [CI](.github/workflows/android.yml).
3. Use the existing signing identity (certificate SHA-256 `47c3499aab51e13bb5868d0caa511eeef6caa213db532d602c729a84e5b667c4`, first used in 0.0.2). Generate a **signed release APK** in Android Studio (Build → Generate Signed Bundle / APK). Store the signing key and backup outside the repository. Never publish the unsigned output of `assembleRelease` or a debug APK. Keep the same signing identity for subsequent releases.
4. Copy the signed file to `Quota.apk`, verify the certificate against your release key, install on a test device, then create a draft from a reviewed tag:

```sh
apksigner verify --verbose --print-certs Quota.apk
sha256sum Quota.apk > Quota.apk.sha256
gh release create "$TAG" Quota.apk Quota.apk.sha256 --repo spgsroot/Quota --verify-tag --draft --generate-notes
```

5. Review the draft, publish as the latest stable release when ready, then test the [direct APK](https://github.com/spgsroot/Quota/releases/latest/download/Quota.apk) signed out. Keep the case-sensitive asset name `Quota.apk` for every release. The website ignores debug, unsigned and pre-release builds. The source and release are not public until repository access is changed separately.
