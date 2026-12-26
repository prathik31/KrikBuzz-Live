# Krikbuzz Live

Krikbuzz Live is a full-stack cricket scoring and match experience platform. It combines a React/Vite web interface with a Spring Boot backend for match management, live ball scoring, scorecards, predictions, commentary, chat, match Q&A, and real-time WebSocket updates.

The application supports FAN and ADMIN roles. Fans can follow matches and use fan features; administrators can manage teams, players, matches, deliveries, and live simulations.

## System Overview

```text
React / Vite Web UI
        |
        | REST (/api)
        v
+------------------------------+
| Spring Boot Backend :8080    |
| - JWT authentication         |
| - Match, innings, ball APIs  |
| - Scorecards and analytics   |
| - Predictions and leaderboard|
| - Chat and commentary        |
| - Match Q&A                 |
+------+-----------------------+
       |
       +---- STOMP and raw WebSockets
       |
       +---- Redis ---------------+  Pub/Sub, tickets,
       |                           | chat limits, demo lease
       v
+----------------+       +----------------+
| MySQL          |       | Optional Gemini|
| krikbuzz_live  |       | AI provider    |
+----------------+       +----------------+
```

## Key Features

- User registration and login with JWT authentication
- FAN and ADMIN role-based authorization
- Team and player management
- T20, ODI, and TEST match setup
- Match lifecycle management: create, start, abandon, and complete
- Ball-by-ball scoring, innings scores, batting/bowling scorecards, and over summaries
- Match simulation for T20 and ODI matches
- Live STOMP and native WebSocket delivery feeds
- Redis-backed WebSocket tickets and cross-instance event forwarding
- Fan predictions for upcoming overs with lock and scoring logic
- Match leaderboards
- Moderated live match chat
- AI-assisted commentary with a deterministic fallback
- Grounded match Q&A based on persisted match data
- Public, read-only demo match API
- Analytics dashboard with match and scoring summaries
- Match replay and live score refresh

## Repository Structure

```text
KrikBuzz-Live/
├── krikbuzz-backend/            # Java 17 / Spring Boot backend
│   ├── src/main/java/com/krikbuzz/
│   │   ├── assistant/           # Grounded match Q&A
│   │   ├── auth/                # Signup, login, JWT, WebSocket tickets
│   │   ├── ball/                # Delivery records and scorecards
│   │   ├── chat/                # Match chat and moderation
│   │   ├── commentary/          # Commentary generation
│   │   ├── config/              # Security, Redis, scheduling, WebSockets
│   │   ├── demo/                # Public demo match orchestration
│   │   ├── innings/             # Innings and innings scores
│   │   ├── match/               # Match API, scoring, replay, simulation
│   │   ├── player/              # Player management
│   │   ├── prediction/          # Predictions and leaderboard
│   │   ├── team/                # Team management
│   │   └── scoring/            # Cricket scoring rules
│   ├── src/main/resources/
│   ├── src/test/java/
│   └── pom.xml
├── krikbuzz-frontend/           # React 19 / Vite frontend
│   ├── src/
│   │   ├── api/                 # Axios API client
│   │   ├── auth/                # Authentication state
│   │   ├── components/          # Layout and reusable UI
│   │   ├── hooks/               # Shared data hooks
│   │   └── pages/               # Dashboard and feature pages
│   ├── package.json
│   └── vite.config.js
└── README.md
```

## Components

| Component | Technology | Default |
|---|---|---|
| Web UI | React 19, Vite 8, Tailwind CSS 4, Recharts | `http://localhost:5173` |
| Backend API | Java 17, Spring Boot 4.2.1 | `http://localhost:8080` |
| Database | MySQL | `localhost:3306/krikbuzz_live` |
| Cache and events | Redis | `localhost:6379` |
| REST prefix | Spring MVC | `/api` |
| STOMP WebSocket | Spring WebSocket + STOMP | `/ws-stomp` |
| Raw delivery WebSocket | Spring WebSocket | `/ws` |
| AI provider | Gemini-compatible REST provider | Optional |

## Prerequisites

- Windows 10/11, macOS, or Linux
- Java 17 or newer
- Maven 3.9+ or the included Maven wrapper
- Node.js 18+ and npm
- MySQL 8+
- Redis 7+ (required for tickets, chat limits, pub/sub, and demo coordination)
- Optional: a Gemini API key for chat moderation and AI commentary

## Local Setup

### 1. Create the MySQL database

Create the schema used by the backend:

```sql
CREATE DATABASE krikbuzz_live;
```

The backend uses JPA schema updates by default. Hibernate can create or update cricket and application tables at startup.

For a local deployment, the default configuration is:

- URL: `jdbc:mysql://localhost:3306/krikbuzz_live`
- Username: `root`
- Password: `1234`

Change these values before sharing or deploying the application.

### 2. Start Redis

Start Redis locally on port `6379`. Redis is required for:

- Single-use WebSocket tickets
- Chat rate limits
- Cross-instance Redis Pub/Sub event fanout
- Coordinated public demo simulation

### 3. Configure the backend

Use environment variables or update `krikbuzz-backend/src/main/resources/application.properties` for local development.

Common Spring environment variables:

| Variable | Purpose | Default |
|---|---|---|
| `SERVER_PORT` | Backend HTTP port | `8080` |
| `SPRING_DATASOURCE_URL` | MySQL JDBC URL | `jdbc:mysql://localhost:3306/krikbuzz_live` |
| `SPRING_DATASOURCE_USERNAME` | MySQL username | `root` |
| `SPRING_DATASOURCE_PASSWORD` | MySQL password | `1234` |
| `SPRING_DATA_REDIS_HOST` | Redis host | `localhost` |
| `SPRING_DATA_REDIS_PORT` | Redis port | `6379` |
| `SPRING_DATA_REDIS_PASSWORD` | Redis password | Empty |
| `JWT_SECRET` | Base64-encoded signing key containing at least 32 random bytes | Required for stable/authenticated deployments |
| `JWT_EXPIRATION_MS` | JWT lifetime in milliseconds | `3600000` |
| `AI_GEMINI_API_KEY` | Optional Gemini API key | Empty |
| `AI_GEMINI_MODEL` | Commentary/moderation model | `gemini-2.5-flash` |
| `KRIKBUZZ_ALLOWED_ORIGINS` | Comma-separated browser origins | Local Vite origins |
| `KRIKBUZZ_DEMO_ENABLED` | Enable demo match orchestration | `false` |
| `KRIKBUZZ_REDIS_PUBSUB_ENABLED` | Enable Redis event forwarding | `true` |

PowerShell example:

```powershell
$env:SPRING_DATASOURCE_PASSWORD = "your-mysql-password"
$env:JWT_SECRET = "replace-with-a-base64-secret-of-at-least-32-random-bytes"
$env:SPRING_DATA_REDIS_HOST = "localhost"
$env:SPRING_DATA_REDIS_PORT = "6379"
```

Generate a separate Base64 key for JWT signing and keep it stable across restarts and backend instances.

If a key or password has already been committed to source control, rotate it before deployment.

### 4. Start the backend

```powershell
cd krikbuzz-backend
.\mvnw.cmd spring-boot:run
```

Verify the backend:

```powershell
curl http://localhost:8080/api/health
```

Expected response:

```json
{"status":"UP"}
```

### 5. Start the frontend

```powershell
cd krikbuzz-frontend
npm install
npm run dev
```

Open `http://localhost:5173`.

Vite proxies `/api`, `/ws-stomp`, and `/ws` to `http://localhost:8080` or `ws://localhost:8080` when no frontend override is configured.

### Frontend environment variables

| Variable | Purpose |
|---|---|
| `VITE_API_BASE_URL` | REST API origin or base path |
| `VITE_WS_URL` | STOMP WebSocket URL |

Example:

```powershell
$env:VITE_API_BASE_URL = "http://localhost:8080"
$env:VITE_WS_URL = "ws://localhost:8080/ws-stomp"
npm run dev
```

## Authentication and Roles

The signup endpoint creates a FAN account.

```text
POST /api/auth/signup
POST /api/auth/login
POST /api/auth/ws-ticket
GET  /api/health
```

Send the login response token on protected requests:

```text
Authorization: Bearer <token>
```

To make an existing account an administrator:

```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'admin@example.com';
```

## Core API Routes

| Area | Methods | Example routes |
|---|---|---|
| Authentication | `POST` | `/api/auth/signup`, `/api/auth/login`, `/api/auth/ws-ticket` |
| Teams | `GET`, `POST`, `PUT`, `DELETE` | `/api/teams`, `/api/teams/{id}` |
| Players | `GET`, `POST`, `PUT`, `DELETE` | `/api/players`, `/api/teams/{teamId}/players` |
| Matches | `GET`, `POST`, `PUT`, `DELETE` | `/api/matches`, `/api/matches/live`, `/api/matches/{id}` |
| Match control | `POST` | `/api/matches/{id}/start`, `/api/matches/{id}/abandon` |
| Innings and balls | `GET`, `POST` | `/api/innings/{id}/balls`, `/api/innings/{id}/score` |
| Scorecards | `GET` | `/api/matches/{id}/scorecard`, `/api/matches/{id}/overs` |
| Replay | `GET` | `/api/matches/{id}/balls?since={seq}` |
| Simulation | `POST`, `GET` | `/api/matches/{id}/simulate`, `/api/matches/{id}/simulation/status` |
| Predictions | `POST`, `GET` | `/api/matches/{id}/predictions`, `/api/matches/{id}/leaderboard` |
| Chat and commentary | `GET`, `POST` | `/api/matches/{id}/chat`, `/api/matches/{id}/commentary` |
| Match Q&A | `POST` | `/api/matches/{id}/ask` |
| Public demo | `GET` | `/api/matches/demo`, `/api/matches/demo/**` |

Cricket reads require a valid bearer token except the public demo routes. Match management and delivery recording are restricted to ADMIN accounts.

## Live Match Delivery

### STOMP

Connect to `/ws-stomp` and subscribe to:

```text
/topic/matches/{matchId}
```

Include authentication in the STOMP CONNECT frame according to the backend ticket/interceptor configuration.

### Raw WebSocket

Use the authenticated flow:

1. Call `POST /api/auth/ws-ticket`.
2. Open `/ws?matchId={id}&since={seq}`.
3. Provide the short-lived ticket through the `krikbuzz.raw.v1` WebSocket subprotocol.

The raw feed first returns persisted replay records, then live deliveries. A sequence cursor allows clients to reconnect and recover missed deliveries from MySQL.

Use `wss://` in production and ensure production proxies do not log WebSocket subprotocol headers.

## Match and Simulation Workflow

1. Sign in as an ADMIN.
2. Create two teams.
3. Create players for both teams.
4. Create a match with two team IDs, toss details, match type, total overs, and venue.
5. Start the match.
6. Record deliveries manually or start the T20/ODI simulator.

Example match request:

```json
{
  "matchName": "Krikbuzz Final",
  "teamAId": 1,
  "teamBId": 2,
  "venue": "City Ground",
  "matchType": "T20",
  "totalOvers": 20,
  "tossWinnerId": 1,
  "tossDecision": "BAT",
  "scheduledAt": "2026-12-22T18:00:00"
}
```

Example delivery request:

```json
{
  "strikerId": 1,
  "nonStrikerId": 2,
  "bowlerId": 12,
  "batsmanRuns": 1,
  "extraRuns": 0,
  "extraType": "NONE",
  "wicketType": "NONE",
  "wicketPlayerId": null,
  "commentary": "Worked away for a single"
}
```

T20 and ODI support limited-overs completion rules and simulation. TEST matches can store and progress through innings, but Test-match result rules and simulation are not implemented.

## Fan Features

- Predictions are unique per FAN, match, innings, and over.
- An over locks when its first delivery is recorded.
- Completed overs are scored from recorded delivery totals.
- Chat is limited to five messages per user and match in a rolling ten-second window.
- Chat moderation fails closed when the configured provider is unavailable.
- Commentary uses Gemini when available and deterministic delivery facts as a fallback.
- Match Q&A is calculated from persisted match records; unsupported questions receive a not-enough-data response.

## Development Commands

### Backend

```powershell
cd krikbuzz-backend
.\mvnw.cmd clean test
.\mvnw.cmd clean package
.\mvnw.cmd spring-boot:run
```

### Frontend

```powershell
cd krikbuzz-frontend
npm run dev
npm run build
npm run lint
npm run preview
```

`npm run lint` runs Oxlint. `npm run build` creates the production bundle in `krikbuzz-frontend/dist`.

## Tests

The backend includes focused tests for:

- Authentication and JWT WebSocket security
- Match, innings, and ball replay services
- Cricket scoring and match simulation
- Predictions and leaderboard scoring
- Chat moderation and rate limiting
- Commentary generation
- Match Q&A
- STOMP and raw WebSocket delivery
- Team and player operations

Run all backend tests with:

```powershell
cd krikbuzz-backend
.\mvnw.cmd test
```

## Deployment Notes

- Use HTTPS and a secret manager for production credentials.
- Set `JPA_DDL_AUTO=validate` after a managed database schema is provisioned.
- Share MySQL and Redis across backend instances.
- Use the same JWT secret across backend instances that validate the same tokens.
- Configure an explicit browser-origin allow-list.
- Use `wss://` for production WebSockets.
- Redis Pub/Sub is non-durable; clients recover missed deliveries through MySQL replay cursors.
- Redis loss disables Redis-dependent operations until the service recovers.
- The repository includes no measured capacity guarantee for a specific user or connection volume.

## Troubleshooting

### Backend cannot connect to MySQL

- Verify MySQL is listening on port `3306`.
- Verify that `krikbuzz_live` exists.
- Check `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD`.
- Ensure the MySQL driver and JDBC URL are reachable.

### Redis features are unavailable

- Verify Redis is running on the configured host and port.
- Check `SPRING_DATA_REDIS_PASSWORD`.
- Redis is required for ticket issuance, chat limiting, demo leases, and Pub/Sub.

### Frontend cannot reach the backend

- Confirm Spring Boot is running on port `8080`.
- Confirm `VITE_API_BASE_URL` and `VITE_WS_URL`, if set.
- Use the Vite proxy while developing from `localhost:5173`.

### Authentication fails

- Sign in again and verify the bearer token is attached.
- Keep `JWT_SECRET` stable across backend restarts and instances.
- Update an account role in MySQL if an ADMIN account is required.

### AI commentary or moderation is unavailable

- Verify `AI_GEMINI_API_KEY` and `AI_GEMINI_MODEL`.
- Commentary falls back to deterministic delivery facts.
- Chat moderation fails closed when its provider is unavailable.

### Port conflicts

On Windows, identify a process using a port:

```powershell
netstat -ano | findstr :8080
netstat -ano | findstr :5173
```

Stop only the intended process after confirming the PID.

## Security Notes

- Never commit database passwords, JWT keys, or AI provider keys.
- Rotate secrets that have already been exposed.
- Use a secret manager and environment variables in deployed environments.
- Restrict MySQL and Redis network access.
- Use least-privilege database credentials.
- Keep CORS and WebSocket origin allow-lists narrow.
- Use HTTPS/WSS and protect Redis-backed and bearer-token operations behind appropriate infrastructure controls.
