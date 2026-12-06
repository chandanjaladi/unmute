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
| `/session` | Session timer with Add time, end, and a summary (audio calling not built yet) |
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
| `GET` / `POST` | `/api/sessions` | Your session history / start a session |
| `POST` | `/api/sessions/{id}/extend` | Add 5 to 30 minutes |
| `POST` | `/api/sessions/{id}/end` | End it; free if within the first 5 minutes |

Every `POST`/`PUT` must send the `XSRF-TOKEN` cookie's value in an `X-XSRF-TOKEN` header.
