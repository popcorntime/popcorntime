# Releasing to Google Play

M4 ships the app to the Google Play internal testing track, then through the Android TV review. The release workflow builds and uploads the bundle; the steps below are the one-time setup and the checks before each release.

## Before the First Public Build

These are the plan's gate for public testing. Internal testing can start without them by using the WebView login.

- [ ] Hydra lists `device_authorization_endpoint` in its discovery document
- [ ] The accounts app has a device verification page
- [ ] A public TV client is registered with grant types `device_code`, `authorization_code`, and `refresh_token`, auth method `none`, and redirect URI `http://127.0.0.1:8085/callback`
- [ ] The TV client ID is saved as the `ANDROID_TV_CLIENT_ID` repository secret

## One-Time Setup

1. Create the app in the Play Console with package name `app.popcorntime.tv`.
2. Turn on Play App Signing and create an upload key:

    ```bash
    keytool -genkeypair -keystore upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
    ```

3. Add the repository secrets the workflow reads:

    | Secret | Value |
    |---|---|
    | `ANDROID_UPLOAD_KEYSTORE_BASE64` | `base64 -w0 upload.jks` |
    | `ANDROID_UPLOAD_KEYSTORE_PASSWORD` | Keystore password |
    | `ANDROID_UPLOAD_KEY_ALIAS` | `upload` |
    | `ANDROID_UPLOAD_KEY_PASSWORD` | Key password |
    | `ANDROID_TV_CLIENT_ID` | TV client ID from Hydra |
    | `POSTHOG_KEY` | Optional. Desktop's PostHog project key (`VITE_PUBLIC_POSTHOG_KEY`). Without it, the app has no analytics and hides the setting |
    | `PLAY_SERVICE_ACCOUNT_JSON` | Optional. A service account with release access to the app; without it, download the bundle from the run and upload it by hand |

4. Upload the first bundle by hand. Google Play only accepts API uploads after an app has one release.
5. In **Advanced settings > Form factors**, add Android TV and opt in to its review.
6. Add testers to the internal testing track.

## Store Listing for TV

| Asset | Size | Status |
|---|---|---|
| TV banner (store) | 1280 x 720 PNG | Needed |
| TV screenshots | 1920 x 1080, at least 1 | Needed |
| In-app banner (`res/drawable/banner.xml`) | 320 x 180 dp | Placeholder; replace with final art |
| Privacy policy URL | | Needed |
| Data safety form | | Needed: account sign-in, tokens stored on device, optional reactions and favorites |
| Content rating | | Needed |

## Android TV Review Checks

Google reviews TV apps separately from phone apps. The build covers these:

- Leanback launcher entry and `android:banner` on the main activity
- `android.software.leanback` and `android.hardware.touchscreen` declared as not required
- Every screen works with the D-pad, Select, and Back
- No touch-only features

Check by hand on a TV before each release:

- [ ] Sign in with the login page, then with a code if device code login is on
- [ ] Home rows load and the hero follows focus
- [ ] Search by typing and by voice, and scroll past the first page
- [ ] Details opens a provider link and a trailer, and saves a like
- [ ] Settings changes country and language, and the interface switches language
- [ ] First run shows the welcome, the manifesto with sound and captions, and the timeline
- [ ] A new account goes through preferences, providers, favorites, and the terms
- [ ] A trailer plays in the app, and a provider opens in its own app
- [ ] Back from Home exits the app

## Each Release

1. Open **Actions > Release Android TV > Run workflow**.
2. Pick the track, set the version name, and leave `allow_dev_client` off unless the build is for internal testing only.
3. The run attaches the signed `.aab` and R8 `mapping.txt`, and uploads to the track when `PLAY_SERVICE_ACCOUNT_JSON` is set.

The version code is the workflow run number, so every run gets a higher one.
