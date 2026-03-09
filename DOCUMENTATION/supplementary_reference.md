# Supplementary Reference — Architecture, API, and Tests

**Companion to:** `code_review_guide.md`
**Project Santana** · Full Codebase

---

## 1. Request Lifecycle Diagrams

### Local Backend — Tuning request flow

Every tuning HTTP request flows through the same layered path:

```mermaid
sequenceDiagram
    participant Browser as index.html (JS)
    participant Controller as TuningController
    participant TuningSvc as TuningService
    participant LogSvc as SkeletonLogService
    participant Repository as SkeletonLogRepository
    participant DB as Local MySQL (Docker)

    Browser->>Controller: POST /api/tuning/start
    Note over Controller: Deserializes JSON body → TuningRequest record
    Controller->>TuningSvc: tuningService.start(targetHz, stringIndex, ...)
    Note over TuningSvc: Creates TuningState(ACTIVE), stores in volatile field
    TuningSvc-->>Controller: returns TuningState
    Controller->>LogSvc: logService.createLog("pi-001", "Tuning Started...")
    LogSvc->>Repository: repository.save(new SkeletonLog(...))
    Repository->>DB: INSERT INTO skeleton_log (device_id, message, synced) VALUES (?, ?, ?)
    DB-->>Repository: returns generated ID
    Repository-->>LogSvc: returns saved SkeletonLog
    LogSvc-->>Controller: returns saved SkeletonLog
    Note over Controller: Serializes TuningState → JSON
    Controller-->>Browser: 200 OK + { "status": "ACTIVE", ... }
```

### Log Sync — Pi to Cloud

The `LogSyncScheduler` runs every 30 seconds and pushes unsynced logs to the remote backend:

```mermaid
sequenceDiagram
    participant Scheduler as LogSyncScheduler
    participant LocalRepo as SkeletonLogRepository
    participant LocalDB as Local MySQL
    participant RemoteAPI as Remote Backend
    participant RemoteDB as Remote MySQL

    Scheduler->>LocalRepo: findBySyncedFalse()
    LocalRepo->>LocalDB: SELECT * FROM skeleton_log WHERE synced = false
    LocalDB-->>LocalRepo: List#60;SkeletonLog#62;
    loop For each unsynced log
        Scheduler->>RemoteAPI: POST /api/logs/sync #123; deviceId, message #125;
        RemoteAPI->>RemoteDB: INSERT INTO device_log #40;...#41;
        RemoteDB-->>RemoteAPI: saved DeviceLog
        RemoteAPI-->>Scheduler: 200 OK
        Scheduler->>LocalRepo: log.setSynced#40;true#41;#59; repo.save#40;log#41;
        LocalRepo->>LocalDB: UPDATE skeleton_log SET synced=true, synced_at=NOW#40;#41; WHERE id=?
    end
```

### How Spring Boot auto-wiring works (Local Backend)

```mermaid
graph TD
    A["@SpringBootApplication + @EnableScheduling<br/>scans com.santana.localbackend.*"] --> B["Finds @RestController classes<br/>(TuningController, SkeletonLogController, PresetController)"]
    A --> C["Finds @Service classes<br/>(TuningService, SkeletonLogService, PresetService, LogSyncScheduler)"]
    A --> D["Finds @Repository interfaces<br/>(SkeletonLogRepository, PresetRepository)"]
    
    B --> E["TuningController needs TuningService + SkeletonLogService"]
    B --> E2["PresetController needs PresetService"]
    C --> F["SkeletonLogService needs SkeletonLogRepository"]
    C --> F2["PresetService needs PresetRepository"]
    C --> F3["LogSyncScheduler needs SkeletonLogRepository + @Value remote.base-url"]
    D --> G["Spring generates JPA implementations at runtime"]
    
    G --> F
    G --> F2
    G --> F3
    F --> E
    F2 --> E2
    
    style A fill:#2a1a2e,color:#e0e0e0
    style B fill:#1a1a2e,color:#e94560
    style C fill:#1a1a2e,color:#4caf50
    style D fill:#1a1a2e,color:#ffc107
```

---

## 2. Infrastructure — How Everything Connects

### Two deployment environments

```
┌──────────────────────────────────────────────────────────────────────────┐
│                     Raspberry Pi 5 (Edge)                                │
│                                                                          │
│  docker-compose.yml          application.properties (local)              │
│  ┌──────────────────┐        ┌──────────────────────────┐                │
│  │ santana-local-db  │        │ server.port=8081          │               │
│  │ mysql:8.0         │◄──────►│ jdbc:mysql://localhost    │               │
│  │ port 3306:3306    │        │   :3306/santana           │               │
│  │ user: santana     │        │ remote.base-url=          │               │
│  │ init.sql ─────────│────┐   │   http://<VM_IP>:8080     │               │
│  └──────────────────┘    │   └──────────────────────────┘                │
│                          │                                               │
│                          ▼                                               │
│  database/init.sql                                                       │
│  ┌──────────────────┐     embedded/note-control/                         │
│  │ CREATE TABLE      │     ┌─────────────────────────────┐               │
│  │  preset           │     │ yin_pitch.py (pitch detect)  │              │
│  │  skeleton_log     │     │ FreqToNote.py (note mapping) │              │
│  │  device_log       │     │ pid.py + pwm_motor.py       │              │
│  └──────────────────┘     └─────────────────────────────┘               │
└──────────────────────────────────────────────────────────────────────────┘
          │                                      
          │  LogSyncScheduler (every 30s)        
          │  POST /api/logs/sync                 
          ▼                                      
┌──────────────────────────────────────────────────────────────────────────┐
│                     Remote Linux VM (Cloud)                               │
│                                                                          │
│  docker-compose.remote.yml   application.properties (remote)             │
│  ┌──────────────────┐        ┌──────────────────────────┐                │
│  │ santana-db        │        │ server.port=8080          │               │
│  │ mysql:8.0         │◄──────►│ jdbc:mysql://db:3306      │               │
│  │ port 3307:3306    │        │   /santana                │               │
│  │ user: root        │        │ ddl-auto=none             │               │
│  │ init.remote.sql ──│────┐   └──────────────────────────┘               │
│  └──────────────────┘    │                                               │
│                          ▼                                               │
│  database/init.remote.sql                                                │
│  ┌──────────────────┐                                                    │
│  │ Same 3 tables     │                                                   │
│  │ + Seed data:      │                                                   │
│  │   E Standard      │                                                   │
│  │   Drop D          │                                                   │
│  └──────────────────┘                                                    │
└──────────────────────────────────────────────────────────────────────────┘
```

### Startup sequences

**Local Pi:**
1. `docker compose up -d` starts the `santana-local-db` MySQL container (port 3306)
2. On **first run only**, MySQL executes `init.sql` (creates three tables: `preset`, `skeleton_log`, `device_log`)
3. Data persists in the `local-db-data` named volume across restarts
4. `cd embedded/backend && ./gradlew bootRun` starts Spring Boot on port **8081**
5. Hibernate validates entity ↔ table mappings (`ddl-auto=validate`)
6. `LogSyncScheduler` begins its 30-second sync loop

**Remote VM:**
1. `docker compose -f docker-compose.remote.yml up -d` starts both containers
2. MySQL (`santana-db`) executes `init.remote.sql` — creates tables AND inserts seed presets
3. The `santana-api` container runs `gradle bootRun` on port **8080** once `db` is ready
4. Spring Boot connects to `db:3306` via Docker internal networking

### Key detail: Timestamps

The `created_at` column uses `DEFAULT CURRENT_TIMESTAMP` — meaning **MySQL's server clock** sets the time, not Java. The `TZ: "America/Chicago"` env var in the local `docker-compose.yml` ensures timestamps are in Central Time.

In both `SkeletonLog.java` and `DeviceLog.java`, the `createdAt` field is marked `insertable = false, updatable = false`, so Java never writes to it.

---

## 3. REST API Quick-Reference

### Local Backend (port 8081)

| Method | Path | Request Body | Response | Status |
|---|---|---|---|---|
| `POST` | `/api/tuning/start` | `{ "targetHz": 110.0, "stringIndex": 1, "presetName": "E Standard", "stringLabel": "A" }` | `TuningState` JSON | 200 |
| `POST` | `/api/tuning/stop` | `{}` (empty) | `TuningState` JSON | 200 |
| `GET` | `/api/tuning/state` | — | `TuningState` JSON | 200 |
| `POST` | `/api/skeleton/logs` | `{ "deviceId": "pi-001", "message": "..." }` | `SkeletonLog` JSON | 201 |
| `GET` | `/api/skeleton/logs` | — | `SkeletonLog[]` array | 200 |
| `GET` | `/api/presets` | — | `Preset[]` array | 200 |
| `GET` | `/api/presets/{id}` | — | `Preset` JSON | 200 |
| `GET` | `/api/presets/name/{name}` | — | `Preset` JSON | 200 |

### Remote Backend (port 8080)

| Method | Path | Request Body | Response | Status |
|---|---|---|---|---|
| `POST` | `/api/logs/sync` | `{ "deviceId": "pi-001", "message": "..." }` | `DeviceLog` JSON | 200 |
| `POST` | `/api/logs/sync` | `{}` or missing fields | — | 400 |

### Response shapes

**TuningState:**
```json
{
  "status": "ACTIVE",
  "targetHz": 110.0,
  "stringIndex": 1,
  "stringLabel": "A",
  "presetName": "E Standard",
  "message": "Tuning A to 110.0 Hz (E Standard)"
}
```

**SkeletonLog:**
```json
{
  "id": 7,
  "deviceId": "pi-001",
  "message": "Tuning Started: E Standard / String A / 110.0 Hz",
  "synced": false,
  "createdAt": "2026-03-01T18:30:00.000+00:00",
  "syncedAt": null
}
```

**Preset:**
```json
{
  "id": 1,
  "name": "E Standard",
  "stringE2": 82.41,
  "stringA": 110.00,
  "stringD": 146.83,
  "stringG": 196.00,
  "stringB": 246.94,
  "stringE4": 329.63
}
```

**DeviceLog (remote):**
```json
{
  "id": 3,
  "deviceId": "pi-001",
  "message": "Tuning Started: E Standard / String A / 110.0 Hz",
  "synced": false,
  "createdAt": "2026-03-01T18:30:05",
  "syncedAt": null
}
```

---

## 4. End-to-End Trace: "What happens when I click Tune?"

Here's the exact sequence from button click to database write:

### Step 1 — User clicks [Tune] in the browser

```
index.html  →  $tuneBtn.addEventListener("click", startTuning)
```

### Step 2 — JavaScript builds the request

```
startTuning() reads selectedPresetIndex and selectedStringIndex,
builds { targetHz: 110.0, stringIndex: 1, presetName: "E Standard", stringLabel: "A" },
calls apiPost("/api/tuning/start", body)
```

### Step 3 — Browser sends HTTP POST

```
POST /api/tuning/start HTTP/1.1
Content-Type: application/json
{ "targetHz": 110.0, "stringIndex": 1, "presetName": "E Standard", "stringLabel": "A" }
```

### Step 4 — Spring Boot routes to TuningController

```
TuningController.java  →  @PostMapping("/start") matches the request
                           @RequestBody TuningRequest deserializes the JSON into a Java record
```

### Step 5 — Controller calls TuningService

```
tuningService.start(110.0, 1, "A", "E Standard")
→  Creates new TuningState(ACTIVE, 110.0, 1, "A", "E Standard",
     "Tuning A to 110.0 Hz (E Standard)")
→  Stores in volatile currentState field
```

### Step 6 — Controller calls SkeletonLogService (side effect)

```
logService.createLog("pi-001", "Tuning Started: E Standard / String A / 110.0 Hz")
→  new SkeletonLog("pi-001", "Tuning Started: ...")
→  repository.save(log)
```

### Step 7 — JPA generates and executes SQL

```
JPA (auto-generated)  →  INSERT INTO skeleton_log (device_id, message, synced) VALUES ('pi-001', 'Tuning Started: ...', false)
MySQL                 →  Auto-generates id (e.g. 7), sets created_at = CURRENT_TIMESTAMP
```

### Step 8 — Response flows back up

```
return ResponseEntity.ok(state)  // returns TuningState, not the log
Spring Boot serializes TuningState to JSON, sends 200 OK
```

### Step 9 — JavaScript handles the response

```
setTuningState("active", state.message)  // Updates status banner
logsLoaded = false                       // Invalidate log cache
startPollingState()                      // Starts 2-second poll of GET /state
```

### Step 10 — Poller runs until tuning stops

```
Every 2 seconds: GET /api/tuning/state
If status !== "ACTIVE" → clearInterval → stop polling
```

### Step 11 — Later: LogSyncScheduler syncs to cloud

```
Every 30 seconds:
→  findBySyncedFalse() finds the new log
→  POST /api/logs/sync to remote backend
→  On success: mark synced=true, set synced_at
```

---

## 5. Test Suite Walkthrough

### 5.1 Local Backend Tests (Java — JUnit 5 + Mockito + MockMvc)

**Location:** `embedded/backend/src/test/java/com/santana/localbackend/`

**Test profile** (`application-test.properties`):

```properties
spring.datasource.url=jdbc:h2:mem:santana;DB_CLOSE_DELAY=-1   # In-memory H2 database (not MySQL)
spring.datasource.driver-class-name=org.h2.Driver
spring.datasource.username=sa
spring.datasource.password=
spring.jpa.hibernate.ddl-auto=create-drop                      # Create tables on startup, drop on shutdown
spring.jpa.database-platform=org.hibernate.dialect.H2Dialect
```

> **Why H2?** Tests should not require Docker or a real database. H2 runs entirely in memory — it creates tables from the JPA annotations, runs the test, then throws everything away.

#### `TuningStateTest` — 5 tests (Plain JUnit 5)

Tests the `TuningState` POJO in complete isolation. No Spring context, no database.

```java
class TuningStateTest {
    @Test void defaultConstructor_setsIdleStatus()        // new TuningState() → IDLE, zeros, nulls
    @Test void parameterizedConstructor_setsAllFields()   // All-args → all fields correct
    @Test void idleFactory_returnsIdleStateWithMessage()  // TuningState.idle("msg") → IDLE + msg
    @Test void settersUpdateFields()                      // Each setter modifies its getter
    @Test void statusEnum_containsExpectedValues()        // IDLE, ACTIVE, ERROR exist
}
```

#### `TuningServiceTest` — 13 tests (Plain JUnit 5)

Creates a fresh `TuningService` in `@BeforeEach`. Tests state transitions.

```java
@BeforeEach void setUp() { service = new TuningService(); }  // Fresh instance per test

@Test void initialState_isIdle()                          // getState() → IDLE
@Test void start_setsActiveStatus()                       // start() → ACTIVE
@Test void start_setsTargetHz()                           // targetHz stored correctly
@Test void start_setsStringFields()                       // stringIndex, stringLabel, presetName
@Test void start_formatsMessageCorrectly()                // "Tuning E4 to 329.6 Hz (E Standard)"
@Test void start_updatesGetState()                        // getState() reflects start()
@Test void start_withDropDPreset()                        // Drop D preset message format
@Test void stop_returnsIdleStatus()                       // stop() → IDLE
@Test void stop_setsStoppedMessage()                      // "Tuning stopped by user."
@Test void stop_updatesGetState()                         // getState() reflects stop()
@Test void stop_whenAlreadyIdle_remainsIdle()             // Double-stop doesn't crash
@Test void multipleStartStop_cyclesCorrectly()            // start → stop → start → stop
@Test void consecutiveStarts_overwriteState()             // start → start (no stop needed)
```

#### `SkeletonLogServiceTest` — 7 tests (Mockito)

Uses `@ExtendWith(MockitoExtension.class)` with a mocked `SkeletonLogRepository`.

```java
@Mock private SkeletonLogRepository repository;
@InjectMocks private SkeletonLogService service;

@Test void createLog_persistsToDatabase()                 // verify repository.save() was called
@Test void createLog_defaultsSyncedToFalse()              // synced = false
@Test void getAllLogs_returnsEmptyListInitially()          // empty list from mock
@Test void getAllLogs_returnsAllPersistedLogs()            // returns 3 logs from mock
@Test void createLog_assignsGeneratedId()                 // two saves → different IDs
@Test void createLog_withDifferentDeviceIds_persistsCorrectly()  // multiple devices
@Test void createLog_withLongMessage_persistsCorrectly()  // 500-char message
```

#### `TuningControllerTest` — 7 tests (`@SpringBootTest` + MockMvc)

Boots the full Spring context but mocks both services.

```java
@SpringBootTest
@ActiveProfiles("test")
class TuningControllerTest {
    @MockitoBean private TuningService tuningService;
    @MockitoBean private SkeletonLogService logService;

    @Test void start_returns200WithActiveState()          // POST → 200 + full ACTIVE JSON
    @Test void start_createsLogEntry()                    // verify logService.createLog called
    @Test void stop_returns200WithIdleState()             // POST → 200 + IDLE JSON
    @Test void stop_createsLogEntry()                     // verify "Tuning Stopped by user" logged
    @Test void state_returns200WithCurrentState()         // GET → 200 + current state
    @Test void state_returnsActiveWhenTuning()            // GET during tuning → ACTIVE + targetHz
    @Test void state_doesNotCreateLogEntry()              // GET → no logService interactions
}
```

> **Why mock the services?** Controller tests should only test the HTTP layer: correct routing, JSON serialization, status codes. The service logic is tested separately.

#### `SkeletonLogControllerTest` — 4 tests (`@SpringBootTest` + MockMvc)

```java
@Test void createLog_returns201WithSavedLog()             // POST → 201 CREATED + full JSON
@Test void createLog_callsServiceWithCorrectArgs()        // verify correct deviceId + message
@Test void getAllLogs_returnsEmptyArray()                  // GET → []
@Test void getAllLogs_returnsList()                        // GET → [{id:1, ...}, {id:2, ...}]
```

**Running local backend tests:**

```bash
cd embedded/backend
./gradlew clean test
# Report: build/reports/tests/test/index.html
```

---

### 5.2 Remote Backend Tests (Java)

**Location:** `embedded/remote-backend/src/test/java/com/example/demo/`

Currently minimal — one context load test:

```java
@SpringBootTest
class DemoApplicationTests {
    @Test void contextLoads() {}                  // Verifies Spring context starts without errors
}
```

---

### 5.3 Python Tests — Note Control

**Location:** `embedded/note-control/`

#### `test_yin.py` — YIN pitch detection (unittest)

```python
class TestYINPitch(unittest.TestCase):
    def setUp(self):
        self.sample_rate = 8000
        self.duration = 0.5

    def test_pure_sine(self):       # 110 Hz sine → detected within ±1 Hz, confidence > 0.9
    def test_with_noise(self):      # 110 Hz + 5% noise → still detected within ±1 Hz
    def test_with_harmonics(self):  # Fundamental + 2nd + 3rd harmonics → correct fundamental
    def test_low_e_string(self):    # 82.41 Hz (low E) → detected within ±1 Hz
```

#### `TestFreqToNote.py` — Frequency-to-note mapping (unittest)

```python
class TestFreqToNote(unittest.TestCase):
    # Edge cases
    def testLowConfidence(self):    # confidence 0.5 → "confidence too low, play string"
    def testFreqTooLow(self):       # 50 Hz → "input freq out of bounds"
    def testFreqTooHigh(self):      # 500 Hz → "input freq out of bounds"

    # Tuning accuracy
    def testInTuneE2(self):         # 82.45 Hz → ("E2", "in_tune")
    def testFlatA2(self):           # 108.9 Hz → ("A2", "flat")
    def testSharpG3(self):          # 197.8 Hz → ("G3", "sharp")
```

#### `run_control_tests.py` — PID controller + motor (assert-based)

```python
def pid_p_test():           # Proportional gain: error * kp → correct output
def pid_i_test():           # Integral gain: accumulated error over time
def pid_d_test():           # Derivative gain: rate of change of error
def pwm_motor_init_test():  # Motor initializes with correct PID gains (no hardware)
```

#### `run_hardware_tests.py` — Servo hardware test (manual validation)

```python
def servo_test(gpio_pin, sweep_step_s):
    # Sweeps servo from 0 → 0.25 → 0.50 → 0.75 → 1.0
    # Then reverses: 0 → -0.25 → -0.50 → -0.75 → -1.0
    # Requires physical observation — runs on GPIO pin 18, 3s per step
```

**Running Python tests:**

```bash
cd embedded/note-control
python -m unittest test_yin.py TestFreqToNote.py    # Unit tests
python run_control_tests.py                          # PID + motor tests
python run_hardware_tests.py                         # Hardware test (requires Pi + servo)
```
