# Popcorn Time for Android TV

Native Kotlin app built with Compose for TV. It calls the same GraphQL API and Hydra auth server as the desktop app, and Apollo reads the shared schema straight from `crates/popcorntime-graphql-client/gql/schema.graphql`.

## Requirements

- JDK 17
- Android SDK with platform 35 (Android Studio installs it)

Open this folder (`apps/android-tv`), not the repo root, in Android Studio. It has its own Gradle wrapper and doesn't touch the pnpm or Cargo builds.

## Build and Test

```bash
./gradlew lint testDebugUnitTest assembleDebug
```

Install on a TV or emulator with `adb install app/build/outputs/apk/debug/app-debug.apk`. Debug builds install as `app.popcorntime.tv.debug` beside a release build.

## Sign-In

| Path | Status | Needs |
|---|---|---|
| In-app login page (Authorization Code with PKCE in a WebView) | Works today | Nothing. Uses the desktop dev client and its registered `http://127.0.0.1:8085/callback` redirect, caught by the WebView |
| Device code with QR (RFC 8628) | Behind a flag | Hydra device grant, a verification page in the accounts app, and a TV client |

Turn on device code login for a local build:

```bash
./gradlew assembleDebug -Ppopcorntime.deviceCodeLogin=true
```

The login screen only shows the code when the flag is on and Hydra discovery lists `device_authorization_endpoint`. Otherwise it falls back to the login page.

Google sign-in doesn't work inside a WebView, so the fallback path needs an email and password.

## Release Builds

Release builds read these Gradle properties from `~/.gradle/gradle.properties` or `-P` flags. Never commit them.

| Property | Purpose |
|---|---|
| `popcorntime.tvClientId` | TV client ID registered in Hydra |
| `popcorntime.signing.storeFile` | Path to the upload keystore |
| `popcorntime.signing.storePassword` | Keystore password |
| `popcorntime.signing.keyAlias` | Key alias |
| `popcorntime.signing.keyPassword` | Key password |

## Layout

| Package | What it holds |
|---|---|
| `auth` | Hydra client, device code flow, PKCE, Keystore token store, refresh |
| `data` | Apollo repositories and image URLs |
| `ui` | Compose for TV screens and ViewModels |
| `AppContainer` | Manual dependency wiring |
