# Krikbuzz Live — System Architecture

## 1. Architecture Goals

Krikbuzz Live is designed around five primary goals:

- Low-latency live cricket updates.
- Reliable recovery of missed delivery events.
- Persistent and consistent match state.
- Secure fan interactions.
- AI-assisted functionality without blocking live score generation.

The current implementation uses a modular monolithic backend with a separate React frontend.

## 2. High-Level Architecture

```mermaid
flowchart TD
    Client[React Web Client]
    REST[REST Controllers]
    Security[Spring Security and JWT]
    WS[Native WebSocket Handlers]
    Services[Application Services]
    Simulator[Scheduled Cricket Simulator]
    Events[After-Commit Event Listener]
    Prediction[Prediction Scoring Service]
    Commentary[Async Commentary Service]
    Moderation[Chat Moderation Service]
    Ask[Ask Match Service]
    Recovery[Commentary Recovery Scheduler]
    DB[(TiDB / MySQL)]
    Gemini[Google Gemini API]
    Groq[Groq API]
    Fallback[Deterministic Commentary]

    Client <-->|HTTPS| REST
    Client <-->|WSS| WS
    REST --> Security
    Security --> Services
    Services --> DB
    Simulator --> DB
    Simulator --> Events
    Events --> WS
    Events --> Prediction
    Events --> Commentary
    Prediction --> DB
    Commentary --> Gemini
    Commentary --> Fallback
    Commentary --> DB
    Recovery --> Commentary
    Services --> Moderation
    Moderation --> Groq
    Moderation --> Gemini
    Services --> Ask
    Ask --> DB
    Ask --> Gemini
```

## 3. Deployment Architecture

```mermaid
flowchart LR
    Browser[Fan Browser]
    Frontend[Render Static Site]
    Backend[Render Docker Web Service]
    Database[(TiDB Cloud)]
    Gemini[Gemini API]
    Groq[Groq API]
    GitHub[GitHub Repository]

    GitHub -->|Deployment| Frontend
    GitHub -->|Deployment| Backend
    Browser -->|HTTPS| Frontend
    Browser <-->|HTTPS and WSS| Backend
    Backend <-->|JDBC over TLS| Database
    Backend -->|HTTPS| Gemini
    Backend -->|HTTPS| Groq
```

### Production URLs

- Frontend: https://krikbuzz-frontend-6zt8.onrender.com/
- Backend: https://krikbuzz-live-dul9.onrender.com/
- Health check: https://krikbuzz-live-dul9.onrender.com/api/health

The database and AI credentials are configured using hosting environment variables.

## 4. Backend Organization

The Spring Boot backend separates responsibilities into:

| Layer         | Responsibility                           |
| ------------- | ---------------------------------------- |
| Controller    | REST API contracts and request handling  |
| Service       | Business logic and orchestration         |
| Repository    | Database access                          |
| Entity        | Persistent domain models                 |
| DTO           | API request and response representations |
| Security      | Authentication and authorization         |
| WebSocket     | Live event publication and replay        |
| Configuration | Application infrastructure               |
| Exception     | Centralized error handling               |

This separation makes business logic easier to test and maintain.

## 5. Database Design

### Entity Relationships

```mermaid
erDiagram
    MATCH ||--o{ BALL : contains
    BALL ||--o| BALL_COMMENTARY : has
    MATCH ||--o{ PREDICTION : receives
    USER ||--o{ PREDICTION : submits
    MATCH ||--o{ CHAT_MESSAGE : contains
    USER ||--o{ CHAT_MESSAGE : sends
```

### Match

Stores match identity and current simulation state.

Important attributes:

- Match ID
- Unique match code
- Match name
- Team names
- Match status
- Current innings
- Current cycle
- Creation timestamp

The public demo match is accessible using the match code `demo`.

### Ball

Stores individual cricket delivery events.

Important attributes:

- Delivery ID
- Match ID
- Sequence number
- Cycle number
- Innings
- Over number
- Ball number
- Batter runs
- Extra runs
- Total runs
- Wicket indicator
- Wicket type
- Legal delivery indicator
- Batter name
- Creation timestamp

A unique constraint on match ID and sequence number prevents duplicate delivery sequences.

A composite index supports match, cycle, innings and over queries.

### Ball Commentary

Stores commentary associated with a delivery.

Important attributes:

- Commentary ID
- Ball ID
- Commentary text
- Source
- Creation timestamp

The ball association is unique, preventing multiple commentary records for the same delivery.

Source values:

- AI
- FALLBACK
- LEGACY

### User

Stores registered fan and administrator accounts, including identity, hashed password and assigned role.

### Prediction

Stores a fan's prediction for a particular match, cycle, innings and over.

A database uniqueness constraint prevents multiple predictions for the same fan and target over.

### Chat Message

Stores accepted fan messages associated with their author and match.

Rejected messages are not intentionally persisted as accepted chat messages.

## 6. Cricket Simulation

The scheduled simulator continuously generates deliveries for the demo match.

The configured simulation interval defaults to approximately 2.5 seconds.

For each delivery:

1. Acquire a database lock on the match.
2. Read the current innings and cycle state.
3. Determine whether an innings transition is required.
4. Generate the delivery outcome.
5. Assign the next sequence number.
6. Persist the delivery.
7. Publish a delivery-saved event.

An innings ends after 120 legal deliveries or ten wickets.

After both innings complete, the simulator advances the match cycle and begins another simulated match.

Illegal deliveries contribute runs where applicable but do not increase the legal delivery count.

The match lock coordinates scheduled simulation and administrator-triggered simulation.

## 7. Scoreboard Calculations

The scoreboard is derived from persisted delivery data for the current cycle and innings.

### Total Runs

Total runs are calculated by summing delivery total runs.

### Wickets

Wickets are calculated by counting recorded wicket events.

### Overs

```text
Completed overs = legal deliveries / 6
Remaining balls = legal deliveries % 6
```

For example, 25 legal deliveries represent 4.1 overs.

Cricket over notation is not a decimal representation of elapsed overs.

### Run Rate

```text
Run rate = total runs × 6 / legal deliveries
```

For example:

```text
23 runs from 25 legal deliveries
Run rate = 23 × 6 / 25
Run rate = 5.52
```

The scoreboard service uses a transactional read to obtain a consistent view of match state and delivery aggregates.

## 8. Real-Time Delivery Pipeline

```mermaid
sequenceDiagram
    participant S as Simulator
    participant D as Database
    participant E as Event Listener
    participant W as WebSocket Publisher
    participant C as Fan Client
    participant A as Commentary Service

    S->>D: Persist delivery
    D-->>S: Transaction committed
    S->>E: After-commit event
    E->>W: Publish delivery
    W-->>C: Live ball event
    E->>A: Schedule asynchronous commentary
    A->>D: Persist commentary when available
```

Delivery events are published after the database transaction commits.

This avoids broadcasting a delivery that has not been successfully persisted.

The commentary pipeline is asynchronous and separate from the immediate delivery publication path.

## 9. WebSocket Reconnection and Replay

The live delivery WebSocket endpoint accepts:

```text
/ws?matchId=demo&since=LAST_RECEIVED_SEQUENCE
```

The sequence number represents the latest delivery received by the client.

### Reconnection Example

```mermaid
sequenceDiagram
    participant C as Client
    participant W as WebSocket Server
    participant D as Database

    W-->>C: Delivery 100
    Note over C,W: Connection interrupted
    Note over D: Deliveries 101, 102 and 103 persisted
    C->>W: Reconnect with since=100
    W->>D: Fetch deliveries with seq greater than 100
    D-->>W: 101, 102, 103 in ascending order
    W-->>C: Delivery 101
    W-->>C: Delivery 102
    W-->>C: Delivery 103
    W-->>C: Live delivery 104
```

The server coordinates replay and live publication using per-connection synchronization.

The frontend tracks received sequence numbers and suppresses duplicate events.

The database is the durable source of truth for missed deliveries.

### Guarantees and Boundaries

The implementation is designed to provide ordered replay and duplicate suppression within its current single-instance architecture.

It does not claim distributed exactly-once delivery.

Large replay backlogs and slow clients require further production hardening.

## 10. Authentication and Authorization

Authentication uses JWT bearer tokens.

### FAN Role

Fans can:

- Submit predictions.
- Submit chat messages.
- Retrieve authenticated chat history.
- Ask supported match questions.

### ADMIN Role

Administrators can manually trigger match simulation.

Public registration creates FAN accounts only.

Passwords are stored using password hashing rather than plaintext.

Public scoreboard, delivery streaming, commentary and leaderboard data can be viewed without signing in.

Protected REST endpoints enforce role-based authorization.

The current chat WebSocket read channel is publicly accessible. Stronger WebSocket authentication and authorization are future security improvements.

## 11. Prediction Lifecycle

```mermaid
flowchart TD
    A[Upcoming over available]
    B[Fan selects run bucket]
    C{Over already started?}
    D[Reject prediction]
    E[Persist prediction]
    F[Over completes]
    G[Calculate actual over runs]
    H[Assign points]
    I[Update leaderboard]

    A --> B
    B --> C
    C -->|Yes| D
    C -->|No| E
    E --> F
    F --> G
    G --> H
    H --> I
```

Prediction buckets:

- 0–5 runs
- 6–10 runs
- 11+ runs

Scoring:

| Outcome                       | Points |
| ----------------------------- | -----: |
| Correct bucket                |     10 |
| Adjacent bucket               |      3 |
| Incorrect non-adjacent bucket |      0 |

Prediction scoring is triggered after delivery persistence when the relevant over is complete.

Leaderboard rankings are derived from stored prediction results.

## 12. AI Commentary Architecture

Commentary generation operates on completed-over batches and innings-ending deliveries.

The AI receives structured match data instead of relying on external cricket knowledge.

```mermaid
flowchart TD
    A[Completed over or innings]
    B[Find deliveries missing commentary]
    C{Gemini available and request allowed?}
    D[Generate AI commentary]
    E{Valid structured response?}
    F[Generate deterministic commentary]
    G[Save AI commentary]
    H[Save fallback commentary]
    I[Expose commentary through REST API]

    A --> B
    B --> C
    C -->|Yes| D
    C -->|No| F
    D --> E
    E -->|Yes| G
    E -->|No| F
    F --> H
    G --> I
    H --> I
```

### AI Response Validation

The service validates:

- JSON response structure.
- Expected delivery sequence numbers.
- Missing and duplicate sequences.
- Commentary presence and length.
- Explicit illegal-delivery wording where applicable.

The prompt instructs the model not to invent player names, shots, statistics or match context.

Structural validation reduces hallucination risks but does not prove that every generated sentence is factually correct.

### Fallback Strategy

When the AI provider is unavailable or quota-limited, deterministic commentary is generated directly from persisted delivery data.

The frontend explicitly identifies AI-generated and rule-based commentary.

A recovery scheduler periodically finds completed overs with missing commentary and backfills them using deterministic generation.

Recovery is intentionally bounded to reduce database and AI resource consumption.

### Quota Management

The Gemini integration uses request pacing, cooldown periods and network timeouts.

These mechanisms reduce repeated requests during provider outages and quota exhaustion.

Quota tracking is currently maintained in memory and is not distributed or persistent across restarts.

Free-tier quotas prevent guaranteed continuous AI-generated commentary for every delivery.

## 13. AI Chat Moderation

```mermaid
flowchart TD
    A[Fan submits message]
    B[Authentication and rate limit]
    C[Groq moderation]
    D{Recognized decision?}
    E[Gemini fallback]
    F{Recognized decision?}
    G{ALLOW or REJECT?}
    H[Persist and broadcast]
    I[HTTP 422 rejection]
    J[HTTP 503 unavailable]

    A --> B
    B --> C
    C --> D
    D -->|Yes| G
    D -->|No| E
    E --> F
    F -->|Yes| G
    F -->|No| J
    G -->|ALLOW| H
    G -->|REJECT| I
```

Groq is the primary moderation provider.

Gemini is used when the primary provider cannot return a recognized decision.

A valid rejection is not overridden by another provider.

The service fails closed when neither provider returns a valid moderation result.

Chat rate limiting restricts each fan to five messages per ten seconds.

Current rate-limit state is maintained in memory and would need distributed storage for horizontal scaling.

## 14. Ask the Match

The Ask Match service identifies supported question categories and obtains answers from stored match data.

Supported categories include:

- Current score
- Wickets
- Overs
- Run rate
- Available batter statistics

Recognized questions can be handled deterministically.

AI-assisted classification supports additional natural-language phrasing when the provider is available.

Unsupported questions and future predictions are declined.

The numerical answer is derived from database records rather than generated freely by the language model.

## 15. Frontend Architecture

The React frontend contains separate components for:

- Authentication and navigation.
- Live match scoreboard.
- Recent deliveries.
- Live commentary.
- Predictions.
- Leaderboard.
- Fan chat.
- Ask the Match.

A dedicated WebSocket integration handles live delivery events and reconnect behaviour.

REST requests provide initial state, scoreboard aggregates and supporting data.

Commentary and leaderboard panels periodically refresh their data.

The interface uses responsive CSS to adapt to desktop and mobile screens.

## 16. Error Handling

| HTTP Status | Meaning                                                                |
| ----------- | ---------------------------------------------------------------------- |
| 400         | Invalid request or business validation failure                         |
| 401 / 403   | Authentication or authorization failure, depending on request handling |
| 404         | Match not found                                                        |
| 422         | Chat message rejected by moderation                                    |
| 429         | Chat rate limit exceeded                                               |
| 503         | Required AI moderation service unavailable                             |

The frontend displays loading, empty and error states where implemented.

AI failures do not intentionally stop the cricket simulator or live scoreboard.

## 17. Testing Strategy

The project uses:

- JUnit 5 unit tests.
- Mockito-based dependency isolation.
- Prediction scoring tests.
- AI moderation fallback tests.
- Commentary validation tests.
- Deterministic commentary tests.
- Python WebSocket load and replay scripts.
- Manual production smoke tests.

The latest recorded targeted backend regression suite contains 42 passing tests.

A local test connected to the cloud database successfully delivered 500 events to 50 concurrent clients without missing, duplicate or out-of-order events.

This result does not establish production performance at large scale.

## 18. Scaling to 100,000 Concurrent Fans

The current application is a single-instance implementation and is not designed to support 100,000 simultaneous fans without architectural changes.

Likely bottlenecks include:

- WebSocket connection memory.
- Synchronous per-client event publication.
- Slow client handling.
- Repeated scoreboard and commentary polling.
- Database aggregate queries.
- AI provider rate limits.
- Single-instance CPU and memory limits.

### Proposed Scaled Architecture

```mermaid
flowchart TD
    Fans[100000 Fan Clients]
    CDN[CDN and Static Assets]
    LB[Load Balancer]
    WS1[WebSocket Gateway 1]
    WS2[WebSocket Gateway 2]
    WS3[WebSocket Gateway N]
    Redis[Redis Pub/Sub]
    Worker[Dedicated Match Simulator]
    Queue[Durable Event Queue]
    AI[AI Worker Pool]
    Cache[Scoreboard Cache]
    DB[(Persistent Database)]

    Fans --> CDN
    Fans --> LB
    LB --> WS1
    LB --> WS2
    LB --> WS3
    Redis --> WS1
    Redis --> WS2
    Redis --> WS3
    Worker --> DB
    Worker --> Queue
    Queue --> Redis
    Queue --> AI
    Queue --> Cache
    AI --> DB
    WS1 --> Cache
    WS2 --> Cache
    WS3 --> Cache
```

Recommended improvements:

1. Separate simulation from WebSocket gateways.
2. Use Redis Pub/Sub for distributed live fan-out.
3. Retain durable delivery events for reconnect recovery.
4. Use a transactional outbox to improve event publication reliability.
5. Cache current scoreboard aggregates.
6. Introduce bounded outbound queues and slow-client handling.
7. Replace unnecessary polling with event-driven updates.
8. Implement distributed rate limiting.
9. Scale AI workers independently.
10. Introduce monitoring, tracing and automated load testing.

Redis Pub/Sub and the scaled architecture above are proposed improvements, not currently deployed functionality.

## 19. Known Trade-offs

| Decision                      | Benefit                                 | Limitation                                       |
| ----------------------------- | --------------------------------------- | ------------------------------------------------ |
| Modular monolith              | Simpler development and deployment      | Limited independent scaling                      |
| Native WebSocket              | Direct control over delivery and replay | Requires custom connection management            |
| Database-backed replay        | Durable recovery                        | Large replays increase database load             |
| Completed-over AI batching    | Reduced AI requests                     | Commentary is delayed until over completion      |
| Deterministic fallback        | Reliable commentary coverage            | Not equivalent to AI-generated commentary        |
| In-memory connection registry | Simple implementation                   | Not shared across backend instances              |
| In-memory rate limiting       | Low implementation overhead             | Resets on restart                                |
| Free-tier infrastructure      | Low deployment cost                     | Cold starts, quotas and availability constraints |

## 20. Current Implementation Boundaries

The application provides a functional deployed match centre with persistent data, real-time delivery streaming, reconnect support, predictions, fan chat and AI-assisted features.

However:

- Continuous AI-generated commentary for every delivery is not guaranteed.
- Multi-instance Redis fan-out is not implemented.
- AI-generated innings summaries are not implemented.
- Production capacity at 100,000 concurrent users has not been demonstrated.
- Uninterrupted free-tier hosting through January 31 is not guaranteed.

These limitations are documented to distinguish implemented functionality from future architecture proposals.
