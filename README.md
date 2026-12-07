FlagBoot

Roblox FastFlags bootstrapper for Android. Kotlin, Java, Jetpack Compose, Material 3, Shizuku.

Build: push to GitHub, run the Build APK workflow, download FlagBoot-apk from Artifacts.

Updates: the workflow passes the repository name to the app. Push a tag like v1.0.1 to publish a release with the APK.
Release notes in two languages: put "## English" and "## Русский" sections in the release body.

Signing: without secrets the shared key in keystore/shared.jks is used, so updates keep the same signature.
Own key: set KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD repository secrets.

Flags are written to /data/local/tmp/ClientAppSettings.json through the Shizuku shell. With root Shizuku the file is also copied into the app data folder.
