# What only you can do

Everything on this list needs an account, a card, or a decision that is yours to make.
None of it can be done from the codebase. Ordered by what unblocks the most.

Nothing here is required to run the app locally — that already works, and
`local-showcase.md` covers it. This is the list for making the remaining features real.

---

## 1. Anthropic credits — unblocks guides, quizzes, explanations

**Why:** the key you have is valid but the account has no credits, so every generation
call fails. This is the single biggest gap: without it a fresh install has three seed
courses and nothing else, because guides and quizzes are generated rather than shipped.

1. <https://console.anthropic.com/settings/billing>
2. Add a payment method, then buy credits. $5 is far more than a demo needs — a study
   guide is a fraction of a cent.
3. Check it worked: **Usage** should show a non-zero balance.

> **Rotate the key first.** The one you pasted into our chat is in this session's
> transcript on disk. Revoke it at <https://console.anthropic.com/settings/keys>, create
> a replacement, and set that one instead.

```bash
setx CLAUDE_API_KEY "sk-ant-your-new-key"
```

Then open a **new** terminal. On startup the log says `AI providers configured: [claude]`.

**Time:** 5 minutes.

---

## 2. Google Cloud OAuth clients — unblocks Sign-In and Drive

### What these actually are

An **OAuth client ID** is how Google knows *which application* is asking a user to sign
in. It is not a secret and not an API key — it is an identifier, and it is visible in the
page source of every web app that uses Google Sign-In.

You need more than one because Google issues a different kind of client per platform, and
**an ID token carries the ID of the client that requested it**. The backend checks that
value. If the app asks with one client and the server expects another, the token is
refused — which is why all of these have to be registered and configured together.

| Client | Who uses it | Has a secret? |
|---|---|---|
| **Web** | The Angular app, *and* the backend verifying tokens | Yes — the Drive flow needs it |
| **Android** | Ties the APK to your signing key so nothing can impersonate it | No, correctly |
| **iOS** | Phase 10 only — skip for now | No |

The Android client has no secret because a secret shipped inside an APK is not a secret.
The app proves who it is with its package name and signing fingerprint instead.

### Do this

Full walkthrough with every field: **`docs/google-credentials.md`**. The short version:

1. Create a project at <https://console.cloud.google.com/> named `EduNova`.
2. **APIs & Services → Library** → enable **Google Drive API**.
3. **OAuth consent screen** → External → app name `EduNova+` → add scopes `openid`,
   `userinfo.email`, `userinfo.profile`, and **`drive.file`**.

   > Choose `drive.file`, not `drive.readonly`. `drive.readonly` is a *restricted* scope
   > and needs a paid third-party security assessment before it can serve more than 100
   > users. `drive.file` only sees files the student explicitly picks, needs no
   > assessment, and is the right first release.

4. Add your own email under **Test users** — until the app is published only listed
   addresses can sign in, up to 100.
5. **Credentials → Create credentials → OAuth client ID**, twice:
   - **Web application** — JavaScript origin `http://localhost:4200`, redirect URI
     `http://localhost:8080/api/drive/callback`. Keep the ID **and** the secret.
   - **Android** — package name **`tg.edunova.app`**, plus your debug SHA-1 from:

     ```bash
     keytool -list -v -keystore "%USERPROFILE%\.android\debug.keystore" -alias androiddebugkey -storepass android -keypass android
     ```

     Copy the line labelled `SHA1:`.

### Then give me

Paste these into your local environment — the client IDs are not secret, the client
secret is:

```bash
setx GOOGLE_CLIENT_ID "....apps.googleusercontent.com"
setx GOOGLE_CLIENT_SECRET "GOCSPX-..."
setx GOOGLE_ANDROID_CLIENT_ID "....apps.googleusercontent.com"
```

And in `androidApp/local.properties` (git-ignored), add the **web** client ID:

```
google.webClientId=<the WEB client id, not the Android one>
```

> The web ID there is not a mistake. `requestIdToken()` takes the web client ID even on
> Android; passing the Android one produces `ApiException: 10`, which says nothing about
> the cause and has cost people entire afternoons.

**Time:** ~40 minutes, mostly the consent screen form.

---

## 3. Firebase — only if you want push notifications

**Supabase cannot replace this.** See the note below.

1. <https://console.firebase.google.com/> → **Add project** → pick the *existing*
   `EduNova` Google Cloud project rather than making a second one, so both live together.
2. **Add app → Android**, package name `tg.edunova.app`.
3. Download **`google-services.json`** and put it at `androidApp/google-services.json`.
4. **Project settings → Service accounts → Generate new private key.** This downloads a
   JSON file the *backend* uses to send pushes.

   > That file is a real credential — anyone holding it can send notifications to every
   > one of your users. Do not commit it, do not paste it into chat. Tell me the path and
   > I will wire it in by reference.

**Time:** ~15 minutes.

---

## 4. Render environment variables — when you deploy

Render dashboard → your service → **Environment**:

| Variable | Value |
|---|---|
| `JWT_SECRET` | At least 32 bytes. **Check the existing one** — a shorter one now fails startup rather than being accepted. `openssl rand -base64 48` |
| `CLAUDE_API_KEY` | Your new Anthropic key |
| `GOOGLE_CLIENT_ID` | Web client ID |
| `GOOGLE_CLIENT_SECRET` | Web client secret |
| `GOOGLE_ANDROID_CLIENT_ID` | Android client ID |
| `GOOGLE_REDIRECT_URI` | `https://studyplatform-api.onrender.com/api/drive/callback` |
| `DEMO_MODE` | **Leave unset.** It hands a session to anyone who asks. |

Also add the production origins to the Google **Web** client: your web domain under
JavaScript origins, and the Render callback URL under redirect URIs. A mismatch there is
`redirect_uri_mismatch`, and it must match character for character including any trailing
slash.

---

## On Supabase

Reasonable question, and the answer differs by piece.

**For push notifications: no, it cannot replace Firebase.** On Android, push delivery is
an operating-system transport, and on Google Play devices that transport *is* Firebase
Cloud Messaging. Supabase has no push product of its own; their own guidance is to call
FCM from an Edge Function. Swapping in Supabase would add a hop and still end at FCM.

**For the database: it could, but it would not buy much.** Supabase is hosted Postgres
with extras. You already have Postgres on Render, with Flyway migrations and a schema
that `ddl-auto=validate` checks on every boot. Moving would mean a new connection string
and a data migration, in exchange for a nicer dashboard.

**For auth, storage and realtime: it would be a step backwards here.** Those are
Supabase's strong parts, but this platform already has its own JWT issuing and refresh,
its own STOMP WebSocket for chat and notifications, and an S3 abstraction for documents —
all working, all tested. Replacing them means rewriting the mobile and web auth layers to
hold a Supabase session instead of ours, and losing the demo-mode gate, the OTP flow and
the Google linking logic in the process.

Supabase is a good fit for a project that has not yet built a backend. This one has.

---

## The order I would do it in

1. **Anthropic credits** — five minutes, and it is what makes the app look finished.
2. **Google OAuth** — the long one, and it unblocks two features at once.
3. **Firebase** — only when push is actually wanted.
4. **Render** — when you next deploy.

Tell me when 1 and 2 are done and I will wire up and verify the Google flow end to end.
