# Review of the thesis document

`Documentation/MEMOIRE_DE_SOUTENANCE_-_TCHODIE_MAGLA_CORRIGE_4.pdf`, 122 pages, read
against the code as it stands on 17 September 2026.

Every claim below was checked against the repository rather than recalled. Where a
number is given, the command that produced it is in the last section.

---

## 1. Statements a jury can check, and that are wrong

These matter most: each is a factual claim about the system, and each is contradicted
by the code that will be on screen during the defence.

### The database schema — the most serious one

> « la structure de la base est ici générée automatiquement par Hibernate à partir des
> entités JPA… Cette approche, dite « code-first » » (p. 66)

This is the opposite of what the project does, and it is stated twice, emphatically,
including an explicit contrast with "une approche où le schéma est écrit manuellement"
— which is precisely the approach actually used.

The real design: **ten Flyway migration scripts** own the schema, and Hibernate is set
to `spring.jpa.hibernate.ddl-auto=validate`, which forbids it from changing anything
and fails startup if the entities and the tables disagree.

This is worth correcting properly rather than deleting, because the real answer is the
better engineering answer and a jury is likely to ask about it. `ddl-auto=update` in
production silently drops nothing and adds anything, so the schema becomes whatever the
last deployment's entities implied, with no record and no way back. Versioned migrations
give a reviewable history and a deterministic database. Saying "Hibernate generates it"
claims the weaker practice.

### Counts

| The document says | Actually | Where |
|---|---|---|
| « plus de 60 endpoints REST » | **122** endpoint methods | Résumé, p. 65 |
| « organisés en 12 contrôleurs » | **24** `@RestController` classes | p. 65 |
| « 3 canaux WebSocket » | **6** `/topic/` destinations | Résumé |
| « vingt-trois (23) tables » | **30** tables | p. 66 |

"Plus de 60" is not false, but understating the work by half is a strange choice in a
document whose job is to show the scope of it.

The list of twelve controllers also names **`CompetitionController`, which does not
exist** — the class is `TournamentController`. Twelve real controllers are missing from
the list entirely, including `CourseController`, `SearchController`, `SyncController`,
`StatsController`, `TeacherController` and `PublicController`.

### Versions

| The document says | Actually | Where |
|---|---|---|
| Java 21 | **Java 17** (`<java.version>17`) | p. 23 and p. 82 ("JDK 21") |
| Angular 17 | **Angular 20.3** | Résumé, p. 23 |
| Angular 19 | **Angular 20.3** | Software table, p. 70 |
| Kotlin 1.9 | **Kotlin 2.3.21** | p. 23 |
| Kotlin 2.0 | **Kotlin 2.3.21** | Software table, p. 71 |
| Spring Boot 3.2 | 3.2.5 ✓ | |
| PostgreSQL 16 | ✓ | |

Angular and Kotlin each appear with **two different wrong versions** in the same
document. That is the kind of internal inconsistency a reader notices even without
knowing which is right.

### « Déploiement mobile (Flutter) »

In the financial table, sprint 6, at 180 000 FCFA. The project is Kotlin Multiplatform,
as the rest of the document says repeatedly. This is a leftover from an earlier plan and
it contradicts the résumé, the technology section and the software table.

### `/logs/app.log`

> « les journaux sont consultables en local dans le répertoire /logs/app.log » (p. 83)

No file logging is configured. Logs go to the console and, in production, to Render's
dashboard — which the same paragraph also says, correctly.

---

## 2. Text from a different project

Two passages survive from the real-estate context of the internship host and have
nothing to do with a learning platform. Both are in places a jury reads closely.

**Security section (p. 64):**

> « restreindre l'accès aux ressources selon leur rôle (**client, gérant,
> administrateur**) »

The roles are `STUDENT` and `TEACHER`. There is no administrator role in the system at
all.

**Conclusion (p. 107), in the list of future directions:**

> « Module de gestion documentaire avancée : pour centraliser les plans, devis,
> attestations, et documents administratifs **liés au chantier**. »

*Chantier* is a construction site. This is in the conclusion, which is the section most
likely to be read word for word.

---

## 3. Editing artefacts

Individually small, collectively the thing that makes a document look unfinished.

- **Two consecutive headings both numbered and titled « Authentification & Sécurité »**
  (items 4 and 5, p. 64), and the body of item 4 is about WebSocket, not authentication.
- **The Spring Boot row of the software table is repeated on four consecutive pages**
  (70, 71, 72, 73), each time above a different technology's row.
- **URLs glued onto the end of sentences**, left over from a switch away from Neon and
  Vercel to Render:
  - « provisionner une base de données PostgreSQL gérée.**https://neon.tech/** »
  - « configurer le service de déploiement statique.**https://vercel.com/** »
  - « https://www.postgresql.org/download/**https://www.postgresql.org/download/** »
    (printed twice in a row)
- « les services hébergés sur **Render et Render** démarrent automatiquement » — same
  find-and-replace.
- **The git commands run together on one line**: `git init git add. git commit -m
  "Version de production" git push origin main`. Also `git add.` is missing its space
  and would not run.
- « confronter **les enseignants** de notre formation à la réalité exigeante » — almost
  certainly meant *les enseignements*. As written it says something quite different
  about the teaching staff.

---

## 4. Contradictions inside the document

**Offline mode is both delivered and future work.** Chapter 2 presents « l'Approche
Offline-First » as one of the four pillars that distinguish the platform, and the résumé
treats it as built. The conclusion then lists « Mode hors-ligne renforcé » among the
things still to do.

The code supports the stronger claim: there is a full two-way sync engine — outbox,
tombstones, client-generated UUIDs, operation-id idempotency, last-write-wins — plus a
read-through cache, covered by eleven tests against a two-device harness. Pick the
delivered framing and describe what the engine does; the current phrasing gives away a
completed feature.

**Notifications likewise.** The conclusion lists email and push notifications as future
work. Email already works (OTP verification), and in-app notifications exist with their
own controller and WebSocket channel. Only push (FCM) is genuinely outstanding, and
saying exactly that is both true and more precise.

---

## 5. What is missing, and would strengthen it most

### There is no section on testing

Zero occurrences of "test unitaire", "JUnit" or "ArchUnit" in 122 pages. The project has
**174 backend tests and 38 shared client tests**.

For a software engineering licence this is the largest single gap. It is also the
easiest to fill well, because some of those tests make an argument rather than just
passing:

- `ModuleBoundaryTest` enforces the module boundaries with **ArchUnit**, so the
  architecture in chapter 3 is not just a diagram — a build fails if someone violates
  it. It has already caught a real violation (a controller reaching past its service
  into another module's repository).
- The offline sync tests run **two simulated devices against one server** and assert
  convergence, which is the only honest way to demonstrate the offline-first claim.
- `WebSocketEndpointsTest` exists because a real bug was found: registering the
  endpoint with SockJS *replaces* the native one rather than adding a fallback, so the
  mobile client's plain WebSocket handshake was answered with 400.

### The architecture is described as three-tier; it is a modular monolith

Chapter 4 describes presentation / business / persistence layers, and chapter 5 says the
deployment « respecte l'architecture trois-tiers du projet ». The backend is actually
**eleven Maven modules** with ports-and-adapters boundaries, domain events between
modules, and ArchUnit enforcing that they stay separate.

This is the most defensible engineering decision in the project and it is not described.
A concrete example worth including: global search needed to reach into every feature,
which would normally couple search to everything. Instead the kernel declares a
`SearchProvider` port, each feature implements it, and Spring injects the list — search
has no idea what a course or a quiz is.

### Also absent

- **Flyway and the migration strategy** (see §1).
- **The public course catalogue and guest mode** — a visitor with no account can browse
  thirty courses. Nothing in the document mentions it.
- **Android Studio** is missing from the tools table, though the mobile app is built
  with it. IntelliJ IDEA is listed as serving "backend Spring Boot et interface
  Angular".

### Bibliography

- **Anthropic is not cited at all**, while **OpenAI's GPT-4 technical report is** (ref.
  12). The system uses Claude throughout, and the document says so five times. Citing a
  competitor's model card for the project's central technology is the sort of detail a
  jury picks up on.
- **Kotlin Multiplatform / JetBrains** is not cited either, though it carries the whole
  mobile client.

---

## 6. The planning table has gone out of date

« Le planning prévisionnel présente les différentes étapes… réparties sur une période
allant de Novembre 2025 à juillet 2026 » — the last date in the table is 08/07/2026.
Today is 17 September 2026, so a *forward-looking* plan describes a period that has
already ended. Either convert it to a réalisé/prévu comparison, which is more
interesting anyway, or restate it in the past.

The cover also says « Promotion 2024 » against work carried out in 2025–2026.

---

## 7. What is accurate

Worth saying plainly, since the list above is long. These were checked and hold up:

- Spring Boot 3.2.5, PostgreSQL 16, STOMP over WebSocket, Render deployment.
- JWT with BCrypt, tokens in the `Authorization` header, `multiplatform-settings` for
  persistence on mobile — the whole authentication flow description is correct.
- `jsonb` for AI-generated content alongside relational data.
- The teacher dashboard identifying struggling students — the endpoint is
  `GET /api/teacher/groups/{groupId}/struggling`.
- Every feature in the résumé exists: guides, adaptive quizzes, groups with chat,
  shared notes and a Pomodoro timer, tournaments with rankings, XP/levels/badges.
- Render's free tier sleeping after inactivity, and the advice to wake the backend
  before a demonstration. Small, specific and true.

---

## 8. The other document

`PROJET_MEMOIRE_TCHODIE_MAGLA_REVISE (2).docx` is the original project proposal, and it
reads as intended — it describes what was going to be built, so it is not measured
against the finished code. Two things to know:

- Its four pillars (AI, real-time collaboration, adaptive recommendations,
  offline-first) all landed, which is worth stating in the defence: the proposal was
  kept.
- It says **« plateforme hybride, à la fois mobile et web »**, which is accurate, but
  the thesis inherits its title « Écosystème de Groupe d'Étude Digital » while the cover
  of the thesis reads « Plateforme e-learning avec groupe d'études digital alimenté par
  l'IA ». Whichever is the registered title should be used consistently.

---

## How the numbers were obtained

```bash
# Endpoints and controllers
grep -rhoE "@(Get|Post|Put|Delete|Patch)Mapping" --include=*.java */src/main/java | wc -l
grep -rl "@RestController" --include=*.java */src/main/java | wc -l

# Tables, migrations, modules
grep -rhoiE "create table (if not exists )?[a-z_]+" app/src/main/resources/db/migration/*.sql | sed 's/.* //' | sort -u | wc -l
grep -oE "<module>[^<]*" pom.xml | wc -l

# Tests
grep -rhoE "@Test" --include=*.java */src/test/java | wc -l

# WebSocket destinations
grep -rhoE '"/topic/[a-zA-Z/.{}]*' --include=*.java */src/main/java | sort -u

# Schema ownership
grep -rn "ddl-auto\|flyway" app/src/main/resources/application.properties
```
