# Code Review Guide — Full Codebase Walkthrough

**Project Santana** · Guitar Auto-Tuner
**For:** Team code review meeting

---

## How to Use This Document

This doc walks through the **entire Project Santana codebase** section by section with inline explanations. Think of it as a guided tour. The project has five major sub-applications:

| # | Sub-Application | Language | Location | Purpose |
|---|---|---|---|---|
| 1 | **Local Backend** | Java 21 / Spring Boot 4 | `embedded/backend/` | REST API on the Pi — tuning control, logging, preset management |
| 2 | **Remote Backend** | Java 21 / Spring Boot 4 | `embedded/remote-backend/` | Cloud API on a Linux VM — receives synced logs from the Pi |
| 3 | **Note Control** | Python 3 | `embedded/note_control/` | Pitch detection (YIN algorithm), PID motor control, freq-to-note mapping |
| 4 | **Frontend** | Vanilla HTML/CSS/JS | `embedded/backend/src/main/resources/static/index.html` | Web dashboard served by the local backend |
| 5 | **FastAPI Core** | Python 3 / FastAPI | `embedded/core/` | HTTP bridge between Spring Boot backend and Python tuning logic |

Additional infrastructure:

| Component | Location | Purpose |
|---|---|---|
| **Database schemas** | `database/init.sql`, `database/init.remote.sql` | Shared table definitions for local and remote MySQL |
| **Docker (local)** | `embedded/docker-compose.yml` | MySQL container for the Raspberry Pi |
| **Docker (remote)** | `embedded/docker-compose.remote.yml` | MySQL + API containers for the cloud VM |
| **Standalone Frontend** | `Frontend/frontend.html` | Early prototype frontend (separate from the backend-served UI) |

**Recommended reading order:** Section 1 (Local Backend) → Section 2 (Remote Backend) → Section 3 (Database) → Section 4 (Frontend) → Section 5 (Note Control / Python) → Section 6 (FastAPI Core)

---

# Section 1 — Local Backend (Spring Boot)

> **Location:** `embedded/backend/`
> **Runs on:** Raspberry Pi 5 (port **8081**)
> **Build:** `./gradlew bootRun` · Java 21 · Spring Boot 4.0.3

## 1.1 What is the Controller → Service → Repository pattern?

Spring Boot encourages a **layered architecture**. Each layer has one job:

```
Browser  ──HTTP──▶  Controller  ──calls──▶  Service  ──calls──▶  Repository  ──SQL──▶  Database
                    (routes)                (logic)              (data access)
```

| Layer | Responsibility | Knows about |
|---|---|---|
| **Controller** | Receives HTTP requests, returns HTTP responses | Service |
| **Service** | Business logic, orchestration, scheduling | Repository |
| **Repository** | Talks to the database (CRUD) | Database table |

**Why?** Separation of concerns. If you change the database, only the Repository changes. If you change business rules, only the Service changes. Controllers never touch the database directly.

---

## 1.2 Entry Point — `LocalBackendApplication.java`

```java
@SpringBootApplication                          // ← this one annotation does three things:
@EnableScheduling                               //    1. @Configuration — this class can define beans
public class LocalBackendApplication {           //    2. @EnableAutoConfiguration — Spring configures
    public static void main(String[] args) {     //       itself based on your dependencies (JPA, Web, etc.)
        SpringApplication.run(                   //    3. @ComponentScan — scans this package and below
            LocalBackendApplication.class, args  //       for @Controller, @Service, @Repository classes
        );
    }
}
```

> **Key takeaway:** Spring Boot scans `com.santana.localbackend.*` and automatically discovers all our controllers, services, and repositories. `@EnableScheduling` activates the `@Scheduled` annotation used by `LogSyncScheduler` to periodically sync logs to the remote backend.

---

## 1.3 Models — The data structures

### `TuningState.java` — Not a database entity, just a POJO

This is an **in-memory object** that represents the current tuning session. It is *not* stored in the database.

```java
public class TuningState {

    public enum Status { IDLE, ACTIVE, ERROR }   // ← Three possible states
                                                  //   IDLE = no session running
                                                  //   ACTIVE = motor/PID loop running
                                                  //   ERROR = e.g. Python Core unreachable

    private Status status = Status.IDLE;         // ← Default: IDLE
    private double targetHz;                     // ← Target frequency (e.g. 110.0 for A)
    private int stringIndex;                     // ← Which guitar string (0-5)
    private String stringLabel;                  // ← Human-readable ("A", "E2", etc.)
    private String presetName;                   // ← "E Standard", "Drop D"
    private String message;                      // ← Status message for the UI
```

> **Javadoc (recent):** This class and its `Status` enum now have comprehensive Javadoc explaining that fields like `targetHz` and `stringIndex` are only meaningful when status is `ACTIVE`.

The `idle()` factory method creates a quick "not doing anything" state:

```java
    public static TuningState idle(String message) {
        TuningState s = new TuningState();       // ← Uses default constructor (IDLE, zeros, nulls)
        s.status = Status.IDLE;
        s.message = message;
        return s;
    }
```

### `SkeletonLog.java` — A JPA Entity (maps to `skeleton_log` table)

```java
@Entity                                          // ← "This class maps to a database table"
@Table(name = "skeleton_log")                    // ← Specifically the `skeleton_log` table
public class SkeletonLog {

    @Id                                          // ← This field is the primary key
    @GeneratedValue(strategy = GenerationType.IDENTITY)  // ← Auto-increment in MySQL
    private Long id;

    @Column(name = "device_id", nullable = false)  // ← Maps to column `device_id`, cannot be NULL
    private String deviceId;

    @Column(nullable = false)
    private String message;

    private Boolean synced = false;              // ← Defaults to false (not yet synced to cloud)

    @Column(name = "created_at", insertable = false, updatable = false)
    private Timestamp createdAt;                 // ← Set by MySQL DEFAULT CURRENT_TIMESTAMP,
                                                 //    Java never writes this field

    @Column(name = "synced_at")
    private Timestamp syncedAt;

    protected SkeletonLog() {}                   // ← JPA requires a no-arg constructor
                                                 //    (protected = only JPA framework uses it)

    public SkeletonLog(String deviceId, String message) {  // ← Our app constructor
        this.deviceId = deviceId;
        this.message = message;
    }
```

### `Preset.java` — A JPA Entity (maps to `preset` table)

Stores guitar tuning presets with a frequency for each of the six strings.

```java
@Entity
@Table(name = "preset")
public class Preset {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)     // ← e.g. "E Standard", "Drop D"
    private String name;

    @Column(name = "string_e2", nullable = false)  // ← Low E string frequency
    private BigDecimal stringE2;
    @Column(name = "string_a", nullable = false)
    private BigDecimal stringA;
    @Column(name = "string_d", nullable = false)
    private BigDecimal stringD;
    @Column(name = "string_g", nullable = false)
    private BigDecimal stringG;
    @Column(name = "string_b", nullable = false)
    private BigDecimal stringB;
    @Column(name = "string_e4", nullable = false)  // ← High E string frequency
    private BigDecimal stringE4;
    // ... getters and setters for all fields
}
```

> **Key takeaway:** Every field with `@Column` maps to a real column in MySQL. JPA handles the translation between Java objects and SQL rows. `Preset` uses `BigDecimal` for precise frequency values (avoids floating-point rounding).

---

## 1.4 Repositories — Database Access

### `SkeletonLogRepository.java`

```java
@Repository
public interface SkeletonLogRepository extends JpaRepository<SkeletonLog, Long> {
    List<SkeletonLog> findBySyncedFalse();       // ← Custom query: WHERE synced = false
}
```

By extending `JpaRepository`, Spring auto-generates standard CRUD methods plus our custom `findBySyncedFalse()` used by the sync scheduler.

### `PresetRepository.java`

```java
public interface PresetRepository extends JpaRepository<Preset, Long> {
    Optional<Preset> findByName(String name);    // ← Custom query: WHERE name = ?
}
```

> **Why this is powerful:** Zero SQL written. Spring generates queries from the method names. `findBySyncedFalse()` becomes `SELECT * FROM skeleton_log WHERE synced = false`.

---

## 1.5 Services — Business Logic

### `TuningService.java`

```java
@Service                                         // ← Marks this as a Spring-managed service bean
public class TuningService {

    private volatile TuningState currentState =  // ← volatile: ensures visibility across threads
        TuningState.idle("No tuning session started.");

    public TuningState start(double targetHz, int stringIndex,
                             String stringLabel, String presetName) {
        currentState = new TuningState(
            Status.ACTIVE, targetHz, stringIndex,
            stringLabel, presetName,
            "Tuning " + stringLabel + " to "
            + String.format("%.1f", targetHz) + " Hz (" + presetName + ")"
        );
        //TODO: add call to python core to start tuning    // ← Future: IPC to pitch detection
        return currentState;
    }

    public TuningState stop() {
        //TODO: add call to python core to stop tuning
        currentState = TuningState.idle("Tuning stopped by user.");
        return currentState;
    }

    public TuningState getState() {
        return currentState;                     // ← Pure read, no side effects
    }
}
```

> **Note:** `@Service` is a singleton by default in Spring. There is ONE `TuningService` instance shared across all HTTP requests. That's why `volatile` is used — multiple request threads can read/write `currentState`. The class now includes Javadoc describing the volatile singleton pattern and future TODO to add `RestTemplate` calls to the Python Core FastAPI server.

### `SkeletonLogService.java`

```java
@Service
public class SkeletonLogService {

    private final SkeletonLogRepository repository;  // ← Injected by Spring (constructor injection)

    public SkeletonLogService(SkeletonLogRepository repository) {
        this.repository = repository;
    }

    public SkeletonLog createLog(String deviceId, String message) {
        SkeletonLog log = new SkeletonLog(deviceId, message);
        return repository.save(log);             // ← Delegates to JPA: INSERT INTO skeleton_log
    }

    public List<SkeletonLog> getAllLogs() {
        return repository.findAll();             // ← Delegates to JPA: SELECT * FROM skeleton_log
    }
}
```

### `PresetService.java`

```java
@Service
public class PresetService {

    private final PresetRepository repository;

    public PresetService(PresetRepository repository) {
        this.repository = repository;
    }

    public List<Preset> getAllPresets() {
        return repository.findAll();                              // ← All presets
    }

    public Preset getPresetById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Preset not found: " + id));
    }

    public Preset getPresetByName(String name) {
        return repository.findByName(name)
                .orElseThrow(() -> new RuntimeException("Preset not found: " + name));
    }
}
```

### `LogSyncScheduler.java` — Automatic log sync to cloud

This is the **bridge between the local Pi and the remote cloud backend**. Every 30 seconds it finds unsynced logs and POSTs them to the remote API.

```java
@Service
public class LogSyncScheduler {

    private final SkeletonLogRepository repo;
    private final RestTemplate restTemplate;

    @Value("${remote.base-url}")                 // ← Reads from application.properties
    private String remoteBaseUrl;                //    (http://localhost:8080 in dev)

    public LogSyncScheduler(SkeletonLogRepository repo) {
        this.repo = repo;
        this.restTemplate = new RestTemplate();
    }

    @Scheduled(fixedRate = 30_000)               // ← Runs every 30 seconds
    public void syncUnsyncedLogs() {
        List<SkeletonLog> unsynced = repo.findBySyncedFalse();

        for (SkeletonLog log : unsynced) {
            boolean ok = postToRemote(log);      // ← POST to remote /api/logs/sync
            if (ok) {
                log.setSynced(true);
                log.setSyncedAt(Timestamp.from(Instant.now()));
                repo.save(log);                  // ← Mark as synced in local DB
            }
        }
    }

    private boolean postToRemote(SkeletonLog log) {
        String url = remoteBaseUrl + "/api/logs/sync";
        // ... builds JSON body, POSTs via RestTemplate, returns true on 2xx
    }
}
```

> **Sync flow:** Local logs start with `synced = false` → Scheduler finds them → POSTs each to remote `/api/logs/sync` → On success, sets `synced = true` and records `synced_at` timestamp.

---

## 1.6 Controllers — HTTP Endpoints

### `TuningController.java`

```java
@RestController                                  // ← Combines @Controller + @ResponseBody:
                                                 //    return values are auto-serialized to JSON
@RequestMapping("/api/tuning")                   // ← All endpoints start with /api/tuning
public class TuningController {

    private final TuningService tuningService;
    private final SkeletonLogService logService;
    // Constructor injection — Spring provides both services
```

> **Javadoc (recent):** All three endpoint methods now have detailed Javadoc including example request bodies, `@param` / `@return` tags, and cross-references to `TuningService` and `TuningState`.

**`POST /api/tuning/start`** — Starts a tuning session:

```java
    @PostMapping("/start")                       // ← POST /api/tuning/start
    public ResponseEntity<TuningState> start(
        @RequestBody TuningRequest request       // ← Spring deserializes JSON body → TuningRequest record
    ) {
        TuningState state = tuningService.start(
            request.targetHz(), request.stringIndex(),
            request.stringLabel(), request.presetName()
        );

        logService.createLog("pi-001",           // ← Side effect: creates a log entry
            "Tuning Started: " + request.presetName()
            + " / String " + request.stringLabel()
            + " / " + String.format("%.1f", request.targetHz()) + " Hz"
        );

        return ResponseEntity.ok(state);         // ← 200 OK + TuningState as JSON
    }
```

**`POST /api/tuning/stop`** — Stops tuning:

```java
    @PostMapping("/stop")
    public ResponseEntity<TuningState> stop() {
        TuningState state = tuningService.stop();
        logService.createLog("pi-001", "Tuning Stopped by user");
        return ResponseEntity.ok(state);
    }
```

**`GET /api/tuning/state`** — Returns current state (no side effects):

```java
    @GetMapping("/state")
    public ResponseEntity<TuningState> state() {
        return ResponseEntity.ok(tuningService.getState());  // ← No logging, pure read
    }
```

### `SkeletonLogController.java`

```java
@RestController
@RequestMapping("/api/skeleton/logs")
public class SkeletonLogController {

    private final SkeletonLogService service;

    @PostMapping                                 // ← POST /api/skeleton/logs → 201 Created
    public ResponseEntity<SkeletonLog> createLog(@RequestBody LogRequest request) {
        SkeletonLog saved = service.createLog(request.deviceId(), request.message());
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @GetMapping                                  // ← GET /api/skeleton/logs → JSON array
    public List<SkeletonLog> getAllLogs() {
        return service.getAllLogs();
    }
}
```

### `PresetController.java`

```java
@RestController
@RequestMapping("/api/presets")
@CrossOrigin                                     // ← Allows requests from any origin
public class PresetController {

    private final PresetService presetService;

    @GetMapping                                  // ← GET /api/presets → all presets
    public List<Preset> getAllPresets() {
        return presetService.getAllPresets();
    }

    @GetMapping("{id}")                          // ← GET /api/presets/3 → single preset by ID
    public Preset getById(@PathVariable Long id) {
        return presetService.getPresetById(id);
    }

    @GetMapping("/name/{name}")                  // ← GET /api/presets/name/Drop%20D → by name
    public Preset getByName(@PathVariable String name) {
        return presetService.getPresetByName(name);
    }
}
```

---

## 1.7 DTOs — Request Records

```java
// TuningRequest.java
public record TuningRequest(double targetHz, int stringIndex,
                             String presetName, String stringLabel) {}

// LogRequest.java
public record LogRequest(String deviceId, String message) {}
```

> **Records** (Java 16+) are immutable data carriers. The compiler auto-generates the constructor, getters, `equals()`, `hashCode()`, and `toString()`. Perfect for DTOs. `TuningRequest` now includes Javadoc describing each parameter (e.g. `targetHz` = target frequency in Hz, `stringIndex` = zero-based 0–5).

---

## 1.8 Configuration — `application.properties`

```properties
spring.application.name=localbackend
spring.datasource.url=jdbc:mysql://localhost:3306/santana  # ← JDBC URL to the Docker MySQL
# TODO: replace hardcoded credentials with environment variables
spring.datasource.username=santana
spring.datasource.password=santana
spring.jpa.hibernate.ddl-auto=validate           # ← Hibernate checks entities match the schema
                                                  #   but does NOT create/alter tables (init.sql does that)
remote.base-url=http://localhost:8080             # ← Where LogSyncScheduler sends logs
server.port=8081                                  # ← Local backend runs on 8081 (remote is 8080)
```

> `ddl-auto=validate` means "crash on startup if the entity doesn't match the table." This is safer than `update` or `create` in production. The `remote.base-url` property is injected into `LogSyncScheduler` via `@Value`.

---

## 1.9 Build Configuration — `build.gradle`

```gradle
plugins {
    id 'java'
    id 'org.springframework.boot' version '4.0.3'
    id 'io.spring.dependency-management' version '1.1.7'
}

group = 'com.santana'
version = '0.0.1-SNAPSHOT'

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)  // ← Requires Java 21
    }
}

dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'  // ← JPA + Hibernate
    implementation 'org.springframework.boot:spring-boot-starter-web'       // ← REST controllers
    runtimeOnly    'com.mysql:mysql-connector-j'                            // ← MySQL JDBC driver
    testImplementation 'org.springframework.boot:spring-boot-starter-test'  // ← JUnit + MockMvc + Mockito
    testRuntimeOnly    'com.h2database:h2'                                  // ← In-memory DB for tests
}
```

---

# Section 2 — Remote Backend (Spring Boot)

> **Location:** `embedded/remote-backend/`
> **Runs on:** Remote Linux VM (port **8080**)
> **Purpose:** Cloud archive that receives synced logs from the Pi

The remote backend is simpler than the local backend — it only handles log ingestion.

## 2.1 Entry Point — `DemoApplication.java`

```java
@SpringBootApplication(scanBasePackages = {
        "com.example.demo",                      // ← Scans its own package
        "com.santana.remotebackend"              // ← AND the santana package
})
@EnableJpaRepositories(basePackages = "com.santana.remotebackend")
@EntityScan(basePackages = "com.santana.remotebackend")
public class DemoApplication {
    public static void main(String[] args) {
        SpringApplication.run(DemoApplication.class, args);
    }
}
```

A companion config class ensures component scanning:

```java
@Configuration
@ComponentScan(basePackages = {"com.santana.remotebackend"})
public class SantanaComponentScan {}
```

> **Why the explicit scan configs?** The main class lives in `com.example.demo` but our business code lives in `com.santana.remotebackend`. Without explicit `scanBasePackages`, `@EntityScan`, and `@EnableJpaRepositories`, Spring wouldn't discover those classes.

## 2.2 Model — `DeviceLog.java`

```java
@Entity
@Table(name = "device_log")                      // ← Maps to the device_log table
public class DeviceLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "device_id", nullable = false, length = 64)
    private String deviceId;

    @Lob                                         // ← Large object — maps to TEXT in MySQL
    @Column(nullable = false)
    private String message;

    @Column(nullable = false)
    private Boolean synced = false;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;             // ← Uses LocalDateTime (not Timestamp like local backend)

    @Column(name = "synced_at")
    private LocalDateTime syncedAt;

    public DeviceLog(String deviceId, String message) {
        this.deviceId = deviceId;
        this.message = message;
        this.synced = false;
    }
}
```

## 2.3 Controller — `DeviceLogController.java`

Only one endpoint — the sync receiver:

```java
@RestController
@RequestMapping("/api/logs")
public class DeviceLogController {

    private final DeviceLogRepository repo;

    @PostMapping("/sync")                        // ← POST /api/logs/sync
    public ResponseEntity<DeviceLog> sync(@RequestBody DeviceLogSyncRequest req) {

        if (req.getDeviceId() == null || req.getDeviceId().isBlank()) {
            return ResponseEntity.badRequest().build();  // ← Input validation
        }
        if (req.getMessage() == null || req.getMessage().isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        DeviceLog saved = repo.save(new DeviceLog(req.getDeviceId(), req.getMessage()));
        return ResponseEntity.ok(saved);         // ← 200 OK + saved entity
    }
}
```

## 2.4 DTO — `DeviceLogSyncRequest.java`

Unlike the local backend's Java records, this uses a traditional POJO with getters/setters:

```java
public class DeviceLogSyncRequest {
    private String deviceId;
    private String message;
    // getters and setters
}
```

## 2.5 Repository

```java
public interface DeviceLogRepository extends JpaRepository<DeviceLog, Long> {}
```

Standard CRUD — no custom queries needed.

## 2.6 Configuration — `application.properties`

```properties
server.port=8080                                 # ← Remote backend listens on 8080

spring.datasource.url=jdbc:mysql://db:3306/santana  # ← "db" = Docker Compose service name
spring.datasource.username=root
spring.datasource.password=rootpass

spring.jpa.hibernate.ddl-auto=none               # ← No schema management — init.remote.sql handles it
spring.jpa.show-sql=true                         # ← Logs generated SQL to console (helpful for debugging)
```

> **Note:** The JDBC URL uses `db` instead of `localhost` because in Docker Compose, services communicate by service name. The `db` service is the MySQL container defined in `docker-compose.remote.yml`.

---

# Section 3 — Database

Both backends share the same MySQL schema. Two init scripts exist:

| File | Used by | Extra content |
|---|---|---|
| `database/init.sql` | Local Pi (`docker-compose.yml`) | Schema + seed data |
| `database/init.remote.sql` | Remote VM (`docker-compose.remote.yml`) | Schema + seed data |

## 3.1 Docker — Local Pi (`docker-compose.yml`)

```yaml
services:
  local-db:
    image: mysql:8.0                              # ← Official MySQL 8.0 Docker image
    container_name: santana-local-db
    restart: unless-stopped
    ports:
      - "3306:3306"                               # ← Spring Boot connects via localhost:3306
    environment:
      MYSQL_ROOT_PASSWORD: santana
      MYSQL_DATABASE: santana                     # ← Creates "santana" database on first run
      MYSQL_USER: santana
      MYSQL_PASSWORD: santana
      TZ: "America/Chicago"                       # ← Timestamps use Central Time
    volumes:
      - local-db-data:/var/lib/mysql              # ← Data persists across container restarts
      - ../database/init.sql:/docker-entrypoint-initdb.d/init.sql:ro
    healthcheck:
      test: ["CMD", "mysqladmin", "ping", "-h", "localhost", "-u", "root", "-psantana"]
      interval: 10s
      timeout: 5s
      retries: 5
```

## 3.2 Docker — Remote VM (`docker-compose.remote.yml`)

Runs **both** MySQL and the API as containers:

```yaml
services:
  db:
    image: mysql:8.0
    container_name: santana-db
    restart: unless-stopped
    environment:
      MYSQL_ROOT_PASSWORD: rootpass               # ← Different credentials from local!
      MYSQL_DATABASE: santana
    ports:
      - "3307:3306"                               # ← Exposed on 3307 to avoid conflict
    volumes:
      - db_data:/var/lib/mysql
      - ../database/init.remote.sql:/docker-entrypoint-initdb.d/init.sql:ro

  api:
    image: gradle:jdk21                           # ← Runs the remote backend via Gradle
    container_name: santana-api
    working_dir: /app
    volumes:
      - ../embedded/remote-backend:/app
    ports:
      - "8080:8080"
    depends_on:
      - db                                        # ← Waits for MySQL to start first
    command: ["gradle", "bootRun"]
```

> **How the remote connects:** The `api` container connects to `db:3306` (Docker internal networking) via the JDBC URL `jdbc:mysql://db:3306/santana` in `application.properties`.

## 3.3 Schema — `init.sql`

```sql
CREATE DATABASE IF NOT EXISTS santana;
USE santana;
```

### `preset` table — Tuning presets

```sql
CREATE TABLE IF NOT EXISTS preset (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(64) NOT NULL UNIQUE,       -- e.g. "E Standard", "Drop D"
    string_e2  DECIMAL(6,2) NOT NULL,             -- Frequency for each string
    string_a   DECIMAL(6,2) NOT NULL,
    string_d   DECIMAL(6,2) NOT NULL,
    string_g   DECIMAL(6,2) NOT NULL,
    string_b   DECIMAL(6,2) NOT NULL,
    string_e4  DECIMAL(6,2) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```

### `device_log` table — Logs synced from Pi to cloud

```sql
CREATE TABLE IF NOT EXISTS device_log (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,  -- Maps to DeviceLog.id (remote backend)
    device_id  VARCHAR(64) NOT NULL,
    message    TEXT         NOT NULL,
    synced     BOOLEAN      DEFAULT FALSE,
    created_at TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
    synced_at  TIMESTAMP    NULL
);
```

### `skeleton_log` table — Local tuning event logs

```sql
CREATE TABLE IF NOT EXISTS skeleton_log (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,  -- Maps to SkeletonLog.id (local backend)
    device_id  VARCHAR(64) NOT NULL,
    message    TEXT         NOT NULL,
    synced     BOOLEAN      DEFAULT FALSE,
    created_at TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
    synced_at  TIMESTAMP    NULL
);
```

## 3.4 Seed Data — Both `init.sql` and `init.remote.sql`

Both init scripts now include the same preset upsert block so that the local Pi database starts with working presets out of the box (this was previously only in the remote script):

```sql
INSERT INTO preset (name, string_e2, string_a, string_d, string_g, string_b, string_e4)
VALUES
  ('E Standard', 82.41, 110.00, 146.83, 196.00, 246.94, 329.63),
  ('Drop D',     73.42, 110.00, 146.83, 196.00, 246.94, 329.63)
ON DUPLICATE KEY UPDATE                          -- ← Upsert: updates if name already exists
  string_e2=VALUES(string_e2), ...;
```

> **Entity ↔ Table mapping summary:**
> - `SkeletonLog.java` (local) → `skeleton_log` table
> - `Preset.java` (local) → `preset` table
> - `DeviceLog.java` (remote) → `device_log` table

---

# Section 4 — Frontend (`index.html`)

> **Location:** `embedded/backend/src/main/resources/static/index.html`
> **Served by:** Spring Boot local backend on port 8081

The main frontend is a single ~400-line HTML file with embedded CSS and JavaScript. No build tools, no frameworks — just vanilla HTML/CSS/JS served as a static file by Spring Boot.

## 4.1 HTML Structure

```
<header>           → App title ("Santana Tuner") + connection status dot (green/red)
<nav class="tab-bar"> → Two tabs: "Tuner" and "Logs"
<div id="tunerPage">  → TUNER TAB:
  ├── <select>         Preset dropdown (populated from API or fallback)
  ├── <div string-grid> 6 clickable cells, one per guitar string
  ├── <div freq-row>   Shows Target Hz and Current Hz
  ├── <div tuning-status> Status banner (IDLE/ACTIVE/ERROR)
  └── <div action-row>  [Tune] and [Stop] buttons
<div id="logsPage">   → LOGS TAB:
  ├── <h2> + Refresh button
  ├── <div logTableContainer> Dynamic table of log rows
  └── <button showMoreBtn>    Show more / Show less toggle
```

## 4.2 CSS Design System

Key design decisions:

- **Dark theme**: `background: #0f0f0f`, text `#e0e0e0`
- **Accent color**: `#e94560` (coral red) used for active tabs, borders, buttons
- **Max-width layout**: `540px` for tuner, `820px` for logs — keeps it centered and readable
- **The string grid** uses `grid-template-columns: repeat(6, 1fr)` — six equal columns, one per string
- **Tab system**: Pure CSS with `.page { display: none }` and `.page.visible { display: block }`
- **Sync badges**: Green "Synced" / yellow "Pending" badges in the log table

## 4.3 JavaScript Logic

### IIFE wrapper

```javascript
(function () {
    "use strict";
    // All code lives inside this self-invoking function
    // Prevents any variables from leaking into the global scope
})();
```

### Configuration & State

```javascript
const API_BASE = "";                             // ← Empty: requests go to same origin (localhost:8081)

const ENDPOINTS = {
    skeletonLogs: "/api/skeleton/logs",           // ← Maps to SkeletonLogController
    tuningStart:  "/api/tuning/start",            // ← Maps to TuningController.start()
    tuningStop:   "/api/tuning/stop",             // ← Maps to TuningController.stop()
    tuningState:  "/api/tuning/state",            // ← Maps to TuningController.state()
    presets:      "/api/presets"                   // ← Maps to PresetController (NEW)
};

let PRESETS = [                                   // ← Fallback defaults, overwritten by loadPresets()
    { name: "E Standard", string_e2: 82.41, string_a: 110.00, ... },
    { name: "Drop D",     string_e2: 73.42, string_a: 110.00, ... },
];
```

### Preset Loading from API

```javascript
async function loadPresets() {
    try {
        const presets = await apiGet(ENDPOINTS.presets);  // ← GET /api/presets
        PRESETS = presets;                                 // ← Overwrites fallback data
    } catch (err) {
        console.error(err);
        setTuningState("error", "Failed to load presets");
        // Falls back to hardcoded PRESETS above
    }
}
```

> **Fallback pattern:** The frontend ships with hardcoded default presets so it works even if the API fails. On successful API load, those defaults are replaced with the database values.

### Tuning Actions

**`startTuning()`** — Called when user clicks the Tune button:

```javascript
async function startTuning() {
    var preset = PRESETS[selectedPresetIndex];
    var key = STRING_KEYS[selectedStringIndex];
    var targetHz = preset[key];
    var label = STRING_LABELS[selectedStringIndex];

    // 1. Optimistic UI update
    setTuningState("active", "Tuning " + label + " to " + targetHz.toFixed(1) + " Hz...");

    // 2. POST to backend
    var state = await apiPost(ENDPOINTS.tuningStart, {
        targetHz, stringIndex: selectedStringIndex,
        presetName: preset.name, stringLabel: label,
    });

    // 3. Start polling GET /api/tuning/state every 2 seconds
    logsLoaded = false;                          // ← Invalidate log cache
    startPollingState();
}
```

**State poller** — Polls the backend every 2 seconds:

```javascript
statePoller = setInterval(async function () {
    var state = await apiGet(ENDPOINTS.tuningState);
    var uiState = state.status === "ACTIVE" ? "active"
                : state.status === "ERROR" ? "error" : "idle";
    setTuningState(uiState, state.message);
    if (state.targetHz) $targetFreq.textContent = state.targetHz.toFixed(2);
    if (uiState !== "active") stopPollingState();  // ← Auto-stop when tuning finishes
}, 2000);
```

### Log History

```javascript
async function refreshLogs() {
    var logs = await apiGet(ENDPOINTS.skeletonLogs);  // ← GET /api/skeleton/logs
    renderLogTable(logs);
}
```

The log table shows: ID, Device, Message, Synced status (badge), and Time. Newest entries appear first (`.slice().reverse()`). A "Show more / Show less" toggle handles overflow.

### Initialization

```javascript
populatePresets();       // Fill the <select> dropdown from PRESETS array
renderStringGrid();      // Render the 6 string cells
updateFreqDisplay();     // Show target frequency for default selection
checkConnection();       // Ping GET /api/tuning/state to show connection dot
```

> **Lazy loading:** Logs are NOT fetched on page load. They load *only when the user clicks the Logs tab*. This avoids an unnecessary API call on startup.

---

## 4.4 Standalone Frontend Prototype — `Frontend/frontend.html`

A separate, earlier prototype exists at `Frontend/frontend.html`. This is **not** connected to the Spring Boot backend — it references an external `FakeBackend.js` mock and `styles.css`:

```html
<script src="FakeBackend.js"></script>
```

It has a simpler UI: a string selector (1–6), target/current frequency display, a "Tighten" button, and a log form. Functions like `getTarget()`, `getCurrent()`, `tighten()`, and `postMessage()` come from the fake backend.

> **Status:** This is the original prototype and is separate from the integrated `index.html` served by the local backend.

---

# Section 5 — Note Control (Python)

> **Location:** `embedded/note_control/`
> **Runs on:** Raspberry Pi 5
> **Purpose:** Pitch detection, frequency-to-note mapping, and PID motor control

This is the signal processing and hardware control layer. The FastAPI Core (Section 6) wraps this code so the Java backend can call into it via HTTP.

> **Directory rename:** This package was renamed from `note-control` to `note_control` (an underscore) so Python can import it as a regular package.

## 5.1 YIN Pitch Detection — `yin_pitch.py`

The core algorithm that estimates the fundamental frequency of an audio frame.

```
Pipeline:  Audio Frame → Remove DC → Silence Gate → Bandpass Filter → Trim →
           Hann Window → Difference Function → CMND → Threshold → Parabolic
           Interpolation → (frequency_hz, confidence)
```

```python
def yin_pitch(frame, sample_rate_hz, min_freq_hz, max_freq_hz,
              threshold=0.1, rms_threshold=1e-4):
    """Return (frequency_hz, confidence) using the YIN pitch algorithm."""

    frame = frame - np.mean(frame)               # Remove DC offset
    if np.sqrt(np.mean(frame * frame)) < rms_threshold:
        return None, 0.0                         # Silence gate

    frame = bandpass_filter(frame, sample_rate_hz, min_freq_hz, max_freq_hz)
    frame = frame[int(0.02 * sample_rate_hz):]   # Trim first 20ms (transients)
    frame = frame * np.hanning(len(frame))       # Hann window

    # YIN core steps
    d    = difference_function(frame, tau_max)    # Step 1: Squared difference per lag τ
    cmnd = cumulative_mean_normalized_difference(d)  # Step 2: Normalize
    tau  = absolute_threshold(cmnd, threshold, tau_min, tau_max)  # Step 3: Find first dip
    tau_refined = parabolic_interpolation(cmnd, tau)  # Step 4: Refine with parabola

    frequency = sample_rate_hz / tau_refined
    confidence = 1 - cmnd[tau]
    return frequency, confidence
```

**Key parameters:**

| Parameter | Meaning | Typical value |
|---|---|---|
| `min_freq_hz` | Lowest detectable frequency | 70 Hz (below low E = 82.41 Hz) |
| `max_freq_hz` | Highest detectable frequency | 400 Hz (above high E = 329.63 Hz) |
| `threshold` | How deep the CMND dip must be | 0.1 (lower = stricter) |
| `rms_threshold` | Noise gate — skip silent frames | 1e-4 |

> **Returns `(None, 0.0)`** when: energy is too low, no valid dip found, or tau is out of bounds.

## 5.2 Frequency-to-Note Mapping — `FreqToNote.py`

Converts a detected frequency to a guitar note and determines tuning status.

```python
class FreqToNote:
    TOLERANCE_CENTS = 5                          # ← ±5 cents = "in tune"

    def __init__(self, tuningSetNotes, tuningSetFreqRef):
        # tuningSetNotes = ["E4", "B3", "G3", "D3", "A2", "E2"]
        # tuningSetFreqRef = [329.63, 246.94, 196.00, 146.83, 110.00, 82.41]

        centsMultiplier = 2 ** (self.TOLERANCE_CENTS / 1200)
        self.tuningSetFreqUpperLim = [f * centsMultiplier for f in tuningSetFreqRef]
        self.tuningSetFreqLowerLim = [f / centsMultiplier for f in tuningSetFreqRef]

    def noteTuned(self, freq, stringIndex, confidence):
        if confidence < 0.8:
            return "confidence too low, play string"
        if freq > 400 or freq < 60:
            return "input freq out of bounds"

        if freq < self.tuningSetFreqLowerLim[stringIndex]:
            return self.tuningSetNotes[stringIndex], "flat"     # ← Motor: sharpen
        elif freq > self.tuningSetFreqUpperLim[stringIndex]:
            return self.tuningSetNotes[stringIndex], "sharp"    # ← Motor: flatten
        else:
            return self.tuningSetNotes[stringIndex], "in_tune"  # ← Stop motor
```

> **Return-value fix (recent):** Error paths now return a 2-tuple `(message, None)` instead of a bare string so that callers can always unpack `note, result = noteTuned(...)`.

> **Cents** are a logarithmic unit for measuring pitch intervals. 100 cents = 1 semitone. ±5 cents is roughly the threshold of what the human ear perceives as "in tune."

## 5.3 PID Controller — `pid.py`

A standard Proportional-Integral-Derivative controller that calculates the motor control signal:

```python
class Pid:
    def __init__(self, kp, ki, kd):
        self.kp = kp                             # Proportional gain
        self.ki = ki                             # Integral gain
        self.kd = kd                             # Derivative gain
        self._previousError = 0.0
        self._previousTime = -1                  # Sentinel: first call initializes
        self._integral = 0.0

    def step(self, error, time):
        elapsedTime = time - self._previousTime

        self._integral += error * elapsedTime    # Accumulate error over time
        derivative = (error - self._previousError) / elapsedTime if elapsedTime > 0 else 0

        self._previousError = error
        self._previousTime = time

        return -self.kp * error + -self.ki * self._integral + -self.kd * derivative
```

> **How it connects to tuning:** `error = desired_pitch_hz - measured_pitch_hz`. The PID output is the motor speed/direction needed to correct the pitch.

## 5.4 PWM Motor Control — `pwm_motor.py`

Wraps a `gpiozero.Servo` with the PID controller:

```python
class PWMMotor:
    def __init__(self, GPIOPin, kp, ki, kd):
        self.servoPID = Pid(kp, ki, kd)
        if GPIOPin is not None:
            self.servo = Servo(GPIOPin)          # ← Real hardware
        else:
            print("No pin set for servo.")       # ← Test mode (no hardware)

    def control_step(self, desired_pitch_hz, measured_pitch_hz):
        pitch_error_hz = desired_pitch_hz - measured_pitch_hz
        control_signal = self.servoPID.step(pitch_error_hz, time.time())

        # Clamp to [-1, 1] range for servo
        control_signal = max(-1.0, min(1.0, control_signal))

        if self.GPIOPin is not None:
            self.servo.value = control_signal    # ← Command the motor
```

## 5.5 Live Detection Scripts

### `live_test.py` — Raw pitch detection

Listens on a USB audio device using `sounddevice`, fills a circular buffer of 4096 samples, and runs YIN on each frame:

```python
SAMPLE_RATE = 44100
FRAME_SIZE = 4096
HOP_SIZE = 1024
DEVICE_INDEX = 1                                 # ← USB guitar cable

# In the main loop:
if rms > 0.01:
    freq, conf = yin_pitch(frame, SAMPLE_RATE, 70, 400)
    print("freq:", freq, " conf:", conf)
```

### `LiveNoteDetection.py` — Interactive tuning loop

Same audio pipeline but adds `FreqToNote` mapping **plus** an in-tune counter and interactive string-stepping:

```python
tuner = FreqToNote(tuningSetNotes, tuningSetFreqRef)
inTunes = 0
strIndex = 0
state = True

while state:
    frame = buffer.copy()
    rms = np.sqrt(np.mean(frame**2))

    if rms > 0.01:
        freq, conf = yin_pitch(frame, SAMPLE_RATE, 70, 400)
        if freq is not None and conf is not None:
            note, result = tuner.noteTuned(freq, strIndex, conf)
            if note is not None and result is not None:
                if result == "in_tune":
                    inTunes += 1
                if inTunes >= 10:
                    print("String", tuningSetNotes[strIndex], "is in tune!")
                    # Prompt user to move to next string
                    nextString()          # ← increments strIndex, resets inTunes
                else:
                    print("Note:", note, " Result:", result, " freq:", freq, " conf:", conf)
```

> **Key change from the original:** Rather than just printing the result, the script now counts consecutive `"in_tune"` readings and considers a string tuned after 10 detections. It then prompts the user to advance to the next string.

## 5.6 Tuning Session Orchestration — `string_tuning.py`

This new module provides a `TuningSession` class that ties together all the note-control pieces (YIN, FreqToNote, PID, motor) into a single, thread-safe run loop that the FastAPI Core calls.

```python
class TuningSession:
    def __init__(self, tuning_notes, tuning_freqs,
                 device_index=None, mock_hardware=None):
        self.tuner = FreqToNote(tuning_notes, tuning_freqs)
        self.motor = ...                         # ← PWMMotor or None
        self.buffer = np.zeros(FRAME_SIZE)       # Circular audio buffer
        self.status = "idle"                     # idle | tuning | done | error
        self._thread = None
        self._stop_event = threading.Event()

    def start(self, target_hz, string_index):
        # Stops any existing session, then spawns a daemon thread.
        self._thread = threading.Thread(target=self._run, daemon=True)
        self._thread.start()

    def stop(self):
        self._stop_event.set()
        if self._thread: self._thread.join(timeout=1.0)
        self.status = "idle"

    def get_status(self):
        return {
            "state": self.status,
            "current_hz": self.current_hz,
            "target_hz": self.target_hz,
            "confidence": self.confidence,
            "string_index": self.string_index,
        }
```

**Two run modes:**

| Mode | Method | When |
|---|---|---|
| **Live** | `_run_live()` | Real hardware — opens `sd.InputStream`, reads audio, runs YIN + FreqToNote + optional motor control |
| **Mock** | `_run_mock()` | Dev/testing — simulates convergence toward `target_hz` with noise |

Both modes count `in_tune` readings (threshold: 10) and transition the session status from `"tuning"` → `"done"`.

> **Mock mode** is activated by the `MOCK_HARDWARE=true` environment variable. This lets the full stack run on a laptop without audio hardware.

---

## 5.7 Closed-Loop Tuning Flow

With the FastAPI Core in place, the tuning loop is now **fully connected** (no more TODOs):

```
1. User selects string + preset in frontend → POST /api/tuning/start (Java)
2. Java backend will forward to Python FastAPI → POST /tune (Python)
3. TuningSession opens audio stream → yin_pitch() → FreqToNote.noteTuned()
4. If flat/sharp → PID calculates error → PWMMotor turns servo
5. Loop: re-read audio → check again → adjust → until 10 × "in_tune"
6. TuningSession.status transitions to "done" → GET /status returns completion
```

---

# Section 6 — FastAPI Core (Python)

> **Location:** `embedded/core/`
> **Runs on:** Raspberry Pi 5 (port **8001** by default)
> **Purpose:** Thin HTTP bridge so the Java Spring Boot backend can control the Python tuning logic

This is the new sub-application that fills the `TODO: add call to python core` gap in `TuningService.java`. It exposes three endpoints that map directly to `TuningSession` methods.

## 6.1 Entry Point — `api.py`

```python
"""FastAPI surface for the embedded tuning core."""

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field
from .tuner import tuner_service

app = FastAPI()

class TuneRequest(BaseModel):
    target_hz: float = Field(..., gt=0, description="Target frequency in Hz")
    string_index: int = Field(
        ..., ge=0, le=5, description="Zero-based string index (0 = high E4)"
    )
```

### Endpoints

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/` | Health check — returns `{"service": "tuner-core", "status": "ok"}` |
| `GET` | `/status` | Returns the current `TuningSession` status (`idle`, `tuning`, `done`, `error`) |
| `POST` | `/tune` | Starts a tuning session for the given `target_hz` and `string_index` |
| `POST` | `/stop` | Stops the current tuning session |

```python
@app.post("/tune")
async def tune(request: TuneRequest):
    try:
        tuner_service.start(request.target_hz, request.string_index)
    except Exception as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc
    return {
        "state": "tuning",
        "target_hz": request.target_hz,
        "string_index": request.string_index,
    }

@app.post("/stop")
async def stop():
    tuner_service.stop()
    return {"state": "idle"}

@app.on_event("shutdown")
async def shutdown_event():
    tuner_service.stop()           # ← Ensures background tuning thread is halted
```

> **Pydantic validation:** `TuneRequest` validates that `target_hz > 0` and `0 ≤ string_index ≤ 5` before the handler runs. Invalid requests automatically receive a `422 Unprocessable Entity` response.

## 6.2 Service Singleton — `tuner.py`

```python
"""Service wrapper around the TuningSession for API consumption."""

import threading
from embedded.note_control.string_tuning import TuningSession, create_session

class TunerService:
    def __init__(self):
        self._session: TuningSession = create_session()
        self._lock = threading.Lock()

    def start(self, target_hz: float, string_index: int):
        with self._lock:
            self._session.start(target_hz, string_index)

    def stop(self):
        with self._lock:
            self._session.stop()

    def get_status(self):
        return self._session.get_status()

# Singleton instance used by FastAPI routes
tuner_service = TunerService()
```

> **Thread-safety:** The `_lock` guards `.start()` and `.stop()` since multiple HTTP requests could arrive concurrently. `.get_status()` reads atomically from the session’s own lock.

## 6.3 Running the FastAPI Core

```bash
# From the repo root:
PYTHONPATH=.. AUDIO_DEVICE_INDEX=3 uvicorn embedded.core.api:app --reload --port 8001

# Quick smoke test:
curl -X POST http://localhost:8001/tune \
  -H "Content-Type: application/json" \
  -d '{"target_hz":110,"string_index":4}'

curl http://localhost:8001/status
curl -X POST http://localhost:8001/stop
```

## 6.4 Dependencies — `requirements.txt`

```
fastapi
uvicorn[standard]
numpy
scipy
sounddevice
pydantic
```

> **Architecture note:** The FastAPI Core is intentionally thin — it delegates all heavy lifting to `TuningSession` in `note_control/string_tuning.py`. This keeps the API surface small and the tuning logic reusable outside of HTTP contexts.
