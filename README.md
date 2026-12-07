# Unmute
Unmute is a minimal and private web application that allows users to anonymously audio call and share their feelings. Whether you're overwhelmed, stressed, or just need someone to listen, Unmute provides a safe space — no identities, no judgments.

## Project layout

| Folder | What it is |
|---|---|
| `backend/` | Spring Boot 3 (Java 17, Maven) JSON API under `/api`, H2 database |
| `frontend/` | React app (Vite): every page of Unmute |

## Running locally

1. **Backend** (port 8080), from `backend/`:
   ```
   ./mvnw spring-boot:run
   ```
   This turns on the `dev` profile. To run `UnmuteApplication` from IntelliJ (JDK 17 or newer) with
   the same settings, set Active profiles to `dev` in its run configuration.
2. **Frontend** (port 3000), from `frontend/`:
   ```
   npm install
   npm start
   ```
3. Open **http://localhost:3000**. The Vite dev server forwards `/api` calls to the backend.
   If the backend isn't on 8080, start the frontend with `UNMUTE_API=http://localhost:<port>`.

In the `dev` profile the H2 console is at http://localhost:8080/h2-console (JDBC URL
`jdbc:h2:file:~/unmute-db`, user `sa`, no password). It's off otherwise, because anyone who can
reach it can read and change the whole database: never run the `dev` profile on a server.

**On a server**, run the packaged jar without the `dev` profile and give it a real database with a
password, for example with the `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` and
`SPRING_DATASOURCE_PASSWORD` environment variables.

## Tests

- Backend: `./mvnw test` in `backend/` (uses an in-memory database, never `~/unmute-db`)
- Frontend: `npm test` (Vitest) and `npm run lint` (ESLint) in `frontend/`
- Production build: `npm run build` in `frontend/` (output in `frontend/dist`)

## Pages

| Route | Page |
|---|---|
| `/` | Pick a language (34, searchable) and how long to talk |
| `/payment` | Session details and demo checkout (no payment taken) |
| `/speaker-entry` | Optional display name (letters only) before joining |
| `/session` | Waiting for a companion, then the live timer (Add time asks the companion), then a summary. The voice call runs browser to browser (WebRTC), with mute |
| `/listen` | Companions: go available, pick languages, accept requests |
| `/listen/session/:id` | Companions: the live session; answer requests for more time |
| `/earnings` | Companions: balance, bank account, transfers, and what each session paid |
| `/login`, `/signup` | Accounts for people who want to talk |
| `/listener-login`, `/listener-signup` | Companion (listener) accounts |
| `/account` | Name, email and password (logged in) |
| `/history` | Past sessions (logged in) |
| `/help` | How Unmute works, and where to get urgent help |
| `/terms`, `/privacy` | Terms of service and Privacy policy (plain-language drafts: have a lawyer review before launch) |
| `/forgot-password`, `/reset-password` | Ask for a reset link by email; choose a new password from the link |
| `/admin` | Admins: review reports (dismiss or suspend) and approve companions |

## API

| Method | Path | Notes |
|---|---|---|
| `GET` | `/api/auth/csrf` | Sets the `XSRF-TOKEN` cookie |
| `POST` | `/api/auth/signup`, `/api/auth/listener-signup` | Create an account |
| `POST` | `/api/auth/login`, `/api/auth/listener-login` | Start a session (cookie) |
| `GET` / `PUT` | `/api/auth/me` | Current user / update own name and email |
| `PUT` | `/api/auth/password` | Change password (needs the current one) |
| `POST` | `/api/auth/guest` | Continue without an account (`{"acceptTerms": true}`) |
| `POST` | `/api/auth/forgot-password`, `/api/auth/reset-password` | Email a reset link / set a new password with it |
| `POST` | `/api/auth/logout` | End the session |
| `GET` / `POST` | `/api/sessions` | Your sessions (talked or listened) / book one (optional `companionId` to ask for someone again) |
| `GET` | `/api/sessions/{id}` | Follow a session (both sides poll this) |
| `POST` | `/api/sessions/{id}/anyone` | Stop waiting for one companion; anyone may take it |
| `POST` | `/api/sessions/{id}/extend`, `/extend/withdraw` | Ask for 5 to 30 more minutes / take the request back |
| `POST` | `/api/sessions/{id}/extension` | Companion answers `{"accept": true or false}` |
| `POST` | `/api/sessions/{id}/end` | End it (cancel if no one joined). Free under 15% of the booked time |
| `GET` | `/api/listener/dashboard` | Companions: availability, active session, waiting requests |
| `PUT` | `/api/listener/availability` | Companions: `{"available", "languages"}` |
| `POST` | `/api/listener/requests/{id}/accept`, `/decline` | Companions: take a request, or decline one made for them |
| `GET` | `/api/listener/finances` | Companions: balance, totals, bank account (last 4 only), earnings, payouts |
| `PUT` | `/api/listener/bank-account` | Companions: add or replace the payout account |
| `POST` | `/api/listener/payouts` | Companions: transfer `{"amountCents"}` to the bank (demo: recorded, no money moves) |
| `GET` / `POST` | `/api/notifications`, `/api/notifications/read` | Your notifications (asked for while away) / mark them read |
| `POST` | `/api/sessions/{id}/report`, `/block`, `/feedback` | Report or block the other person; rate how it felt (1-5) |
| `GET` / `POST` | `/api/blocks`, `/api/blocks/{id}/remove` | People you've blocked / unblock |
| `POST` | `/api/listener/pledge` | Companions: take the pledge (then an admin reviews them) |
| `PUT` | `/api/listener/email-alerts` | Companions: email me when asked for while away |
| `GET` / `POST` | `/api/push/key`, `/api/push/subscriptions`, `/remove` | Push alerts: the app's key / turn on / turn off in this browser |
| `GET` | `/api/admin/reports`, `/api/admin/companions` | Admins: reports and companion applications |
| `POST` | `/api/admin/reports/{id}/review`, `/api/admin/companions/{id}` | Admins: dismiss or suspend; approve or decline |
| `GET` | `/api/config` | Servers browsers use to connect voice calls |
| WebSocket | `/ws/calls?session={id}` | Voice call setup between a running session's two people (audio itself is browser to browser) |

## Settings

Set in `backend/src/main/resources/application.properties` (or as `--name=value` when starting).

| Setting | What it does |
|---|---|
| `unmute.admin.usernames` | Comma-separated usernames that can use `/admin`. Empty by default. |
| `unmute.public-url` | Where people open the app; links in emails point here. |
| `spring.mail.host` (+ port, username, password) | SMTP server for email. Without it, emails are written to the backend log. |
| `unmute.mail.from` | The From address on emails. |
| `unmute.webrtc.ice-servers` | STUN/TURN servers for calls. Google's free STUN works on most networks; strict networks also need a TURN server (`unmute.webrtc.turn-username`, `unmute.webrtc.turn-credential`). |
| `unmute.push.public-key`, `unmute.push.private-key` | VAPID keys for push alerts. If unset, a pair is generated once and kept in the database. |

The contact address shown in the Terms and Privacy policy is in `frontend/src/legal/contact.js`.

Every `POST`/`PUT` must send the `XSRF-TOKEN` cookie's value in an `X-XSRF-TOKEN` header.
