# 🏏 Krikbuzz Live

**Cricket. Live. Connected.**

A real-time, AI-assisted cricket match centre built for the AccioJob India AI Open Round 2 Full Stack Developer Challenge.

Krikbuzz Live combines live cricket simulation, WebSocket score updates, reconnect recovery, fan predictions, leaderboards, AI-assisted commentary, match Q&A and AI-moderated fan chat.

## Live Demo

- [Live Application](https://krikbuzz-frontend-6zt8.onrender.com/)
- [Backend Health Check](https://krikbuzz-live-dul9.onrender.com/api/health)
- [GitHub Repository](https://github.com/AadiPawar602/krikbuzz-live)

The application uses simulated cricket data. Visitors can view the live match without signing in and create a FAN account to access interactive features.

## Demo Account for Evaluators

The following dedicated public FAN account is available for testing the deployed application.

| Field    | Value                      |
| -------- | -------------------------- |
| Email    | evaluator@krikbuzz.example |
| Password | KrikbuzzDemo@2026          |
| Role     | FAN                        |

This account allows evaluators to test predictions, leaderboards, fan chat and Ask the Match.

Visitors can also register a new FAN account or view the live scoreboard without signing in.

The demo account is intentionally public and has no administrator privileges. Production administrator credentials and infrastructure secrets are not disclosed.

## Features

| Feature             | Implementation                                            |
| ------------------- | --------------------------------------------------------- |
| Live scoreboard     | Real-time runs, wickets, overs and run rate               |
| Match simulator     | Continuous T20 match simulation                           |
| WebSocket streaming | Live delivery events with increasing sequence numbers     |
| Reconnect recovery  | Replay missed deliveries using the last received sequence |
| Authentication      | JWT authentication with FAN and ADMIN roles               |
| Predictions         | Over-based predictions with submission locking            |
| Leaderboard         | Automatic scoring and fan rankings                        |
| Fan chat            | Real-time messaging with persistent history               |
| AI moderation       | Groq primary provider with Gemini fallback                |
| Live commentary     | Gemini-generated commentary with rule-based fallback      |
| Ask the Match       | Answers grounded in stored match data                     |
| Responsive UI       | Desktop and mobile layouts                                |

## Technology Stack

| Layer                   | Technology                            |
| ----------------------- | ------------------------------------- |
| Frontend                | React 19, Vite, CSS                   |
| Backend                 | Java 21, Spring Boot, Spring Security |
| Authentication          | JWT                                   |
| Database                | MySQL-compatible TiDB Cloud           |
| Persistence             | Spring Data JPA, Hibernate            |
| Real-time communication | Native WebSocket                      |
| AI providers            | Google Gemini, Groq                   |
| Testing                 | JUnit 5, Mockito, Python              |
| Deployment              | Docker, Render, TiDB Cloud            |
| Version control         | Git, GitHub                           |

## Architecture Overview

```mermaid
flowchart TD
    U[React Web Client]
    A[Spring Boot REST API]
    W[Native WebSocket Server]
    S[Cricket Simulator]
    D[(MySQL / TiDB)]
    P[Prediction Scoring]
    C[Commentary Service]
    M[Chat Moderation]
    Q[Ask Match Service]
    G[Google Gemini]
    R[Groq]
    F[Rule-based Commentary]

    U <-->|REST / JWT| A
    U <-->|Live events and replay| W
    S --> D
    S -->|After commit| W
    S --> P
    S --> C
    A --> D
    A --> M
    A --> Q
    P --> D
    C --> G
    C --> F
    C --> D
    M --> R
    M --> G
    Q --> D
    Q --> G
```

## Repository Structure

```text
krikbuzz-live/
├── backend/
│   ├── src/main/java/
│   ├── src/main/resources/
│   ├── src/test/java/
│   ├── .env.example
│   ├── Dockerfile
│   ├── pom.xml
│   └── mvnw.cmd
├── frontend/
│   ├── public/
│   ├── src/
│   ├── .env.example
│   └── package.json
├── scripts/
│   ├── websocket_load_test.py
│   └── websocket_replay_test.py
├── docs/
├── .gitignore
└── README.md
```

## Local Development Setup

### Prerequisites

- Java 21
- Node.js 22.22.0 or a compatible version
- npm
- MySQL 8 or a compatible database
- Git
- Gemini API key
- Groq API key for primary chat moderation
- Python 3 for WebSocket testing scripts

### 1. Clone the repository

```bash
git clone https://github.com/AadiPawar602/krikbuzz-live.git
cd krikbuzz-live
```

### 2. Create the local database

```sql
CREATE DATABASE krikbuzz_db
CHARACTER SET utf8mb4
COLLATE utf8mb4_unicode_ci;
```

### 3. Configure backend environment variables

Refer to `backend/.env.example` for the complete configuration.

For Windows PowerShell:

```powershell
cd backend

$env:DB_URL = "jdbc:mysql://localhost:3306/krikbuzz_db"
$env:DB_USERNAME = "root"

$securePassword = Read-Host "Database password" -AsSecureString
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new("", $securePassword).Password

$secureJwt = Read-Host "Secure JWT secret" -AsSecureString
$env:JWT_SECRET = [System.Net.NetworkCredential]::new("", $secureJwt).Password

$secureGemini = Read-Host "Gemini API key" -AsSecureString
$env:GEMINI_API_KEY = [System.Net.NetworkCredential]::new("", $secureGemini).Password

$secureGroq = Read-Host "Groq API key" -AsSecureString
$env:GROQ_API_KEY = [System.Net.NetworkCredential]::new("", $secureGroq).Password

$env:APP_CORS_ALLOWED_ORIGINS = "http://localhost:5173"
$env:PORT = "8080"
$env:JPA_DDL_AUTO = "update"
$env:SHOW_SQL = "false"
```

Use a strong, randomly generated JWT secret of sufficient length for the configured signing algorithm.

The example environment file is a configuration reference. Environment variables must be supplied to the backend process; Spring Boot does not automatically load arbitrary `.env` files.

Never commit actual credentials.

### 4. Start the backend

```powershell
.\mvnw.cmd spring-boot:run
```

Backend URL:

```text
http://localhost:8080
```

Health check:

```text
GET /api/health
```

Expected response:

```json
{
  "status": "ok"
}
```

The application initializes a demo match if one does not already exist and starts the cricket simulator automatically.

Use a separate local database for development. Do not run a local simulator against the production database.

### 5. Start the frontend

Open a separate terminal from the repository root:

```powershell
cd frontend
npm ci

$env:VITE_API_BASE_URL = "http://localhost:8080"

npm run dev
```

Open:

```text
http://localhost:5173
```

### 6. Build the frontend

```powershell
npm run build
```

Production assets are generated in `frontend/dist`.

## Environment Variables

| Variable                 | Purpose                      |
| ------------------------ | ---------------------------- |
| DB_URL                   | JDBC database connection URL |
| DB_USERNAME              | Database username            |
| DB_PASSWORD              | Database password            |
| JWT_SECRET               | JWT signing secret           |
| JWT_EXPIRATION_MS        | Token expiration duration    |
| GEMINI_API_KEY           | Gemini authentication        |
| GEMINI_MODEL             | Gemini model configuration   |
| GEMINI_BASE_URL          | Gemini API base URL          |
| GROQ_API_KEY             | Groq authentication          |
| GROQ_MODEL               | Groq moderation model        |
| GROQ_BASE_URL            | Groq API base URL            |
| APP_CORS_ALLOWED_ORIGINS | Allowed frontend origins     |
| PORT                     | Backend HTTP port            |
| JPA_DDL_AUTO             | Hibernate schema management  |
| SHOW_SQL                 | SQL logging configuration    |
| VITE_API_BASE_URL        | Frontend backend URL         |

## REST API

The public demo match can be accessed using the match code `demo`.

| Method | Endpoint                        | Access |
| ------ | ------------------------------- | ------ |
| GET    | /api/health                     | Public |
| GET    | /api/time                       | Public |
| POST   | /api/auth/signup                | Public |
| POST   | /api/auth/login                 | Public |
| GET    | /api/matches                    | Public |
| GET    | /api/matches/demo/scoreboard    | Public |
| GET    | /api/matches/demo/balls?since=0 | Public |
| GET    | /api/matches/demo/balls/recent  | Public |
| GET    | /api/matches/demo/commentary    | Public |
| GET    | /api/matches/demo/leaderboard   | Public |
| POST   | /api/matches/demo/predictions   | FAN    |
| GET    | /api/matches/demo/chat          | FAN    |
| POST   | /api/matches/demo/chat          | FAN    |
| POST   | /api/matches/demo/ask           | FAN    |
| POST   | /api/matches/demo/simulate      | ADMIN  |

Protected REST requests require:

```http
Authorization: Bearer YOUR_JWT_TOKEN
```

Public signup creates FAN accounts. ADMIN privileges are not granted through public registration.

## WebSocket Protocol

### Live deliveries

```text
wss://krikbuzz-live-dul9.onrender.com/ws?matchId=demo&since=0
```

Illustrative delivery event:

```json
{
  "type": "ball",
  "seq": 101,
  "innings": 1,
  "cycleNumber": 1,
  "overNumber": 4,
  "ballNumber": 3,
  "batterRuns": 4,
  "extraRuns": 0,
  "totalRuns": 4,
  "wicket": false,
  "legalDelivery": true
}
```

Each delivery is persisted before publication.

When a client reconnects, it supplies its last received sequence number. The server retrieves missed deliveries in ascending sequence order before continuing live streaming.

The frontend also suppresses duplicate delivery events.

### Fan chat

```text
wss://krikbuzz-live-dul9.onrender.com/ws/chat?matchId=demo
```

Chat messages are submitted through the authenticated REST API and broadcast through WebSocket after acceptance.

## Prediction Rules

Fans predict the total runs in an upcoming over:

- 0–5 runs
- 6–10 runs
- 11+ runs

Scoring:

- Correct bucket: 10 points
- Adjacent bucket: 3 points
- Incorrect non-adjacent bucket: 0 points

Predictions are locked once the target over starts. Each fan can submit one prediction per target over, innings and match cycle.

## AI Integration

### Commentary

Gemini receives structured delivery data and generates commentary for completed overs.

The application validates the response structure, sequence numbers and commentary length before persistence.

Commentary generation runs asynchronously to avoid blocking the live score pipeline.

When Gemini is unavailable, quota-limited or returns invalid output, the application generates deterministic commentary from recorded delivery data.

Commentary sources are explicitly identified:

- **AI:** Generated by an AI provider.
- **FALLBACK:** Generated using deterministic rules.
- **LEGACY:** Historical commentary recorded before source tracking.

A recovery scheduler backfills missing commentary without consuming additional AI quota.

### Chat Moderation

Groq is the primary moderation provider, with Gemini as a secondary provider.

The moderation service accepts only recognized ALLOW or REJECT decisions.

Abusive messages are rejected. If neither provider can return a valid moderation decision, message submission fails closed.

Chat requests are also rate-limited to five messages per ten seconds.

### Ask the Match

Match answers are grounded in persisted cricket data.

The service supports questions about current score, wickets, overs, run rate and available batter statistics.

Unsupported questions and future predictions are declined rather than answered using invented statistics.

## Testing

### Production WebSocket Test Results

Both production WebSocket acceptance tests passed on December 27, 2026.

| Metric                       | Verified Result |
| ---------------------------- | --------------: |
| Concurrent WebSocket clients |           50/50 |
| Successful event receptions  |         500/500 |
| Average calibrated latency   |       113.32 ms |
| P95 calibrated latency       |       174.63 ms |
| Conservative maximum latency |       392.84 ms |
| Missed deliveries recovered  |             6/6 |
| Replay duration              |       492.16 ms |
| Sequence gaps                |               0 |
| Duplicate events             |               0 |
| Out-of-order events          |               0 |

**Production load test: PASS**

**Production reconnect and replay test: PASS**

[View detailed production test results and reproduction commands](docs/PRODUCTION_TEST_RESULTS.md).

Latency measurements use server clock calibration and are
subject to the documented clock-stability assumptions.

### Backend regression tests

Run the isolated service tests:

```powershell
cd backend

.\mvnw.cmd "-Dtest=ChatModerationServiceTest,FallbackCommentaryServiceTest,CommentaryGenerationServiceTest,PredictionScoringServiceTest" test
```

Latest recorded targeted regression result: **42 tests passed.**

These tests cover moderation decisions, provider fallback, commentary validation, deterministic commentary and prediction scoring.

Run integration tests only against an isolated test database.

### WebSocket testing

The repository includes:

```text
scripts/websocket_load_test.py
scripts/websocket_replay_test.py
```

Inspect the script arguments using:

```powershell
python .\scripts\websocket_load_test.py --help

python .\scripts\websocket_replay_test.py --help
```

The load test supports concurrent clients and server clock calibration for latency measurement.

A local cloud-database-connected test successfully delivered 500 events across 50 clients, with no missing, duplicate or out-of-order events.

This local test is not a guarantee of production latency or large-scale capacity.

### Production smoke tests

Verified during deployment:

- Backend health and database connectivity.
- Live scoreboard and secure WebSocket connection.
- Valid chat acceptance and abusive chat rejection.
- Commentary persistence and source labels.
- Responsive desktop and mobile layouts.
- Clean Incognito browser session without visible console errors.

## Deployment

The backend is deployed as a Docker-based Render web service.

The frontend is deployed as a Render static site.

TiDB Cloud provides persistent MySQL-compatible database storage.

Production credentials are supplied through hosting environment variables and are not intentionally included in source control.

## Known Limitations and Trade-offs

- The application uses simulated cricket matches, not an external live cricket feed.
- Free-tier AI quotas cannot sustain AI-generated commentary for every delivery continuously. Rule-based commentary preserves coverage but is not equivalent to AI-generated commentary.
- Commentary is generated in completed-over batches rather than immediately after every delivery.
- AI output validation reduces errors but does not guarantee complete semantic accuracy.
- The WebSocket implementation currently uses single-instance in-memory connection management.
- Redis-based multi-instance fan-out is not implemented.
- Free-tier hosting may experience cold starts, resource constraints and interruptions.
- Continuous availability through January 31 is not guaranteed under the current hosting configuration.
- Large-scale production capacity has not been established.
- Advanced bonus features such as push notifications, offline PWA support and voice interaction are not implemented.

## Security

- JWT-based authentication.
- Password hashing.
- Role-based REST authorization.
- Environment-based secret configuration.
- Configurable CORS origins.
- AI moderation with fail-closed behaviour.
- Chat rate limiting.
- Database uniqueness constraints for predictions and delivery sequences.

Further production hardening would include distributed rate limiting, stronger WebSocket authorization, centralized observability and managed secret rotation.

## Future Improvements

- Redis-backed distributed WebSocket fan-out.
- Dedicated event processing and message queues.
- Higher-capacity AI infrastructure.
- Improved commentary factual validation.
- Production monitoring and alerting.
- Horizontal scaling and load balancing.
- AI-generated innings summaries.
- Automated end-to-end browser tests.

## Author

Aditya Vasant Pawar

Built for the AccioJob India AI Open Round 2 Full Stack Developer Challenge.

[GitHub Profile](https://github.com/AadiPawar602)
