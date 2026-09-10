# Getting the Google credentials (Phase 8)

Everything Google in EduNova+ — Sign-In on web and mobile, and the Drive import that
already exists in the backend — comes out of **one** Google Cloud project. You create the
project once, then create one *client* per platform inside it. The Drive import needs a
client secret; the two Sign-In clients do not.

You need a Google account. There is no cost: Sign-In and the Drive API are free at any
volume this project will see, and no billing account is required for either.

Total time, first run through: about 40 minutes, most of it waiting on the consent screen
form.

---

## 1. Create the project

1. Go to <https://console.cloud.google.com/>.
2. Click the project dropdown in the top bar → **New Project**.
3. Name it `EduNova` (the name is only ever shown to you). Leave the organisation as-is.
4. **Create**, then make sure the project selector at the top now says `EduNova` — every
   step below happens inside the selected project, and creating credentials in the wrong
   project is the most common way this goes wrong.

## 2. Turn on the APIs you actually use

**APIs & Services → Library**, then enable these two:

| API | Why |
|---|---|
| **Google Drive API** | `GoogleDriveController` — listing and importing a student's files |
| **Google Picker API** | Only if you later add the file-picker UI. Skip for now. |

Sign-In does **not** need an API enabled — it is part of the OAuth consent screen, not a
separate service. Don't enable anything else; every extra API is another scope you may
have to justify at verification.

## 3. Configure the OAuth consent screen

**APIs & Services → OAuth consent screen**.

1. **User type: External.** "Internal" is only available with Google Workspace, and would
   limit sign-in to one organisation's accounts.
2. App information:
   - **App name** — `EduNova+`. This is what students see on the permission dialog, so
     use the real product name.
   - **User support email** — your address.
   - **App logo** — optional now. Uploading one triggers brand verification, which adds
     days. Leave it empty until you are ready to publish.
   - **Application home page / privacy policy / terms** — required only when you submit
     for verification. You can leave them blank while testing.
3. **Scopes** — add exactly these:

   | Scope | What it is for | Sensitivity |
   |---|---|---|
   | `openid` | The user's Google account identity | Non-sensitive |
   | `.../auth/userinfo.email` | Their email address | Non-sensitive |
   | `.../auth/userinfo.profile` | Their name and picture | Non-sensitive |
   | `.../auth/drive.readonly` | Reading files to import | **Restricted** |

   The first three need no review. `drive.readonly` is a *restricted* scope: Google
   requires a security assessment before an app using it can serve more than 100 users.

   **If you want to postpone that**, use `.../auth/drive.file` instead — it grants access
   only to files the user explicitly picks through Google's own picker, is merely
   "sensitive" rather than "restricted", and needs no security assessment. It changes how
   the import flow works (the user chooses files in Google's dialog rather than browsing a
   list in EduNova+), so it is a product decision, not just a config one. For a first
   release, `drive.file` is the pragmatic choice.

4. **Test users** — while the app is in "Testing", only addresses listed here can sign in,
   up to 100 of them. Add your own address and anyone helping you test. This is fine for
   development; you do not need to publish the app to build and demo the feature.

## 4. Create the three clients

**APIs & Services → Credentials → Create credentials → OAuth client ID.**

### 4a. Web application — used by the backend and the Angular app

- **Application type**: Web application
- **Name**: `EduNova Web`
- **Authorised JavaScript origins** — where the Angular app is served from:
  ```
  http://localhost:4200
  https://<your-production-web-domain>
  ```
- **Authorised redirect URIs** — where Google sends the user back after they consent.
  These must match `app.google.redirect-uri` **character for character**, trailing slash
  included; a mismatch is the `redirect_uri_mismatch` error, and it is by far the most
  common failure:
  ```
  http://localhost:8080/api/drive/callback
  https://studyplatform-api.onrender.com/api/drive/callback
  ```

Creating it gives you a **Client ID** and a **Client secret**. Both go to the backend.

### 4b. Android — used by the Compose app

- **Application type**: Android
- **Name**: `EduNova Android`
- **Package name**: `tg.edunova.app`

  > This must match `applicationId` in `androidApp/build.gradle.kts` exactly. It was
  > `com.example.studyplatform` when this document was first written and has since been
  > renamed — `com.example.*` is Google's reserved example namespace, the Play Store
  > rejects it, and `applicationId` is permanent once an app is listed. Registering the
  > old name here produces a client that can never authenticate the app.

- **SHA-1 certificate fingerprint** — Google ties the client to your signing key so that
  another app cannot impersonate yours. Get the debug one with:

  ```bash
  keytool -list -v -keystore "%USERPROFILE%\.android\debug.keystore" -alias androiddebugkey -storepass android -keypass android
  ```

  Copy the line labelled `SHA1:`.

  You will need a **second** Android client later for the release key — the debug
  fingerprint is not the one Play signs with. If you use Play App Signing, take that SHA-1
  from **Play Console → your app → Setup → App integrity**, not from your local keystore.

Android clients have **no secret**. That is correct and not a misconfiguration: a secret
shipped inside an APK is not a secret. The app proves its identity with the package name
and fingerprint instead.

### 4c. iOS — only when you get to Phase 10

Same idea, with the bundle identifier in place of the package name. Skip it for now.

---

## 5. Where each value goes

### Backend — Render environment variables

Render dashboard → your service → **Environment** → add:

| Variable | Value |
|---|---|
| `GOOGLE_CLIENT_ID` | the **Web** client ID from 4a |
| `GOOGLE_CLIENT_SECRET` | the **Web** client secret from 4a |
| `GOOGLE_REDIRECT_URI` | `https://studyplatform-api.onrender.com/api/drive/callback` |

These are read by `app.google.*` in `application.properties`. Locally, set the same three
in your run configuration or a `.env` — **never** commit them. `application.properties` is
tracked in git precisely because it contains only `${VAR:default}` references, and a real
secret pasted into it would be published on the next push.

Verifying Google Sign-In tokens on the backend also needs the **Android** client ID, so it
can accept an ID token minted for the mobile app. That is a fourth variable, added when
Sign-In is implemented:

| Variable | Value |
|---|---|
| `GOOGLE_ANDROID_CLIENT_ID` | the Android client ID from 4b |

### Angular web

The web client ID is not a secret — it is visible in the page source of every app that
uses Google Sign-In, by design. It belongs in `environment.ts` alongside the API URL.

### Android app

Also the client ID only, in `local.properties` (which is git-ignored) and surfaced through
`BuildConfig`, rather than hardcoded in a source file. The Android **web** client ID —
that is, the one from 4a — is what `GoogleSignInOptions.requestIdToken()` takes; passing
the Android client ID there is a subtle, well-known mistake that produces a confusing
`ApiException: 10`.

---

## 6. What to check before you say it works

- Sign-in works for an address in the **Test users** list, and is refused for one that is
  not. If both work, you are not testing the flow you think you are.
- The Drive callback returns to the backend rather than to a Google error page — that is
  the redirect URI matching.
- The token the mobile app sends is accepted by the backend. If it is rejected, the
  audience is almost always wrong: check that the app requested an ID token using the
  **web** client ID.

## 7. Before going live

Publishing the app (consent screen → **Publish app**) lifts the 100-user cap. Expect:

- **Non-sensitive scopes only** — publishing is immediate.
- **`drive.file`** (sensitive) — a review, typically days, needing a privacy policy URL,
  a homepage on a domain you have verified in Search Console, and a demo video of the
  consent flow.
- **`drive.readonly`** (restricted) — all of the above plus a third-party security
  assessment, which is expensive and slow.

This is the concrete reason to prefer `drive.file` unless browsing a student's whole Drive
turns out to be something the product genuinely needs.
