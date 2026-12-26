# Krikbuzz Live frontend

React 19 and Vite frontend for the Krikbuzz Live cricket app.

## Run locally

1. Start MySQL and Redis and configure the backend using the variables documented in [`krikbuzz-backend/HELP.md`](../krikbuzz-backend/HELP.md).
2. From `krikbuzz-backend`, run `.\mvnw.cmd spring-boot:run`.
3. From this directory, run `npm install` once and `npm run dev`.
4. Visit `http://localhost:5173`. Sign in to use the FAN or ADMIN workspace. The public demo scorecard is available at `/demo` without signing in.

Vite proxies `/api`, `/ws-stomp`, and `/ws` to the backend at `localhost:8080`.
Set `VITE_API_BASE_URL` when the API is hosted on another origin, and
`VITE_WS_URL` to override the STOMP WebSocket URL.

The Match Centre receives live score events over authenticated STOMP and
refreshes persisted score data. It includes scorecards, over summaries,
commentary, predictions, leaderboard, chat, and grounded match Q&A where the
current role has access. A public demo match is continuously simulated by the
backend when its demo feature and Redis lease are enabled.

## Checks

- `npm run build` creates the production bundle.
- `npm run lint` runs Oxlint; existing hook/style warnings are currently
  reported without failing the command.
