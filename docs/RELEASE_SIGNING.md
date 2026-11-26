# Build and release signing

Use JDK 21, the Android SDK (platform 36.1 and build tools 36.0.0), and an SDK location configured in Android Studio, `ANDROID_HOME`, or local `local.properties`. From the project root run `./gradlew assembleDebug` and `./gradlew testDebugUnitTest`. Debug uses the Android Gradle Plugin’s standard user-local debug keystore; it is not suitable for publishing.

## Create and protect a release key

For a new app, create a private keystore outside this repository, choosing your own secure location and alias:

```sh
keytool -genkeypair -v -keystore /secure/location/smarttask-upload.jks -alias smarttask-upload -keyalg RSA -keysize 3072 -validity 10000
```

Enter passwords interactively; do not commit the keystore, passwords, or local properties. Securely back up the keystore, alias and passwords separately, and restrict access. Losing a signing key can prevent updates; plan recovery before publishing.

Supply all four values as environment variables or Gradle properties (for example in a protected user-level `~/.gradle/gradle.properties`, not the repository):

- `SMARTTASK_RELEASE_STORE_FILE` — keystore path (absolute recommended; relative paths resolve from the project root)
- `SMARTTASK_RELEASE_STORE_PASSWORD` — keystore password
- `SMARTTASK_RELEASE_KEY_ALIAS` — alias
- `SMARTTASK_RELEASE_KEY_PASSWORD` — key password

Run `./gradlew assembleRelease` for an APK or `./gradlew bundleRelease` for an AAB. With no credentials the release artifact is unsigned; partial credentials cause configuration to fail. Verify signatures with Android SDK `apksigner verify --verbose --print-certs` for an APK, or `jarsigner -verify -verbose -certs` for an AAB. Never distribute an unsigned artifact as signed. Configuration caching is disabled by default here; if you enable it, protect the local Gradle cache because it may contain signing values.

For direct distribution, updates require the same application ID and a compatible signing identity. Keep the signing key and credentials safe. An installation with a different application ID is a separate app; transfer data using the app’s export/import backup. GitHub source publication and academic demonstrations do not require a release-signed APK.
