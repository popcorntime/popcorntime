# Server Requests for the Android TV App

The accounts server (`accounts.popcorntime.app`, Ory Hydra plus the accounts web app) and the API (`api.popcorntime.app`) are run by the upstream Popcorn Time team. The TV app works today without any of these changes. Each one makes it better, and they're listed in priority order.

## 1. Device Code Login (RFC 8628)

**Why:** typing an email and password with a TV remote is slow, and Google sign-in doesn't work inside an embedded login page. With a device code, the TV shows a short code and a QR code, and the person approves on their phone.

**What the TV app already does:** it reads `device_authorization_endpoint` from `/.well-known/openid-configuration`, requests a code with scopes `openid offline profile`, polls the token endpoint at the server's interval, adds 5 seconds on `slow_down`, and stops on `expired_token` or `access_denied`. It only shows the code screen when discovery lists the endpoint, so nothing breaks before the server is ready.

**Changes needed:**

1. Serve the OpenID discovery document. Today `https://accounts.popcorntime.app/.well-known/openid-configuration` redirects to `https://watch.popcorntime.app/`, so apps can't read it. The TV app falls back to `/oauth2/auth` and `/oauth2/token`, the paths desktop hardcodes, but it can only find the device endpoint through discovery.
2. Run a Hydra release that supports the device authorization grant, and confirm discovery lists `device_authorization_endpoint`.
3. Add a device verification page to the accounts app. Hydra sends the person there with a device challenge, as it does with a login challenge. The page asks for the user code (or takes it from `verification_uri_complete` when the QR code is scanned), signs the person in if needed, and accepts the challenge.
4. Register a public client for the TV app:

    ```bash
    hydra create oauth2-client \
      --name "Popcorn Time Android TV" \
      --grant-type authorization_code,refresh_token,urn:ietf:params:oauth:grant-type:device_code \
      --response-type code \
      --scope openid,offline,profile \
      --token-endpoint-auth-method none \
      --redirect-uri http://127.0.0.1:8085/callback
    ```

    The redirect URI is the one the desktop client uses. The TV app's login page catches it inside the app, so nothing listens on that port.

5. Send the new client ID to the Android TV maintainers. It goes in the `ANDROID_TV_CLIENT_ID` repository secret.

**How to check:** `curl https://accounts.popcorntime.app/.well-known/openid-configuration` lists `device_authorization_endpoint`, and a TV build with `-Ppopcorntime.deviceCodeLogin=true` shows a code that a phone can approve.

## 2. Browse Without an Account

**Why:** the TV app opens to the home rows without an account, because `homeCollection` answers without a token. Search, title details, and the provider list don't:

| Query | Without a token |
|---|---|
| `homeCollection` | Answers |
| `search` | `Unauthorized` |
| `media` | `Unauthorized` |
| `providers` | `Unauthorized` |

**Change requested:** allow `search`, `media`, and `providers` without a token, with the same rate limits as `homeCollection`. Account-only fields, such as `reaction` on `Movie` and `TVShow`, and `favorite` on `Provider`, can return null or false for anonymous calls. Preferences, reactions, and favorites stay account-only.

**What changes in the app:** guests could search and open title details, and only likes and favorites would ask them to sign in. The app change is small; it removes two sign-in prompts.

## 3. Separate Rate Limits per Client

**Why:** until the TV client exists, TV builds share the desktop dev client ID. A separate client lets the server limit, monitor, or revoke TV traffic on its own.

**Change requested:** none beyond request 1. Once the TV client exists, every TV release uses it, and the release workflow refuses to build without it unless a maintainer ticks `allow_dev_client` for an internal test build.
