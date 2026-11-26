# Hosting EduNova+

The backend and its database go on **Render**, the web app on **Vercel**. The mobile app
needs no hosting: it already points at the Render address.

```
phone / browser ──► Vercel (web app) ──► Render: studyplatform-api ──► Render: PostgreSQL
phone (APK) ───────────────────────────► Render: studyplatform-api
```

About 30 minutes, most of it waiting for the first build.

---

## 1. Push the code

The backend on GitHub (`main`) is 14 commits behind this machine. Render builds from GitHub,
so push first:

```powershell
cd C:\SpringBoot\studyplatform
git push origin phase-0-foundations:main
```

The web app lives in a separate repository (`Thawfik/StudyPlatform_fron`). Push it the same
way (`git push origin HEAD`), or ask Thawfik to give your GitHub account access to it, which
Vercel will need.

## 2. Database (Render)

1. [dashboard.render.com](https://dashboard.render.com) → **New → Postgres**.
2. Name `edunova-db`, region **Frankfurt** (the closest to Lomé), plan **Free**.
3. When it is ready, open **Connections** and copy the **Hostname** (the internal one), **Database**,
   **Username** and **Password** into the three `REPLACE_ME` lines of
   `C:\SpringBoot\studyplatform\.env.render`:

   ```
   SPRING_DATASOURCE_URL=jdbc:postgresql://<Hostname>:5432/<Database>
   SPRING_DATASOURCE_USERNAME=<Username>
   SPRING_DATASOURCE_PASSWORD=<Password>
   ```

> A free Render database is deleted after a limited period (check the expiry date on its
> page). If the defence falls after it, upgrade the database or create a new one before.

## 3. Backend (Render)

1. **New → Web Service** → connect the `D4Ron/StudyPlatform` repository.
2. Settings:

   | Field | Value |
   |---|---|
   | Name | `studyplatform-api` (the APK and the web app use this address) |
   | Branch | `main` |
   | Language | **Docker** (Render finds the `Dockerfile` on its own) |
   | Region | Frankfurt (**the same** as the database) |
   | Instance | Free, or Starter so it never sleeps (see step 6) |

3. **Environment → Add from .env** → paste the whole `.env.render` file.
4. **Advanced → Health Check Path:** `/api/auth/providers`
5. **Create Web Service.** The first build takes about 10 minutes.

**Check:** open `https://studyplatform-api.onrender.com/api/auth/providers`.
You should see `{"google":false,"demo":true}`.

*Service already exists?* Open it, check Settings (Docker, branch `main`), paste the env
file (delete the three database lines first if the existing ones work), then
**Manual Deploy → Deploy latest commit**.

## 4. Web app (Vercel)

1. [vercel.com](https://vercel.com) → **Add New → Project** → import the web repository.
2. Leave everything as it is: `vercel.json` in the repository sets the build. **Deploy.**
3. Copy the address Vercel gives you (e.g. `https://edunova.vercel.app`).
4. Back on Render → `studyplatform-api` → **Environment** → add it to `CORS_ORIGINS`,
   separated by a comma, no spaces:

   ```
   CORS_ORIGINS=https://edunova.vercel.app,https://studyplatform-api.onrender.com
   ```

   Saving redeploys the backend. Without this step the web app shows "cannot reach the server".

## 5. Mobile app

Nothing to do: the APK already calls `https://studyplatform-api.onrender.com`.

If you gave the Render service a different name, open the app → **Serveur : …** at the bottom
of the welcome screen → type the full address including `https://` → **Tester et utiliser**.

## 6. Before the defence

- **Wake the server 5 minutes before.** A free Render service goes to sleep after a while
  without traffic and takes about a minute to wake. Open the check address from step 3 once.
  On the Starter plan this never happens.
- **AI:** paste `CLAUDE_API_KEY` in Render's Environment once the key has credit. Without it,
  everything except generation works, and the app explains why generation is unavailable.
- **Backup plan:** if the network at school is unreliable, run everything on the laptop with
  `start-edunova.cmd` and connect the phone to the address it prints.

## When something goes wrong

| What you see | Cause | Fix |
|---|---|---|
| Build fails on Render | Old code on GitHub | Step 1, then Manual Deploy |
| Deploy "failed" with database errors in the log | Wrong database values | Use the **internal** hostname, and the same region for both |
| Check address takes a minute to load, then works | Free service waking up | Normal; see step 6 |
| Web app: "cannot reach the server" | Its address is not in `CORS_ORIGINS` | Step 4.4 |
| Web app: page not found when refreshing a page | `vercel.json` missing from the deployed repo | Push the web repository |
| Phone: "No EduNova server answers" | Wrong address, or no network | Type the full `https://…onrender.com` address |
