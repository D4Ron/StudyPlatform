# EduNova+ — Project Brief for Claude Code

> **Single source of truth.** Read fully before making changes. Rewritten **2026-08-22**
> after a full audit of all three codebases (backend, web, mobile). It describes the
> system **as it actually exists**. Where the previous version disagreed with the code,
> the code won.
>
> **The headline finding: the web frontend is ahead of the backend, not the other way
> around.** It was built against an API contract that was specified but never
> implemented. Roughly 40 endpoints it calls do not exist. Closing that gap is now the
> first phase of work — see §5 and §17.

---

## 0. Decisions on record

Settled 2026-08-22. Do not relitigate.

| Question | Decision |
|---|---|
| Build system for modularization | **Maven multi-module.** Parent POM + child modules. No Gradle migration. |
| Domain naming | **English identifiers.** The French UML names (`Utilisateur`, `GuideEtudeIA`, `Tournoi`…) were never implemented and are abandoned as a code convention. User-facing text stays French. |
| Tournament data model | **Build the full model** — the web already defines the complete contract (§9). Teams, invite tokens, code challenges, and live scoring are all in scope. |
| Web client | **Exists** — `https://github.com/Thawfik/StudyPlatform_fron`, Angular **20** (not 17). Audited; see §4.4 and §14.4. |
| Production data | **Nothing worth preserving.** Schema may be restructured cleanly rather than migrated in place. Prefer a clean, correct schema over backwards compatibility. |

---

## 1. What EduNova+ is

EduNova+ is an **AI-powered collaborative e-learning platform** aimed at students in the
African context (built in Lomé, Togo). A learner uploads course materials (PDF, DOCX,
PPT, notes) and an LLM turns them into structured study aids: **study guides**, **concept
explanations** at adjustable depth, **quizzes**, and **recommendations**, with progress
tracking. On top sit **collaborative** features (study groups, chat, shared notes, a
shared Pomodoro timer, scheduled work sessions) and **gamified competition** (badges, XP,
levels, tournaments).

The constraint that shapes everything: it must stay usable under **poor or intermittent
connectivity**.

### Primary user journeys
- **Solo learner:** upload a document → AI generates a study guide and quizzes → study in
  focused sessions → take quizzes → get recommendations and earn XP/badges.
- **Group learner:** create or join a study group via invite code → share notes, chat,
  run a shared Pomodoro, schedule work sessions.
- **Teacher:** author courses, oversee groups, track per-student progress, spot struggling
  students, create and run tournaments.
- **Competitor:** join a tournament solo or as a team → answer timed questions, including
  **code challenges** → live leaderboard.
- **Unregistered visitor:** browse the landing page and public course catalog with no
  account.

---

## 2. Tech stack (as built)

| Layer | Technology | Status |
|---|---|---|
| Backend | **Spring Boot 3.2.5**, Java 17, **Maven** (single module) | Built, **behind the clients** |
| Database | **PostgreSQL**, Hibernate `ddl-auto=update`, **no migration tool** | Needs Flyway (§6) |
| AI | **Claude API** (`claude-sonnet-4-20250514`), hand-rolled HTTP client | Single-provider |
| Realtime | **STOMP over WebSocket + SockJS** | 3 of 6 required topics exist |
| Web | **Angular 20**, standalone components, SCSS, RxJS | Most complete client |
| Web offline | **IndexedDB** + **Angular Service Worker** (PWA) | Built for guides & notes |
| Mobile | **Kotlin Multiplatform** + Compose Multiplatform, Ktor | **Online-only**, no local store |
| Storage | Local filesystem or **AWS S3** behind `StorageService` | Built |
| Hosting | **Render** (backend + managed PostgreSQL) | `studyplatform-api.onrender.com` |

**Repositories**
- Backend: `https://github.com/D4Ron/StudyPlatform` — local `C:\SpringBoot\studyplatform`
- Web: `https://github.com/Thawfik/StudyPlatform_fron` — **not cloned locally**
- Mobile: local `C:\Users\Ron4e\AndroidStudioProjects\StudyPlatform`

> `README.md` claims Java 21+; `pom.xml` targets Java 17. Reconcile to 17.

### `AiService.java` — the defensive JSON parser (preserve this)
Four levels protecting clients from malformed LLM output:
1. `stripMarkdownFences` → direct parse
2. `repairTruncatedJson` — close unterminated structures
3. `extractLargestJson` — pull the largest valid object out of surrounding prose
4. `buildFallback` — minimal safe object so callers never see a hard failure

**Every LLM call routes through this**, and must continue to after the provider
abstraction lands (§12). Gemini's output shape differs; this parser is the safety net.

---

## 3. Domain model — what actually exists in the backend

All identifiers are **English**. 20 entities, all `UUID` primary keys.

- **Auth / User:** `User`, `GoogleDriveConnection`. Enums: `AccountType` (STUDENT,
  TEACHER), `EducationLevel`, `RegistrationMode`, `ExpertiseLevel`.
  **No OTP entity. No Google Sign-In.**
- **Study core:** `Document`, `StudyGuide`, `Topic`, `ConceptExplanation`,
  `StudySession`, `Recommendation`, `Note`. Enums: `DetailLevel`, `ContentType`.
- **Assessment:** `Quiz`, `QuizAttempt`. Enums: `QuizType`, `Difficulty`, `QuestionType`.
- **Groups:** `StudyGroup`, `GroupMember`, `ChatMessage`, `WorkSession`. Enum: `GroupRole`.
- **Gamification:** `Badge`, `UserBadge`, `XpLog`.
- **Competitions:** `Competition` (questions as a `jsonb` blob), `CompetitionEntry`.

**Missing entirely:** `Course`, `Notification`, `Job`, and the whole tournament model
(`Tournament`, `TournamentParticipant`, `TournamentTeam`, `TournamentQuestion`,
`TournamentSubmission`) — all of which the web client already consumes.

### Persistence facts that matter for sync (§7)
- **IDs are server-generated** — every entity uses `@GeneratedValue(strategy = GenerationType.UUID)`,
  so a client-supplied UUID is ignored. Offline-first needs client-assigned IDs; this must
  be removed on every syncable entity.
- **Only 3 entities have `updatedAt`:** `User`, `Note`, `GoogleDriveConnection`.
- **No `version` column. No soft-delete flag.** Anywhere.
- **No migration tool.** Since there's no production data to preserve (§0), the cleanest
  path is a fresh, correct schema rather than an incremental migration of the old one.

---

## 4. Current state — honest assessment

### 4.1 Backend: working end-to-end
Auth (JWT + BCrypt + refresh + password reset), document upload (single + batch) with
Apache Tika extraction, AI guide/quiz/explanation/recommendation generation, study-session
logging, groups + invite codes + membership + roles, group chat (REST), notes, topics, XP
ledger, badges + 20-tier levels, competitions, Google Drive OAuth + import, teacher
dashboard, PDF export, Swagger, Docker.

### 4.2 Working better than previously documented — **do not rebuild**
- **Recommendations** — builds a learning profile from stats/XP/preferences, calls the AI,
  persists, supports mark-as-acted.
- **Google Drive** — full OAuth, token expiry detection, refresh, listing, import, and
  Google Docs/Slides/Sheets → PDF export.
- **Gamification** — 20 level tiers, 9 seeded badges, condition-based awarding, per-badge
  progress, idempotent seeding.
- **Storage abstraction** — `StorageService` with local + S3 implementations.

### 4.3 Backend defects
- **WebSocket chat does not persist.** `WebSocketMessageHandler.handleChatMessage` builds
  a response with `UUID.randomUUID()` and echoes it without ever calling `ChatService`.
  Messages sent over WS vanish on reload. The web chat component subscribes to
  `/topic/chat/{groupId}`, so this is user-visible today.
- **Duplicate `SecurityConfig` matchers** — `/api/auth/**` and `/actuator/health` declared
  twice. Harmless, but clean it.
- **`AiTestController`** exposes `/api/ai/test/**`. Flag-gate or delete before launch.
- **Repo junk:** `src/main/java/com/studyplatform/ai/Test.java` (unrelated scratch `main()`)
  and `Checkpoinnts/` (stray zip). Delete both.
- **Tests are effectively absent** — one default `contextLoads()`.

### 4.4 ⚠ The contract gap — web calls ~40 endpoints that don't exist

This is the most important finding in this document. The web client's service layer was
written against a specified backend that was never built. Model files even carry comments
like *"Mirrors backend `JobResponse` (com.studyplatform.dto.job.JobResponse)"* — a class
that has **never existed in backend git history** (verified across all refs).

**Missing REST endpoints, grouped by the subsystem they imply:**

| Subsystem | Endpoints the web calls | Backend |
|---|---|---|
| **Email OTP** | `POST /api/auth/verify-otp`, `POST /api/auth/resend-otp` | ✗ none |
| **Courses** | `GET /api/courses/mine`, `GET/PUT/DELETE /api/courses/{id}`, `POST /api/courses`, `POST /api/courses/{id}/publish`, `/unpublish`, `POST /api/courses/media` | ✗ no entity at all |
| **Public / guest** | `GET /api/public/courses`, `GET /api/public/courses/{slug}`, `GET /api/public/media/…` | ✗ none |
| **Notifications** | `GET /api/notifications/mine`, `POST /api/notifications/{id}/read`, `POST /api/notifications/read-all` | ✗ none |
| **Async jobs** | `GET /api/jobs/mine` | ✗ none |
| **Tournaments** | 20 endpoints — see §9 | ✗ only `/api/competitions/**` |
| **AI extras** | `POST /api/quizzes/generate-from-guide/{guideId}`, `POST /api/guides/{id}/translate?lang=` | ✗ none |

**Missing WebSocket topics:**

| Topic | Purpose | Backend |
|---|---|---|
| `/topic/chat/{groupId}` | group chat | ✓ (but doesn't persist — §4.3) |
| `/topic/notes/{groupId}` | collaborative note edits | ✓ |
| `/topic/pomodoro/{groupId}` | shared timer | ✓ |
| `/topic/tournament/{id}/leaderboard` | live leaderboard | ✗ |
| `/topic/jobs/{userId}` | async job progress | ✗ |
| `/topic/notifications/{userId}` | live notification bell | ✗ |

**Naming mismatch:** the web says `tournaments`, the backend says `competitions`. Per §0
the backend adopts **`tournaments`**, and `Competition`/`CompetitionEntry` are replaced.

### 4.5 Web client state
Angular 20, standalone components, lazy-loaded routes. **The most complete client.**

- **Built and wired:** landing page, auth, **email-OTP verification screens**, 4-step
  onboarding (+ separate teacher onboarding), dashboard, 5-step guide creation wizard,
  guide list/view, quiz create/list/take/results, documents, explanations, notes, stats,
  settings, group list/create/detail with six tabs (overview, chat, notes, documents,
  sessions, members), **public course catalog + reader**, **tournament list/detail/compete/
  leaderboard**, teacher dashboard + group detail + **course editor** + **tournament
  create/list/manage**.
- **Offline already exists:** `offline_store.ts` (IndexedDB), `offline_service.ts`,
  `guides_offline_service.ts`, `notes_offline_service.ts`, an offline indicator component,
  and `@angular/service-worker` with `ngsw-config.json` (PWA). **These are the reference
  patterns for the mobile sync engine (§7)** — mirror the semantics rather than inventing
  new ones.
- **Shared widgets:** notification bell, task tray (async job progress), Pomodoro widget,
  CodeMirror **code editor** with Java/Python/C++/JavaScript modes, sidebar.
- **Guest routes outside the auth guard:** `''` (landing), `cours` (catalog),
  `cours/:slug` (reader) — so the §10 guest experience is built on the web and blocked
  only by the missing backend.
- **Test files exist** (`.spec.ts`) but are mostly CLI scaffolding.

### 4.6 Mobile client state
- **Shared (`commonMain`):** Ktor `ApiClient` with token injection, Render-cold-start
  timeouts, friendly HTTP error mapping. API clients for auth, guides, quizzes, groups,
  notes, chat, topics, explanations, recommendations, Drive, documents, stats, gamification.
- **Android:** 15 Compose screens with bottom nav.
- **No local persistence of any kind.** No SQLDelight, no `.sq` files, no DB dependency.
  `multiplatform-settings` holds JWT tokens only. Every screen is a live network call.
- **No WebSocket support** — no `ktor-client-websockets` dependency. Chat is REST-only.
- **Missing UI despite existing API clients:** documents/upload, Drive import, badges/XP.
- **Missing entirely:** courses, tournaments, notifications, jobs, guest mode, push, deep
  links, offline anything.
- **iOS is the untouched KMP template.** So is `README.md`.

### 4.7 Feature gaps common to all three
- **No streaks** anywhere.
- **Session analytics captured but never surfaced** — `StudySession.focusScore` is stored
  by `StatsService.logSession` and never read by any query or screen.

---

## 5. Priority 1 — Close the backend contract gap

**Before any refactor**, make the backend serve what the web already calls. Today the web
is broken against the deployed API; this is the only phase that changes that.

Order within the phase (each unblocks web screens already built):
1. **Courses** (§8) — unblocks the teacher course editor, public catalog, and reader.
2. **Email OTP** (§13) — unblocks the verify-email screens sitting in the registration flow.
3. **Notifications** — entity, `/api/notifications/**`, and `/topic/notifications/{userId}`.
   Types the web already handles: `GROUP_POMODORO_STARTED`, `GROUP_SESSION_SCHEDULED`,
   `CHAT_MENTION`.
4. **Async jobs** — `Job` entity, `/api/jobs/mine`, `/topic/jobs/{userId}`.
   Types: `GUIDE_GENERATION`, `QUIZ_GENERATION`, `QUIZ_FROM_GUIDE`, `GUIDE_TRANSLATION`,
   `RECOMMENDATIONS`. Statuses: `PENDING`, `RUNNING`, `COMPLETED`, `FAILED`. This turns
   the existing `@Async` AI calls into trackable jobs the task tray can display.
5. **AI extras** — `generate-from-guide` and guide translation, both as job types.
6. **Tournaments** (§9) — the largest single item.
7. **Fix WS chat persistence** (§4.3).

**Derive every DTO from the web's TypeScript models** (`core/models/*.ts`,
`core/services/*.ts`). They are the authoritative contract — match field names and shapes
exactly rather than inventing new ones, or the web breaks again.

### Definition of done
- Every endpoint and topic in §4.4 exists and returns the shape the web expects.
- The web runs against the deployed backend with no 404s in the console.

---

## 6. Priority 2 — Database migrations

**Done — Phase 0.** Flyway is in place, `V1__baseline.sql` owns the schema, and
`spring.jpa.hibernate.ddl-auto` is `validate`, so an entity change without a matching
migration now fails at startup.

- One migration per PR; **never edit a released migration**.
- New tables (courses, tournaments, notifications, jobs) are born with the §7 sync
  columns.

> **Deviation from the original plan, deliberate:** the sync columns
> (client-assignable ids, `version`, soft-delete) were **not** retrofitted onto the 20
> existing tables in V1. They are only meaningful once the sync engine consumes them,
> and mapping them in entities early would mean live optimistic locking and tombstone
> filtering months before anything reads them. Since there is no production data (§0),
> `ALTER TABLE` on empty tables in Phase 5 costs nothing, so there is no benefit to
> doing it early — only risk. V1 is therefore a faithful baseline of the current
> mappings.

---

## 7. Priority 3 — Offline-first mobile + two-way sync

**The largest workstream.** There is no local store on mobile; this is a greenfield build,
not a completion. **The web's IndexedDB offline services are the reference implementation
— mirror their semantics** so the two clients behave identically.

### Backend prerequisites (fold into §6's schema)
- **Client-assigned IDs** — drop `@GeneratedValue` on syncable entities.
- **`updatedAt`** on every syncable entity (only 3 have it).
- **Monotonic `version`** column for conflict detection.
- **Soft deletes** — `deleted` + `deletedAt`, with every query filtering tombstones.
- **Sync endpoints** — `POST /api/sync/push` (batch, per-op result or conflict) and
  `GET /api/sync/pull?since={cursor}` (changes incl. tombstones).
- **Idempotency** — client-generated op id; upsert on (entity UUID + op id) so retries
  never duplicate.

### Mobile architecture
- **SQLDelight** local store — new dependency, schema, `.sq` files per entity.
- **The local store becomes the UI's source of truth.** This is a rewrite of the data path
  in all 15 existing screens, not a bolt-on.
- **Repository layer in `commonMain`** between SQLDelight and Ktor.
- **Outbox table** — op type, entity type, payload, timestamp, op id, `syncState`
  (PENDING, IN_FLIGHT, SYNCED, FAILED).
- **WorkManager worker** draining the outbox on reconnect; resumable after process death.
- **Pull/merge** from a stored `lastSyncedAt` cursor, then **reconcile** — replace
  optimistic rows with the server's canonical version and clear the outbox entry.

### Conflict policy
- **Default: last-write-wins** on server-authoritative timestamps.
- **Append-only / server-authoritative** — never overwritten by a stale offline edit:
  tournament submissions, quiz attempts, XP ledger entries, chat messages.
- Document the policy per entity in code, not only here.

### Test matrix
create-offline-then-sync · edit-same-record-on-two-devices · delete-offline ·
long-offline-then-reconnect · partial-failure retry · app-killed-mid-sync · clock skew.

### Definition of done
- A full study loop works offline — read cached guides, take a cached quiz, write notes,
  edit profile — and reconciles on reconnect with no duplicates and no lost writes.
- Conflicts resolve deterministically, documented per entity.
- Sync is resumable after app kill or partial failure.
- Web and mobile resolve the same conflict identically.

---

## 8. Priority 4 — Courses (new subsystem)

`Course` does not exist in the backend, but the web ships a full block-based editor and
reader. **The TypeScript model is the spec** (`core/models/course.models.ts`):

- `Course` — id, title, **slug**, summary, domain, level (`MIDDLE_SCHOOL` | `HIGH_SCHOOL`
  | `UNIVERSITY`), `coverImageUrl`, `content`, `status` (`DRAFT` | `PUBLISHED`),
  `viewCount`, authorId/authorName, publishedAt, createdAt, updatedAt.
- `CourseContent` → `chapters[]` → `blocks[]`, where a block is one of
  `heading | paragraph | image | video | code | quote | list | link`, each with optional
  `text`, `url`, `caption`, `language`, `items[]`, `linkKind`.
- `CourseSummary` — lightweight card projection including `chapterCount`.
- **Media upload** — `POST /api/courses/media` returning `{ url }`, served back through
  `/api/public/media/…`. Route this through the existing `StorageService`.

Store `content` as `jsonb`. Add `ARCHIVED` to `CourseStatus` only if the web gains a UI
for it — today it only knows DRAFT and PUBLISHED.

Owned by the **`content`** module. Blocks §10.

---

## 9. Priority 5 — Tournaments

Replace `Competition`/`CompetitionEntry`. The web defines the complete contract in
`core/services/tournament_service.ts` — **20 endpoints**:

**Discovery & entry:** `GET /api/tournaments` (public list) · `GET /tournaments/group-access` ·
`GET /tournaments/mine` · `GET /tournaments/{id}` · `GET /tournaments/invite/{token}` ·
`POST /tournaments/{id}/join` (solo)

**Teams:** `POST /tournaments/{id}/teams` · `POST /tournaments/teams/join/{code}`

**Competing:** `GET /tournaments/{id}/questions` · `POST /tournaments/{id}/submit` ·
`POST /tournaments/{id}/run` *(execute code against test cases, no scoring)* ·
`GET /tournaments/{id}/leaderboard`

**Authoring (teacher):** `POST /api/tournaments` · `POST /{id}/publish` · `POST /{id}/start` ·
`POST /{id}/end` · `POST /{id}/questions` · `DELETE /{id}/questions/{questionId}` ·
`PATCH /{id}/dates` · `DELETE /{id}` (withdraw)

**Live channel:** `/topic/tournament/{id}/leaderboard`

### Entities
`Tournament` (status: DRAFT → SCHEDULED → ONGOING → SCORING → COMPLETED | CANCELLED),
`TournamentParticipant` (REGISTERED, ACTIVE, WITHDRAWN, DISQUALIFIED), `TournamentTeam`
(invite code, captain, team scoring), `TournamentQuestion` (promoted out of the jsonb blob;
types include `CODE_CHALLENGE`), `TournamentSubmission` (append-only, server-authoritative).

### ⚠ Code execution is a new security-sensitive subsystem
`POST /tournaments/{id}/run` executes user-submitted code against test cases, and the web
ships a CodeMirror editor with **Java, Python, C++, and JavaScript** modes. This is
arbitrary untrusted code execution and needs a genuine sandbox — container isolation, no
network, hard CPU/memory/wall-clock limits, and a process-count cap. **Do not run
submissions in the application JVM.** Treat this as its own module (`code-execution`) with
its own threat model, and consider an existing sandboxed runner rather than building one.
Scope it explicitly before starting — it may warrant deferring `CODE_CHALLENGE` questions
behind a flag while the rest of tournaments ships.

### Definition of done
- Solo **and** team tournaments run end-to-end with live scoring over WebSocket.
- The module builds, tests, and boots with every other feature module disabled.
- Submissions are append-only and never overwritten by a stale offline edit.
- Code execution is sandboxed, resource-capped, and cannot reach the network or host.

---

## 10. Priority 6 — Seed content & guest browsing

The web UI is **already built** — landing page and `cours` / `cours/:slug` routes sit
outside the auth guard. Only the backend is missing. Blocked on §8.

- `isPublic` / `isSeed` flags on `Course`, `StudyGuide`, `Quiz`, plus a system/seed owner
  account.
- **Public endpoints** — `GET /api/public/courses`, `GET /api/public/courses/{slug}`,
  `GET /api/public/media/…`, added to `SecurityConfig`'s permit-all list, returning only
  PUBLISHED/public-flagged rows.
- Sample quizzes playable in **read-only / no-save** mode; progress-persisting actions
  prompt registration.
- An **idempotent seeder**, safe to re-run.
- Mobile needs the guest entry point built from scratch (§14.2).

### Licensing — non-negotiable
Only **openly licensed, public-domain, or platform-generated** material. Prefer
OpenStax-style / CC-licensed sources. **Attribute every source.** Never seed copyrighted
material. The approved source list is still open (§18).

---

## 11. Priority 7 — Google Workspace integration

Drive OAuth/refresh/import already works (§4.2). Build the rest behind an **integrations
layer** in `core-platform`.

1. **Google Sign-In** — one-tap login on web and mobile. Biggest friction reducer.
2. **Drive export** — push generated guides/quizzes back as Docs/PDF.
3. **Google Docs** — open a Doc as a generation source; export a guide as a formatted Doc.
4. **Google Calendar** — study sessions, group work sessions, tournament start times.
5. **Gmail** — send OTP/notifications from a verified sender (pairs with §13).
6. **Google Classroom** *(stretch)* — TEACHER roster import, share a course or quiz.

One OAuth abstraction owns tokens, refresh, and scopes. Reuse the working
`GoogleDriveService` refresh logic. **Keep scopes minimal and incremental.**

---

## 12. Priority 8 — Multi-provider AI (add Gemini)

- **`AiProvider` interface** — generate guide, explain concept, generate quiz, generate
  recommendations, summarize document, **translate guide**. Claude and Gemini behind it.
  Feature modules depend on the interface, never a vendor SDK.
- **Keep the 4-level JSON parser as shared post-processing for every provider.**
  Non-negotiable — Gemini's output shape differs.
- **Routing** — config-driven default, optional per-task routing by cost or availability,
  and **failover** on error or rate-limit.
- **Normalize outputs** to internal DTOs.
- Refresh `app.claude.model`, currently pinned a generation behind.

---

## 13. Priority 9 — Auth completeness

- **Email OTP** — the web has finished verification screens (`verify-email/otp-component`,
  `sent-component`) calling `POST /api/auth/verify-otp` and `POST /api/auth/resend-otp`.
  The backend has no mail dependency, no config, and no OTP code. Build: OTP entity with
  expiry, generation, delivery, verification, **rate limiting, and replay protection**.
  Owned by `notifications`.
- **Google Sign-In** — §11.
- Verify the `JOIN_GROUP` and `CREATE_GROUP` registration paths are actually wired.

---

## 14. Modularity, clients, and UX

### 14.1 Module split (Maven multi-module)
```
edunova-parent (pom)
├── core-platform      User, auth, security, JWT, exceptions, shared types,
│                      storage abstraction, event bus, integrations layer
├── ai-generation      AiProvider, Claude + Gemini, PromptBuilder,
│                      DocumentExtractor, the 4-level JSON parser
├── notifications      notifications, email/OTP, push
├── jobs               async job tracking + /topic/jobs
├── study              Document, StudyGuide, Topic, ConceptExplanation,
│                      StudySession, Recommendation, Note
├── assessment         Quiz, QuizAttempt
├── groups             StudyGroup, GroupMember, ChatMessage, WorkSession;
│                      owns chat/notes/pomodoro topics
├── content            Course, public/seed library
├── gamification       Badge, UserBadge, XpLog, streaks
├── tournaments        full tournament model; owns the tournament topic
├── code-execution     sandboxed runner for CODE_CHALLENGE (§9)
└── app                Spring Boot entry point
```
Feature modules depend on `core-platform`, `ai-generation`, `notifications`, and `jobs`
only — **never on each other**.

**Enforcement:** Maven boundaries (a sibling isn't on the classpath) · a small public
facade per module · **cross-module side effects via `ApplicationEventPublisher`**, never
direct calls (`tournaments` publishes `XpEarnedEvent`; `gamification` consumes it) · no
shared tables · feature flags (`edunova.modules.tournaments.enabled`) · an **ArchUnit**
test proving no feature-to-feature imports.

*Done:* `mvn -pl tournaments -am test` passes in isolation, and `tournaments` boots with
every other feature module disabled.

### 14.2 Mobile parity checklist
Mobile is the least complete client and likely the primary device for this audience.

| Capability | Web | Mobile |
|---|---|---|
| Auth: email OTP | UI built, backend missing | **Not built** |
| Google Sign-In | Not built | Not built |
| Onboarding | 4 steps + teacher variant | **Not built** |
| Guides + explanations | Built, offline-capable | Built, online-only |
| Quizzes | Built | Built, online-only; no flashcard mode |
| Notes | Built, offline-capable | Built, online-only |
| Documents / Drive import | Built | API client only, **no screen** |
| Groups + 6 detail tabs | Built | List + detail only |
| Chat over WebSocket | Built | **No `ktor-client-websockets` dependency** |
| Pomodoro | Built | **Not built** |
| Courses (catalog/reader/editor) | Built | **Not built** |
| Tournaments | Built | **Not built**, no API client |
| Notifications + task tray | Built | **Not built** |
| Badges / XP / level | Built | API client only, **no screen** |
| Guest mode | Routes built | **Not built** |
| Offline | IndexedDB + PWA | **Nothing** |
| Push (FCM) / deep links | n/a | **Not built** |
| iOS | n/a | Untouched template |

### 14.3 UX enhancements
Patterns (not content) from **Duolingo** (streaks), **Khan Academy** (mastery paths),
**Quizlet** (flashcards), **Coursera/Udemy** (catalog), **Notion** (notes) — adapted to an
AI-first, low-connectivity context.

Onboarding exists on web; port to mobile · dashboard with continue-studying, streaks, XP,
recommendations · **streaks** (cheap — `XpLog` exists) · mastery visualization per topic ·
**flashcard mode**, offline · global search across documents, guides, notes, courses ·
**one shared design system** across web and mobile · full French localization with strings
structured for more languages · empty states that always offer a next action.

### 14.4 Remaining feature work
| Feature | State | Work |
|---|---|---|
| **Streaks** | Nowhere | Daily-activity streak off `XpLog` events. `gamification`. |
| **Session analytics** | Captured, never read | Aggregate `focusScore`, session summaries, surface on dashboards. `study`. |
| **Explanation depth caching** | Built, uncached | Cache SHORT/MEDIUM/DETAILED so repeats don't re-bill the LLM. |
| **Work-session reminders** | Scheduling built | Reminders + active-session presence over WS. |
| **`AiTestController`** | Debug surface | Flag-gate or delete. |
| **Repo cleanup** | — | Delete `ai/Test.java`, `Checkpoinnts/`; fix duplicate matchers. |

---

## 15. Testing & CI

Baseline is one `contextLoads()`. Build the harness early — everything else says "add
tests" against nothing.

- **Testcontainers** for PostgreSQL integration tests.
- **A stub `AiProvider`** so tests never call a real LLM.
- **Contract tests against the web's TypeScript models** — the §4.4 gap happened because
  nothing enforced the contract. Prevent a recurrence.
- **Per-module test slices**; **ArchUnit** boundary tests.
- **WebSocket tests** for all six topics.
- **KMP sync tests** — the §7 matrix is the highest-value suite in the project.
- **Sandbox escape tests** for `code-execution` (§9).
- **CI** — build, test, ArchUnit on every PR; migrations validated against a scratch DB.

---

## 16. Guardrails

- **Preserve the `AiService` 4-level parser.** Route every provider's output through it.
- **The web's TypeScript models are the API contract.** Match field names and shapes;
  don't invent parallel ones.
- **Feature modules depend on interfaces**, never vendor SDKs or each other.
- **English identifiers** in code; French for user-facing text.
- **Never seed or import copyrighted content.** Openly licensed, public-domain, or
  self-generated only, with attribution.
- **No schema change without a Flyway migration** once §6 lands. Never edit a released one.
- **Never execute untrusted submitted code in the application JVM** (§9).
- Keep config env-driven; **secrets out of the repo**; OAuth scopes minimal and incremental.
- **Maximize shared KMP code**; never duplicate domain or sync logic per platform.
- Server-authoritative entities (submissions, attempts, XP, chat) are never overwritten by
  a stale offline edit.
- Every module ships with its own tests and builds in isolation.

---

## 17. Phased implementation plan

Dependency-ordered. Each phase leaves the app shippable.

### Phase 0 — Foundations ✅ *(complete, branch `phase-0-foundations`)*
1. ✅ Repo cleanup: removed `ai/Test.java` and `Checkpoinnts/`, de-duplicated the
   `SecurityConfig` matchers, reconciled the README to Java 17.
2. ✅ **Flyway** (§6) with `V1__baseline.sql` generated from the entity mappings;
   `ddl-auto=validate`.
3. ✅ **Test harness** (§15): Testcontainers PostgreSQL base class, stub AI client,
   GitHub Actions CI.
4. ✅ `application.properties` is now tracked in git — it holds only
   `${ENV_VAR:default}` references, and CI needs it.
5. ⬜ **Clone the web repo locally** so its models can be diffed against backend DTOs.
   *(Pending a decision on where it should live.)*

### Phase 1 — Close the contract gap ✅ *(implemented; not yet run)*
5. ✅ **Courses** (§8) — authoring API, public catalog, media. `V2__courses.sql`.
6. ✅ **Email OTP** (§13) — hashed codes, rate + attempt limits, single use.
   `V3__email_verification.sql`. **Breaking:** register no longer returns tokens.
7. ✅ **Notifications** + `/topic/notifications/{userId}`.
8. ✅ **Jobs** + `/topic/jobs/{userId}`. **Breaking:** guide/quiz generation now
   return a job instead of the artifact. `V4__notifications_and_jobs.sql`.
9. ✅ **AI extras** — `generate-from-guide`, guide translation.
10. ✅ **WS chat persistence fixed**, and **STOMP authentication added** — the socket
    was fully anonymous, which the new per-user topics made untenable.

*Exit criterion (unmet): the web runs against the backend with no 404s.* Everything
compiles and migrations match the entity mappings (24 tables, 211 columns), but **no
test has been executed** — the Testcontainers suite needs a running Docker daemon, and
`com.docker.service` is stopped. Run `./mvnw verify` once Docker is up.

**Mobile is now behind two breaking changes.** `AuthApi` and a verification screen were
updated so registration still works, but mobile still expects guides and quizzes inline
from the generate endpoints and will fail there until it consumes jobs (§14.2).

### Phase 2 — Modularize *(in progress)*
11. ✅ Parent POM + `core-platform` + `app`. User, auth/OTP, security, exceptions,
    storage, email, and the event bus now live in `core-platform`.
    - **Package convention:** the kernel is `com.studyplatform.core..`, everything else
      `com.studyplatform..`. **Never split a package across modules** — a boundary rule
      cannot tell the two apart if you do.
    - `AuthService → GroupService` was the only boundary violation. It is now
      `UserEmailVerifiedEvent`, consumed by `GroupInviteOnVerificationListener`.
    - ✅ **ArchUnit** `ModuleBoundaryTest`, 6 rules, enforced in CI.
12. ✅ Extract **`ai-generation`** — `AiService`, `ClaudeClient`, `PromptBuilder`,
    `DocumentExtractor`, and the four-level parser, plus Tika. Depends only on
    `core-platform`; an ArchUnit rule holds that line.
    - `DetailLevel`, `Difficulty`, `ExpertiseLevel`, and `ExpertiseLevel`'s siblings are
      shared vocabulary between the AI and the features that store its output, so they
      moved to `core-platform` alongside `AccountType` and friends. Enums used by a
      single feature (`QuestionType`, `ContentType`, `CourseStatus`, `GroupRole`,
      `JobType`, `JobStatus`, `NotificationType`) stay with it.
    - Tika is now a transitive dependency of `app` via `ai-generation`: text extraction
      exists to feed prompts, and no feature should reach for it directly.
13. **Carve out the feature modules** — in progress.
    - ✅ **Gamification seams broken.** `GuideService`, `QuizService`,
      `ExplanationService`, and `CompetitionService` no longer call `XpService` or
      `BadgeService`. They publish `LearningActivityEvent`; `GamificationListener`
      decides the reward.
    - ✅ **`LearnerLevelLookup`** (kernel port, implemented by `BadgeService`) replaces
      the teacher dashboard's direct call into gamification. Events cover one-way
      notification; a query that needs an answer back needs a port.
    - ✅ **Study seam broken.** `StudyGuideLookup` (kernel port, implemented by
      `StudyGuideLookupAdapter`) replaces four direct uses of `StudyGuideRepository`
      from outside study — assessment building a quiz from a guide, and gamification,
      stats, and the teacher dashboard each only counting a learner's guides.
    - ✅ `Quiz.guide` is now a bare `guideId` rather than a `@ManyToOne StudyGuide`, so
      assessment cannot navigate into study's model. The database foreign key is
      unchanged and no migration was needed.
    - ✅ **`GamificationLookup`** and **`QuizAttemptLookup`** ports replace direct use of
      `XpLogRepository` and `QuizAttemptRepository` from stats, the teacher dashboard,
      recommendations, and badges. (`LearnerLevelLookup` was folded into
      `GamificationLookup` — one published surface per module, as with `StudyGuideLookup`.)
    - ✅ **`jobs`** and **`notifications`** extracted as modules. Both are shared
      infrastructure: any feature may submit a job or raise a notification, so they
      depend on `core-platform` only.
    - ✅ **`gamification` extracted.** `XpLog` no longer associates to `Topic`: the
      ledger records `topic_name` as it was at award time (`V5`), and
      `LearningActivityEvent` carries the name so gamification never resolves a topic.
    - ✅ **`StudyGroupLookup`** port replaces every direct use of `GroupService` and
      `StudyGroupRepository` from outside groups. `Document.group`, `Note.group` and
      `Competition.group` are bare ids.
    - ✅ **`content`, `assessment`, `groups`, `study` extracted.**
    - ⬜ Feature flags (`edunova.modules.<name>.enabled`), and a per-module test slice.

**Modules today**

```
core-platform                     shared kernel: users, auth, security, storage,
                                  email, events, and every published port
  ├── ai-generation               all LLM access; the only vendor SDK in the build
  ├── jobs                        background work tracking
  ├── notifications               in-app notifications
  ├── gamification                XP, levels, badges
  ├── study                       documents, guides, explanations, notes, sessions,
  │                               recommendations, Drive import
  ├── assessment                  quizzes and attempts
  ├── groups                      membership, chat, work sessions, group WS topics
  ├── content                     courses and the public catalog
  └── app                         entry point; competitions and the teacher
                                  dashboard, both awaiting their own module
```

Eleven ArchUnit rules enforce this, including that no feature may reference a peer.

**Published ports** — the only way across a feature boundary, besides events:

| Port | Owner | Consumers |
|---|---|---|
| `StudyGuideLookup` | study | assessment, gamification, stats, teacher |
| `QuizAttemptLookup` | assessment | gamification, stats, teacher, recommendations |
| `GamificationLookup` | gamification | stats, teacher, recommendations |
| `StudyGroupLookup` | groups | study, content, competitions, teacher |

**Domain events** — `UserEmailVerifiedEvent`, `LearningActivityEvent`.

> **A ledger records what happened, not a pointer to what still exists.** `XpLog` joined
> a live `Topic` to render history, so renaming a subject silently rewrote the past and
> deleting one dropped the row from the breakdown entirely. Recording the name at award
> time is both the correct model and what let gamification stand alone — the modularity
> constraint and the domain modelling pointed the same way.

> **No cross-module object associations.** A `@ManyToOne` from one feature's entity to
> another's lets callers navigate the whole graph and makes the two inseparable. Hold a
> bare id and ask the owning module's port when you need more. Keep the database foreign
> key: integrity still matters while everything shares one schema.

> **Events carry facts, not rewards.** A feature reports that a quiz was completed; it
> does not decide that this is worth thirty points. Before this, study and assessment
> read `XpService.XP_QUIZ_COMPLETED` directly — scoring policy living in the caller,
> which made gamification inseparable and meant changing a reward required editing the
> features that trigger it. All XP constants now live in `XpService` alone.

> **Cross-module listeners need `REQUIRES_NEW`.** A listener that shares the
> publisher's transaction can poison it: `GroupService.join` is transactional, so a bad
> invite code marked the whole transaction rollback-only, and catching the exception did
> not clear that flag — the user's email verification was silently rolled back with it.
> Consume domain events with `@TransactionalEventListener(AFTER_COMMIT)` plus
> `@Transactional(REQUIRES_NEW)` unless the reaction genuinely must be atomic with the
> event.

> **Known issue, address before the sync work (§7):** `spring.jpa.open-in-view` is at
> its default of `true`. It keeps a Hibernate session open for the whole request, so
> lazy-loading mistakes stay invisible in production but surface the moment a service is
> called outside a request — as two tests found. It also holds a database connection for
> each request's duration. Turning it off is correct but will expose latent
> `LazyInitializationException`s across the codebase, so it needs its own task with
> tests, not a one-line config change.

### Phase 3 — AI provider abstraction
14. `AiProvider` + Claude implementation (pure refactor, no behavior change).
15. Gemini implementation, routing, failover, normalization. Refresh the model id.

### Phase 4 — Tournaments
16. Full tournament model + the 20 endpoints (§9).
17. `/topic/tournament/{id}/leaderboard` and live scoring.
18. **`code-execution` sandbox** — scoped separately; `CODE_CHALLENGE` stays flagged off
    until the sandbox passes its escape tests.
19. Prove the module boots with all other feature modules disabled.

### Phase 5 — Sync backend
20. Sync columns are already in the schema from Phase 0; add `POST /api/sync/push` and
    `GET /api/sync/pull` with idempotent upserts and per-op conflict reporting.

### Phase 6 — Sync client *(largest phase)* ✅
21. ✅ SQLDelight schema + `commonMain` repository layer. `DatabaseDriverFactory` is
    `expect/actual`; everything above it is shared.
22. ✅ Every screen's data path now goes through the device.
23. ✅ Outbox, `SyncEngine`, and an Android `SyncWorker` (WorkManager, network-constrained,
    15-minute period plus a one-off after each write).
24. ✅ The §7 matrix runs on both clients. Backend: `SyncTest` + `OfflineRecordSyncTest`
    (106 tests). Client: `OfflineSyncTest` in `shared/src/androidHostTest`, 11 cases
    against an in-memory SQLite and a `FakeServer` — run with
    `gradlew :shared:testAndroidHostTest`.

> **The client sync tests need a fake server, not a real one.** Every behaviour worth
> testing here is defined by what the server *said*: a reply lost after the write landed,
> a conflict, a batch that half fails, a queue entry that has given up. None of it can be
> provoked against a healthy socket. `SyncEngine` therefore takes a `SyncTransport` rather
> than calling `SyncApi` directly, and `FakeDevice` is a real SQLite database so two
> instances are genuinely two phones.
>
> `FakeServer` advances its clock between stamping a record and reporting the cursor,
> because the real server does: it writes inside the transaction and then takes
> `Instant.now()` for the response. A fake that reports the two as equal hides a record
> from every subsequent `updatedAt > cursor` pull, permanently.

> **`AppJson`, not `ApiClient.json`.** The data layer needs the serialisation config to
> store payloads locally, and that has nothing to do with the network. While it lived on
> `ApiClient`, touching it initialised the HTTP client and the settings store — which on
> Android needs a `Context` — so the entire offline layer was untestable off-device. The
> first repository call died in `ApiClient.<clinit>` and every test after it with
> `NoClassDefFoundError`. Keep serialisation config out of the transport singleton.

> **Two mechanisms, chosen per record type — do not conflate them.**
>
> **Two-way sync** for what the device creates: notes, topics, study sessions, quiz
> attempts. Local table + outbox + a backend `SyncHandler`. Conflict machinery, tombstones,
> the lot.
>
> **Read-through cache** for what the server owns and the device only reads: guides,
> quizzes, explanations, stats, badges, groups, chat, documents. These are generated
> server-side and *cannot* be created offline, so there is no local edit that could ever
> conflict and no outbox entry to drain. Carrying sync machinery for them would be
> machinery that can never fire. `CacheStore` stores the API's own JSON in one table
> (`cached_document` + `cached_collection`), so a new screen needs no migration.
>
> Reads are network-first, cache-second, and `Offline<T>` reports which it got. A stale
> library shown as though it were current is how an offline app loses someone's trust —
> `OfflineBanner` says so on every screen.

> **A quiz attempt is scored twice, and only the server's count.** The device scores it so
> the student sees a result immediately (the quiz payload carries `correctAnswer` — the
> take screen already reads it). `QuizAttemptSyncHandler` then reads *only the answers*
> off the wire and re-scores through `QuizService.submit`. A client that could report its
> own score could report any score, and XP is shared currency. Routing through the same
> method is also what keeps a quiz worth the same with or without signal.

> **Latent bug this activated:** V7 gave topics and study sessions `deleted` columns, but
> nothing ever set or read them — notes filtered on `deleted`, these two did not, and
> `TopicService.delete` was a *hard* delete. Once sync started tombstoning, deleted topics
> would have come back from `GET /api/topics`, and a hard-deleted one would have been
> pushed straight back by the next device to sync — a deletion that undoes itself. Both
> repositories now filter, and delete is soft.

> **Sign-out wipes the device.** `AppData.signOut()` clears the database as well as the
> tokens. The cache holds one person's guides, notes and results; on a phone shared
> between siblings or handed round a classroom, clearing only the tokens leaves all of it
> for the next person.

> **Push before pull, always.** Pulling first overwrites a local edit with the server's
> older copy, and the user's work disappears without anything having failed. `SyncEngine`
> also refuses to apply a pulled record over a row still marked `pending` — that row is
> only pending because its upload failed, and it is the one thing offline-first exists to
> protect. Records confirmed by our *own* push are applied regardless, because there the
> server's answer is about the pending change itself.

> **Generation endpoints return a job, not the artifact.** `POST /api/guides/generate`,
> `/api/quizzes/generate` and `/api/recommendations/generate` all return `JobResponse`.
> The mobile client had been deserialising these straight into `GuideResponse` /
> `QuizResponse` / `MessageResponse` and silently getting nothing. It now polls
> `GET /api/jobs/{jobId}` (added in this phase for exactly this — the web uses the
> WebSocket, mobile has no socket, and polling `/mine` would pull the whole tray every
> few seconds on a metered connection). `JobPoller` widens its interval as it waits.

### Phase 7 — Content & guest mode ✅
25. ✅ `seed`/`isPublic`, `/api/public/**`, idempotent seeder (§10).
26. ✅ Mobile guest entry point — "Browse the library without an account" on the sign-in
    screen, leading to `GuestBrowseScreen` and `CourseReaderScreen`. Cached like every
    other read, so the catalogue survives a lost connection. No bottom bar in guest mode:
    every tab behind it needs an account, and offering one only to refuse it is worse
    than not offering it.

> **Attribution has to reach the reader, not just the row.** `Course` has stored
> `sourceName`, `sourceUrl` and `licence` since the seed library landed, and the entity's
> own javadoc said they existed "so the reader displays them" — but neither
> `CourseResponse` nor `CourseSummaryResponse` exposed them, so no client could satisfy
> the licence even if it wanted to. CC BY makes naming the source a *condition of use*,
> which means that gap was a breach rather than a missing feature. Both DTOs now carry
> attribution and `SeedContentTest` asserts it over HTTP, because a column nobody can
> read is not attribution.

### Phase 8 — Google & auth
27. ✅ **Google Sign-In (mobile + backend).** `POST /api/auth/google` exchanges a Google
    ID token for our own session; `GET /api/auth/providers` says whether this deployment
    can offer it. Mobile uses Credential Manager (`GoogleSignInClient` is deprecated).
    ⬜ Web button, ⬜ Drive/Docs export, ⬜ Calendar.
    **Credential acquisition is in `docs/google-credentials.md`** — one Cloud project,
    one client per platform, and the `drive.file` vs `drive.readonly` decision that
    determines whether launching needs a third-party security assessment.

> **The audience check is the security boundary.** Without it, any Google-signed token
> would be accepted — including one minted for an unrelated app the user happens to be
> signed into, whose operator could then sign in as any of their users here. Every client
> id that may sign in must be listed in `app.google.*-client-id`.

> **Match returning users on `sub`, never on email.** A Google account's email can
> change; `sub` cannot. Email is used exactly once — to link Google to an account that
> already exists — and only when Google asserts it has *verified* the address. Skipping
> that check would be account takeover by typing somebody else's address into an
> unverified Google profile.

> **A Google account has a null `password_hash`, not a sentinel.** Both stop a password
> login, but null lets `login` say "this account was created with Google, use that
> button" instead of "invalid email or password" for a password that never existed.

> **Google sign-in skips OTP, and should.** The code exists to prove the person controls
> the address. Google has already proved it. Linking also marks a half-finished
> registration verified, since the same address has now been confirmed by a stronger
> route.

> **The button is drawn only when both ends are configured** — a client id in the build
> *and* `providers()` returning true. A button that fails after the person has already
> chosen an account is worse than no button.
>
> **Not verified on a device.** The backend path is covered by `GoogleSignInTest` with a
> substituted verifier, but the Credential Manager flow needs real credentials and real
> Play Services. Add `google.webClientId` to `local.properties` and run it before
> trusting it.

### Phase 9 — Mobile parity & UX
28. Mobile: onboarding, documents, Drive, badges, Pomodoro, courses, tournaments,
    notifications, chat over WebSocket, FCM, deep links.
29. Streaks, session analytics, flashcard mode, global search.
30. Shared design system across web and mobile.

### Phase 10 — iOS
31. Only after `commonMain` holds the domain, sync, and data layers. Scope pending (§18).

---

## 18. Open questions

- **Who owns the web repo, and how do the two repos coordinate?** It sits under a
  different GitHub account (`Thawfik`) from the backend (`D4Ron`). Contract changes need a
  process, or §4.4 recurs.
- **Was there a backend spec document** the web was built from? It would be the fastest
  path to exact DTO shapes — the model files reference backend class names that never
  existed.
- **`CODE_CHALLENGE` scope** — build a sandboxed runner, adopt an existing one, or defer
  code challenges past launch? This is the single riskiest item in the plan.
- **Disabled modules: absent from the build, or present but toggled off?** Runtime toggles
  assumed for now.
- **Is `tournaments` eventually a separate deployable service**, or permanently a clean
  module inside the monolith? Changes whether the event bus needs a broker.
- **Is iOS in scope now**, or Android-first?
- **Gemini routing policy** — default provider, and what triggers failover?
- **Which external content sources are approved for seeding**, under which licenses?
- **Beyond submissions, attempts, XP, and chat — any other server-authoritative entities?**
