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
| `/` | Create Session: pick a language and duration |
| `/payment` | Session details and demo checkout (no payment taken) |
| `/speaker-entry` | Optional display name before joining |
| `/session` | Session timer (audio calling not built yet) |
| `/login`, `/signup` | Speaker accounts |
| `/listener-login`, `/listener-signup` | Listener accounts |
| `/account` | Name and email (logged in) |
| `/history` | Past sessions (logged in; empty until sessions are stored) |
| `/help` | How Unmute works, and where to get urgent help |

## API

| Method | Path | Notes |
|---|---|---|
| `GET` | `/api/auth/csrf` | Sets the `XSRF-TOKEN` cookie |
| `POST` | `/api/auth/signup`, `/api/auth/listener-signup` | Create an account |
| `POST` | `/api/auth/login`, `/api/auth/listener-login` | Start a session (cookie) |
| `GET` / `PUT` | `/api/auth/me` | Current user / update own name and email |
| `POST` | `/api/auth/logout` | End the session |

Every `POST`/`PUT` must send the `XSRF-TOKEN` cookie's value in an `X-XSRF-TOKEN` header.
