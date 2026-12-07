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
   Or run `UnmuteApplication` from IntelliJ with JDK 17 or newer.
2. **Frontend** (port 3000), from `frontend/`:
   ```
   npm install
   npm start
   ```
3. Open **http://localhost:3000**. The Vite dev server forwards `/api` calls to the backend.
   If the backend isn't on 8080, start the frontend with `UNMUTE_API=http://localhost:<port>`.

The H2 console is at http://localhost:8080/h2-console (JDBC URL `jdbc:h2:file:~/unmute-db`, user `sa`, no password).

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
| `/session` | Waiting for a companion, then the live timer (Add time asks the companion), then a summary. Audio calling not built yet |
| `/listen` | Companions: go available, pick languages, accept requests |
| `/listen/session/:id` | Companions: the live session; answer requests for more time |
| `/earnings` | Companions: balance, bank account, transfers, and what each session paid |
| `/login`, `/signup` | Accounts for people who want to talk |
| `/listener-login`, `/listener-signup` | Companion (listener) accounts |
| `/account` | Name, email and password (logged in) |
| `/history` | Past sessions (logged in) |
| `/help` | How Unmute works, and where to get urgent help |

## API

| Method | Path | Notes |
|---|---|---|
| `GET` | `/api/auth/csrf` | Sets the `XSRF-TOKEN` cookie |
| `POST` | `/api/auth/signup`, `/api/auth/listener-signup` | Create an account |
| `POST` | `/api/auth/login`, `/api/auth/listener-login` | Start a session (cookie) |
| `GET` / `PUT` | `/api/auth/me` | Current user / update own name and email |
| `PUT` | `/api/auth/password` | Change password (needs the current one) |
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

Every `POST`/`PUT` must send the `XSRF-TOKEN` cookie's value in an `X-XSRF-TOKEN` header.
