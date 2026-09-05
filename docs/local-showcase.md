# Running EduNova+ on one laptop, for a demo

Everything on your machine: Postgres, the API, and the Android app talking to it.
No Render, no domain, no deployment.

Work through these in order. **Steps 1–4 get you a working demo with no keys at all** —
you can register, sign in, browse the seed library, write notes offline, and watch them
sync. Steps 5 and 6 add the two things that need an external account: AI generation and
Google Sign-In.

---

## 1. Postgres

The API needs a database. Docker is easiest, and you already have Docker Desktop.

**First, check whether something already owns port 5432:**

```bash
Get-NetTCPConnection -LocalPort 5432 -State Listen -ErrorAction SilentlyContinue
```

Nothing printed means the port is free. Take path A. Anything printed — a Postgres you
installed once and forgot, most likely — take path B.

> This check is not fussiness. On Windows, `docker run -p 5432:5432` **succeeds** even
> when a native Postgres already holds the port, and the container is then quietly
> unreachable: the app connects to the *other* server, finds a schema it does not
> recognise, and dies with a Flyway error that says nothing about ports. This laptop hit
> exactly that. Ten seconds of checking beats twenty minutes of confusion.

### Path A — port 5432 free

```bash
docker run --name edunova-db -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=studyplatform -p 5432:5432 -d postgres:16
```

That matches the defaults in `application.properties`, so nothing needs configuring.

### Path B — port 5432 taken

Put the container on a port nobody wants, and tell the API where it went:

```bash
docker run --name edunova-db -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=studyplatform -p 55432:5432 -d postgres:16
```

```bash
setx SPRING_DATASOURCE_URL "jdbc:postgresql://localhost:55432/studyplatform"
```

Then open a **new** terminal — `setx` does not affect the one you ran it in.

### Either path

The container survives a reboot. Start it again with:

```bash
docker start edunova-db
```

**Check it:** `docker ps` should list `edunova-db` as `Up`. The real confirmation comes
in step 2, where the log names the server it actually reached.

---

## 2. Start the API

Build the modules once:

```bash
cd C:\SpringBoot\studyplatform
mvnw.cmd -DskipTests install
```

Then start the API. Repeat only this second command afterwards — rebuild only when you
change backend code:

```bash
mvnw.cmd -pl app spring-boot:run
```

> Not `-pl app -am spring-boot:run`. `-am` puts every module in the reactor and runs the
> goal on all of them, so the parent POM tries to boot first and fails with
> `NoClassDefFoundError: SpringApplication`. Build with `install`, run with `-pl app`.

First start runs the Flyway migrations and loads the seed library, so it takes a
minute. Watch for:

```
Database: jdbc:postgresql://localhost:5432/studyplatform (PostgreSQL 16.15)
Successfully applied 10 migrations to schema "public", now at version v10
Started StudyPlatformApplication in 5.154 seconds
Seed library: 3 course(s) created, 0 refreshed
```

**Read that first line.** It names the database the API actually reached, port and
version included. If it reports a version you did not start — `PostgreSQL 17.x` when you
launched a `postgres:16` container — you are talking to a different server, and step 1
path B is the fix.

**Check it:** open <http://localhost:8080/api/public/courses> in a browser. You should
see a JSON array of three courses, each carrying a `sourceName`. If you get an empty
array `[]`, the seeder did not run — look further up the log for the reason.

Swagger is at <http://localhost:8080/swagger-ui.html> and is genuinely useful during a
demo for showing the API behind a screen.

### What works with no keys at all

| Works now | Needs a key |
|---|---|
| Register, verify, sign in | AI guides, quizzes, explanations (step 5) |
| Guest mode + seed library (3 courses) | Google Sign-In (step 6) |
| Notes, topics, study sessions | Google Drive import (step 6) |
| Offline editing and sync | |
| XP, badges, groups, tournaments | |

> **If the demo needs to show a quiz, you need step 5.** A fresh database holds the three
> seed courses and nothing else — no guides, no quizzes, because those are generated
> rather than shipped. Everything above works without a key; anything that produces new
> study material does not exist until something generates it.

### The OTP, without email

Registration emails a 6-digit code. With no SMTP configured the app **logs the code
instead of sending it** — which is exactly what you want for a demo. On startup you will
see:

```
Email delivery: LOGGING ONLY — set spring.mail.host to send real email.
```

Then, after registering, the code appears in the API console inside a boxed warning:

```
┌─ EMAIL NOT SENT — no SMTP configured (spring.mail.host is unset) ─
│ To:      you@example.com
│ Subject: ...
│ ... your 6-digit code ...
└──────────────────────────────────────────────────────────────────
```

Type that code into the app. No mail server needed.

The box may draw as `?` characters in a default PowerShell window — that is the console
codepage, not a fault. The code itself is digits and reads fine. `chcp 65001` before
starting the API fixes the accented French text too.

It is logged at **warn** level deliberately: if this ever appears in a deployed
environment, verification codes are going to a log file instead of to users, and that
has to be impossible to miss.

---

## 3. Point the app at your laptop

The app defaults to the deployed server. Tell it to use yours instead.

Create or edit `C:\Users\Ron4e\AndroidStudioProjects\StudyPlatform\local.properties` and
add **one** of these:

```properties
# Android emulator on this laptop
api.baseUrl=http://10.0.2.2:8080
```

```properties
# A physical phone on the same Wi-Fi — use YOUR laptop's address
api.baseUrl=http://192.168.1.42:8080
```

> **`localhost` will not work.** On a phone or emulator, `localhost` means *the phone*.
> The emulator reaches the host machine at the special address `10.0.2.2`. A physical
> device needs the laptop's actual Wi-Fi address.

Find your laptop's address:

```bash
ipconfig
```

Take the **IPv4 Address** under your Wi-Fi adapter — something like `192.168.1.42`.

`local.properties` is git-ignored, so this never gets committed.

### Two things that bite here

**Windows Firewall** will silently block a phone from reaching port 8080. Allow it once:

```bash
netsh advfirewall firewall add rule name="EduNova API" dir=in action=allow protocol=TCP localport=8080
```

**Plain HTTP** is refused by Android 9+. Already handled — `src/debug/` carries a network
security config that permits it for debug builds only, so it can never reach a release.

---

## 4. Run the app

```bash
cd C:\Users\Ron4e\AndroidStudioProjects\StudyPlatform
gradlew.bat :androidApp:installDebug
```

Or press Run in Android Studio.

**Check it:** logcat carries one line at startup — `API base URL: http://10.0.2.2:8080`.
That line is printed *only* when the setting was picked up, so no such line means
`local.properties` was not read and the app is still pointed at the deployed server. Sync
Gradle and rebuild.

**A good demo path with zero keys:**
1. "Browse the library without an account" → the seed catalogue, in French, with sources
   attributed.
2. Open a course, then turn on airplane mode and open it again — it is still there, with
   the offline banner.
3. Register → read the code from the API console → you are in.
4. Write a note in airplane mode. It saves instantly and shows "Saved on this device".
5. Turn Wi-Fi back on, wait or press Sync in Settings, and the mark disappears.

---

## 5. AI generation — Claude API key

**Needed for:** study guides, quizzes, explanations, recommendations, document
summaries. Everything else works without it.

**Cost:** pay-as-you-go, no subscription. A demo generating a dozen guides costs a few
cents. There is a free trial credit on a new account.

### Steps

1. Go to <https://console.anthropic.com/>.
2. Sign up or sign in.
3. **Billing → add a payment method.** Without this, API calls are refused even though
   the key exists — this is the step people miss.
4. **API keys → Create key.** Name it `edunova-local`.
5. Copy it immediately — it is shown **once**. It starts with `sk-ant-`.

### Where it goes

Stop the API, then start it with the key in the environment:

```bash
set CLAUDE_API_KEY=sk-ant-your-key-here
mvnw.cmd -pl app -am spring-boot:run
```

To avoid retyping it every time, set it permanently for your user:

```bash
setx CLAUDE_API_KEY "sk-ant-your-key-here"
```

Then open a **new** terminal — `setx` does not affect the one you ran it in.

**Check it:** on startup the log says `AI providers configured: [claude]`. Generate a
guide in the app; it should complete in 15–30 seconds.

> **Never put this key in `application.properties`.** That file is committed. It reads
> `${CLAUDE_API_KEY:}` precisely so the key lives in the environment instead.

### Optional: Gemini as a fallback

Not needed. If you want it, get a key at <https://aistudio.google.com/apikey> (free tier
available) and set `GEMINI_API_KEY`. The router tries Claude first and falls back
automatically.

### Spend guard

Already on: 60 generations per account per rolling 24 hours. For a demo you may want it
out of the way:

```bash
set AI_DAILY_LIMIT=0
```

---

## 6. Google Sign-In — OAuth client IDs

**Needed for:** the "Continue with Google" button and Drive import. **Skip this entirely
if you are demoing email sign-in** — the button hides itself when unconfigured, so
nothing looks broken.

**Cost:** free.

### 6a. Create the Cloud project

1. <https://console.cloud.google.com/> → project dropdown → **New Project**.
2. Name it `EduNova`. Create, then make sure the top bar shows `EduNova` selected —
   creating credentials in the wrong project is the usual mistake.

### 6b. Consent screen

**APIs & Services → OAuth consent screen**

1. **User type: External.** (Internal needs Google Workspace.)
2. App name `EduNova+`, your email as support and developer contact.
3. Skip the logo — uploading one triggers brand verification and adds days.
4. **Scopes:** add `openid`, `.../auth/userinfo.email`, `.../auth/userinfo.profile`.
   Nothing else is needed for sign-in.
5. **Test users:** add your own Google address. While the app is in Testing only listed
   addresses can sign in — which is fine, and correct, for a demo.

### 6c. Web client — the one the backend verifies against

**APIs & Services → Credentials → Create credentials → OAuth client ID**

- Type: **Web application**
- Name: `EduNova Web`
- Authorised redirect URIs: `http://localhost:8080/api/drive/callback`

Copy the **Client ID** (ends `.apps.googleusercontent.com`) and the **Client secret**.

### 6d. Android client — ties the app to your signing key

**Create credentials → OAuth client ID** again:

- Type: **Android**
- Name: `EduNova Android`
- Package name: `tg.edunova.app`  ← must match exactly; it was renamed off `com.example`
- SHA-1: run this and copy the line labelled `SHA1:`

```bash
keytool -list -v -keystore "%USERPROFILE%\.android\debug.keystore" -alias androiddebugkey -storepass android -keypass android
```

Copy the **Client ID**. Android clients have no secret — that is correct, not an
oversight: a secret inside an APK is not a secret.

### Where they go

**Backend** — three environment variables:

```bash
setx GOOGLE_CLIENT_ID "your-web-client-id.apps.googleusercontent.com"
setx GOOGLE_CLIENT_SECRET "your-web-client-secret"
setx GOOGLE_ANDROID_CLIENT_ID "your-android-client-id.apps.googleusercontent.com"
```

**App** — in `local.properties`:

```properties
google.webClientId=your-web-client-id.apps.googleusercontent.com
```

> **The WEB client id, not the Android one.** This is the single most common mistake
> here, and it fails with `ApiException: 10`, which tells you nothing. The Android client
> id goes to the *backend* so it will accept tokens from the app; the *app* asks Google
> for a token addressed to the web client.

**Check it:** <http://localhost:8080/api/auth/providers> returns `{"google":true}`, and
the button appears in the app. It stays hidden unless both ends are configured — a
button that fails after someone has picked their account is worse than no button.

---

## Key summary

| Key | Needed for | Where | Cost |
|---|---|---|---|
| *(none)* | Guest mode, auth, notes, offline sync, seed library | — | — |
| `CLAUDE_API_KEY` | Guides, quizzes, explanations | env var | pay-per-use, cents |
| `GOOGLE_CLIENT_ID` + `_SECRET` | Google Sign-In, Drive | env var | free |
| `GOOGLE_ANDROID_CLIENT_ID` | Backend accepting app tokens | env var | free |
| `google.webClientId` | The app requesting a token | `local.properties` | free |
| `GEMINI_API_KEY` | Optional AI fallback | env var | free tier |

`JWT_SECRET` and `MAIL_*` need nothing locally. Unset mail is what puts the OTP in your
console. Unset `JWT_SECRET` makes the API generate a random signing key on first start
and keep it in `.edunova-dev-jwt-key` (git-ignored), so restarting does not sign you out.
You will see this on every start, which is correct — it must be impossible to miss in a
deployed environment:

```
JWT_SECRET is not set — signing with a machine-local development key
```

Delete that file to invalidate every token at once.

---

## When something does not work

| Symptom | Cause |
|---|---|
| `NoClassDefFoundError: SpringApplication` on startup | You used `-am`. Run `mvnw.cmd -pl app spring-boot:run` after an `install`. |
| Flyway: `Found non-empty schema(s) "public" but no schema history table` | You are connected to a different Postgres than the container — check the version on the `Database: jdbc:...` line and use step 1 path B. |
| App shows "Could not connect" | Wrong `api.baseUrl` — `localhost` means the phone. Use `10.0.2.2` on an emulator. |
| Log says `onrender.com` | `local.properties` not picked up. Sync Gradle, rebuild. |
| Physical phone times out | Windows Firewall. Run the `netsh` rule above. |
| `CLEARTEXT communication not permitted` | You are running a **release** build. Use debug. |
| Registration never arrives | Correct — it is in the API console, not your inbox. |
| Guide generation fails immediately | No `CLAUDE_API_KEY`, or billing not set up on the Anthropic account. |
| Google button missing | Expected without step 6. Check `/api/auth/providers`. |
| `ApiException: 10` | Android client id used where the web one belongs, or the SHA-1 does not match. |
| API will not start, mentions Flyway | Database is stale. `docker rm -f edunova-db` and redo step 1 — nothing in it matters yet. |
| `POST /api/auth/register` returns "Account type is required" | Registration needs `accountType` (`STUDENT` or `TEACHER`). The app sends it; a hand-written curl call often does not. |
| `GET /api/public/courses/{id}` returns 404 | That route takes the **slug**, not the id — `/api/public/courses/algebre-de-base`. |
