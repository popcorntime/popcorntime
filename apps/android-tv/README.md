# Popcorn Time for Android TV

Native Kotlin app built with Compose for TV. It calls the same GraphQL API and Hydra auth server as the desktop app, and Apollo reads the shared schema straight from `crates/popcorntime-graphql-client/gql/schema.graphql`.

## Requirements

- JDK 21
- Android SDK with platform 37 (Android Studio installs it)

The build uses Gradle 9.9, the Android Gradle Plugin 9.5 (which compiles Kotlin 2.4 itself), and Apollo 5. It compiles against Android 17 (API 37), which current AndroidX libraries require, and targets Android 16 (API 36), Google Play's current requirement.

Open this folder (`apps/android-tv`), not the repo root, in Android Studio. It has its own Gradle wrapper and doesn't touch the pnpm or Cargo builds.

## Build and Test

```bash
./gradlew lint testDebugUnitTest assembleDebug
```

Install on a TV or emulator with `adb install app/build/outputs/apk/debug/app-debug.apk`. Debug builds install as `app.popcorntime.tv.debug` beside a release build.

## Sign-In

Signing in is optional. The app opens to the home rows for everyone, because the API serves `homeCollection` without a token. Search, title details, likes, and favorite providers need an account, so guests see a sign-in prompt there. A guest's country and language are kept on the TV, and a new account starts with them. [docs/server-requests.md](docs/server-requests.md) asks upstream to open search and details to guests too.

| Path | Status | Needs |
|---|---|---|
| In-app login page (Authorization Code with PKCE in a WebView) | Works today | Nothing. Uses the desktop dev client and its registered `http://127.0.0.1:8085/callback` redirect, caught by the WebView |
| Device code with QR (RFC 8628) | Behind a flag | Hydra device grant, a verification page in the accounts app, and a TV client ([docs/server-requests.md](docs/server-requests.md)) |

Turn on device code login for a local build:

```bash
./gradlew assembleDebug -Ppopcorntime.deviceCodeLogin=true
```

The login screen only shows the code when the flag is on and Hydra discovery lists `device_authorization_endpoint`. Otherwise it falls back to the login page.

Google sign-in doesn't work inside a WebView, so the fallback path needs an email and password.

## Tests

`./gradlew testDebugUnitTest` runs two kinds of tests on the JVM:

- **Logic:** OAuth flows, token refresh, ViewModels, and the generated strings
- **Screens:** Robolectric runs the Compose screens on a simulated 1080p TV with fakes from `screens/FakeGraph.kt`. They check the focused control when each screen opens, D-pad movement, guest mode, settings, and right-to-left layout.

The first run downloads Robolectric's Android image (about 200 MB) into `~/.m2`.

## Strings and Countries

Country, language, genre, and price-type names, plus the settings text, come from the desktop dictionaries in `crates/popcorntime-tauri/dictionaries`. The country list comes from `packages/popcorntime-i18n/locales.ts`. After either changes, regenerate:

```bash
python3 scripts/import_desktop_strings.py
```

This writes `res/values*/strings_desktop.xml` and `i18n/DesktopStrings.kt`. Don't edit those by hand. CI runs the script with `--check` and fails when they're out of date.

TV-only text lives in the `tv` section of `packages/translator/src/en.jsonc`, with a context comment for the translator, and in `crates/popcorntime-tauri/dictionaries/en.json`. To add or change TV text:

1. Edit both English files.
2. Run `pnpm translate` from the repo root to translate it into the other 25 languages, as for desktop text. It needs the translator's Google Cloud and OpenAI keys.
3. Run `python3 scripts/import_desktop_strings.py`.

Until a language is translated, it shows English. Only the app name and plurals, which the dictionary format can't express, stay in `res/values/strings.xml`.

## Release Builds

The **Release Android TV** workflow builds a signed App Bundle and uploads it to a Google Play track. [RELEASE.md](RELEASE.md) has the one-time setup, the store listing, and the checks before each release.

A local release build reads these Gradle properties from `~/.gradle/gradle.properties` or `-P` flags. Never commit them.

| Property | Purpose |
|---|---|
| `popcorntime.tvClientId` | TV client ID registered in Hydra |
| `popcorntime.signing.storeFile` | Path to the upload keystore |
| `popcorntime.signing.storePassword` | Keystore password |
| `popcorntime.signing.keyAlias` | Key alias |
| `popcorntime.signing.keyPassword` | Key password |
| `popcorntime.versionCode` | Version code; CI uses the run number |
| `popcorntime.versionName` | Version name |

## Onboarding and Analytics

The app follows desktop's onboarding. First run shows the welcome screen, the narrated manifesto (desktop's `apps/desktop/public/audios`, read straight from there), and the timeline. A new account then goes through preferences, streaming services, favorites, and the Terms of Service from `popcorntime.app/terms`.

Analytics works like desktop's: PostHog, off until the person turns it on in Settings, with no session recording. It needs `-Ppopcorntime.posthogKey=<key>` at build time; without a key, the setting is hidden.

## Home Screen Channel

On Android TV and Google TV, the app adds a **Popcorn Time** row to the TV's home screen with the top movies and shows, refreshed every 6 hours and after a country change (`channels/`). It works without an account, since the home rows are public. Selecting a program opens its details through `popcorntime://details/{id}`. Liked titles go on the system's Watch Next watchlist.

## App Language

The interface follows the account language set in Settings, as on desktop, through AndroidX per-app languages. On Android 13 and up, the language also shows in the system's app language setting.

## Layout

| Package | What it holds |
|---|---|
| `auth` | Hydra client, device code flow, PKCE, Keystore token store, refresh |
| `data` | Apollo repositories, image URLs, and watch links |
| `i18n` | Generated country list and string lookups |
| `ui` | Compose for TV screens and ViewModels |
| `AppContainer` | Manual dependency wiring |
