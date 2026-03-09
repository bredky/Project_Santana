# Sprint 2 Plan Part 1— Project Santana

## Current State

### Open Backlog Issues and Requirements (as of 2026-03-04)

| # | Title | Assignee | Labels | Weight | Notes |
|---|---|---|---|---|---|
| #37 | Integrate FreqToNote ↔ yin_pitch | kienbaum2, sfodell | Backend Dev | 2 | Implementation complete in MR !33, pending merge |
| #36 | FreqToNote reads tuning sets from local DB | kienbaum2 | Backend Dev, Database | 3 | Open |
| #16 | Completed README.md | sfodell | Priority::0_Low | 2 | Low priority |
| #3 | DB hosted on CS506 VM (requirement) | — | GenAI | — | Open requirement |
| #2 | MySQL database (requirement) | — | GenAI | — | Open requirement |

### Recently Closed (since last plan)

| # | Title | Closed | Notes |
|---|---|---|---|
| #38 | Motor control REST API (Flask) | 2026-03-04 | Closed — acceptance criteria incomplete; superseded by Sprint 2 Issue F (FastAPI) |
| #33 | Walking Skeleton end-to-end test | 2026-03-02 | All acceptance criteria met |
| #30 | Sync local logs to cloud | 2026-03-02 | Closed (1 AC still unchecked: end-to-end verification against real remote VM) |

### Closed Sprint 1 Work

\#1, #4–#15, #17–#35, #38–#41 — covers Sprint 0 deliverables, research, walking skeleton, remote DB/API, local DB, dashboard, tuning APIs, frontend redesign, motor script, audio pipeline, pitch detection, and FreqToNote.


## Proposed Sprint 2 Issues (10 issues)

---


#### As a developer, I want to deploy the remote-backend Docker stack to the CS506 VM, so that the cloud database and API are running on the required infrastructure

- **Labels:** `CS506: Backend Dev`, `CS506: Database`, `MCP tool-created issue`
- **Weight:** 3
- **Description:** Deploy remote-backend Docker stack to CS506 VM. Migrate the `docker-compose.remote.yml` stack (Spring Boot API + MySQL) from the local test machine to the team's CS506 Linux VM. Update the compose file with production credentials (replace hardcoded `rootpass`), verify the `init.remote.sql` schema initializes correctly, and confirm the API is reachable from the Pi's network.
- **Acceptance Criteria:**
  - [ ] `docker-compose.remote.yml` runs on the CS506 VM with persistent volume
  - [ ] MySQL initializes with `init.remote.sql` (preset + device_log + skeleton_log tables + seed data)
  - [ ] `POST /api/logs/sync` returns 200 from a curl on the Pi
  - [ ] Credentials are pulled from environment variables, not hardcoded
- **Closes requirement #3**

#### As a developer, I want to update the LogSyncScheduler to target the CS VM, so that local tuning logs are automatically backed up to the remote database

- **Labels:** `CS506: Backend Dev`, `MCP tool-created issue`
- **Weight:** 2
- **Description:** Update LogSyncScheduler to target CS VM and verify end-to-end sync. Update `application.properties` in demolocal to set `remote.base-url` to the CS506 VM's address. Verify the `LogSyncScheduler` successfully syncs un-synced skeleton_log entries from the Pi's local MySQL to the remote VM's MySQL within 30 seconds. Complete the previously unchecked acceptance criterion from #30.
- **Acceptance Criteria:**
  - [ ] `remote.base-url` in demolocal points to the CS506 VM IP/hostname
  - [ ] A log created on the Pi dashboard appears in the remote VM's `device_log` table within 30s
  - [ ] Synced logs are marked `synced = true` with a `synced_at` timestamp locally
  - [ ] Network errors are logged gracefully without crashing the scheduler

---


#### As a developer, I want a Preset JPA entity and REST API in the local Manager, so that the frontend can dynamically load tuning presets from the database

- **Labels:** `CS506: Backend Dev`, `CS506: Database`, `MCP tool-created issue`
- **Weight:** 3
- **Description:** Create Preset JPA entity and REST API in the local Manager. Add a `Preset` JPA entity mapped to the existing `preset` table, a `PresetRepository`, a `PresetService`, and a `PresetController` to the demolocal Spring Boot app. Expose REST endpoints so the frontend can fetch all available presets and get a single preset's target frequencies by ID or name.
- **Acceptance Criteria:**
  - [ ] `Preset.java` entity maps to the `preset` table (`id`, `name`, `string_e2`, `string_a`, `string_d`, `string_g`, `string_b`, `string_e4`, `created_at`)
  - [ ] `GET /api/presets` returns a JSON array of all presets
  - [ ] `GET /api/presets/{id}` returns a single preset with all 6 string frequencies
  - [ ] `PresetRepository` extends `JpaRepository` with a `findByName(String name)` query
  - [ ] Unit tests cover controller and service layers (following the existing test patterns)

#### As a developer, I want preset seed data in the local MySQL init.sql, so that the Pi database starts with usable tuning presets out of the box

- **Labels:** `CS506: Database`, `MCP tool-created issue`
- **Weight:** 1
- **Description:** Seed preset data into local MySQL init.sql. The local `init.sql` currently creates the `preset` table but inserts no data — only `init.remote.sql` has seed rows. Add the same `INSERT` statements for E Standard and Drop D to `init.sql` so the local Pi database starts with usable presets. This unblocks the frontend's dynamic loading without requiring a network call to the remote VM.
- **Acceptance Criteria:**
  - [ ] `database/init.sql` contains E Standard (82.41, 110, 146.83, 196, 246.94, 329.63) and Drop D (73.42, 110, 146.83, 196, 246.94, 329.63)
  - [ ] Uses `INSERT IGNORE` or `ON DUPLICATE KEY UPDATE` to be idempotent
  - [ ] Local MySQL container (re-created from scratch) has both presets on startup

#### As a user, I want the frontend to dynamically load and display tuning presets, so that I can select any preset stored in the database without a code change

- **Labels:** `CS506: Frontend Dev`, `MCP tool-created issue`
- **Weight:** 3
- **Description:** Update frontend to dynamically fetch and display presets. Replace the hardcoded preset data in `index.html` with dynamic API calls. On page load, fetch all presets from `GET /api/presets`, populate the preset `<select>` dropdown, auto-select the first preset (E Standard), and populate the string grid cells with that preset's target frequencies. When the user selects a different preset from the dropdown, fetch it via `GET /api/presets/{id}` and update all 6 string frequency displays.
- **Acceptance Criteria:**
  - [ ] On page load, `GET /api/presets` is called and the dropdown is populated with all preset names
  - [ ] The first preset is auto-selected and its 6 frequencies fill the string grid
  - [ ] Changing the dropdown selection fetches the new preset and updates all frequency displays
  - [ ] The hardcoded `PRESETS` JS object is removed entirely
  - [ ] If the API is unreachable, the UI shows an error state in the preset area
  - [ ] The `ENDPOINTS` object is updated with the new preset URLs

---


#### As a developer, I want a FastAPI server in embedded/core that wraps pitch detection and motor control, so that the Java Manager can command tuning operations over HTTP

- **Labels:** `CS506: Backend Dev`, `MCP tool-created issue`
- **Weight:** 5
- **Description:** Create FastAPI server in embedded/core wrapping pitch detection and motor control. Build the Python FastAPI application in `embedded/core/` that the Java Manager calls to command tuning operations. The server exposes endpoints to start/stop a tuning session and report status. Internally it orchestrates the existing modules: `yin_pitch` for pitch detection, `FreqToNote` for note classification, `Pid` for the control loop, and `PWMMotor` for servo actuation. For development/testing, the motor and audio can be mocked for now.
- **Acceptance Criteria:**
  - [ ] FastAPI app runs on the Pi at `http://localhost:8000`
  - [ ] `POST /tune` accepts `{"target_hz": float, "string_index": int}` and starts the closed-loop tuning process in a background task
  - [ ] `POST /stop` halts any active tuning loop
  - [ ] `GET /status` returns `{"state": "idle|tuning|done|error", "current_hz": float|null, "target_hz": float|null, "confidence": float|null}`
  - [ ] A mock mode (`MOCK_HARDWARE=true` env var) allows running without physical servo/audio for integration testing
  - [ ] `requirements.txt` in `embedded/core/` is updated with `fastapi`, `uvicorn`, `numpy`, `scipy`, `sounddevice`
  - **Relates to #37**

#### As a developer, I want the Java Manager TuningService to call the Python FastAPI endpoints, so that the frontend's tune/stop commands drive the physical tuning hardware

- **Labels:** `CS506: Backend Dev`, `MCP tool-created issue`
- **Weight:** 3
- **Description:** Wire Java Manager TuningService to call Python FastAPI endpoints. Complete the TODO in `TuningService.java` by adding a `RestTemplate` call to the Python Core's FastAPI endpoints. When the frontend calls `POST /api/tuning/start`, the Manager should forward the command to `http://localhost:8000/tune`. When stop is called, it should call `http://localhost:8000/stop`. The state poller should incorporate the Python core's `/status` response (current_hz, confidence) into the `TuningState` returned to the frontend.
- **Acceptance Criteria:**
  - [ ] `TuningService.start()` POSTs to `http://${core.base-url}/tune` with target_hz and string_index
  - [ ] `TuningService.stop()` POSTs to `http://${core.base-url}/stop`
  - [ ] `TuningService.getState()` GETs `http://${core.base-url}/status` and merges `current_hz` and `confidence` into the returned `TuningState`
  - [ ] `core.base-url` is configurable via `application.properties` (default: `http://localhost:8000`)
  - [ ] If the Python core is unreachable, `TuningState` transitions to ERROR with a descriptive message
  - [ ] Unit tests mock the RestTemplate calls

---


#### As a developer, I want the PWMMotor constructor bug fixed, so that the PID controller uses the correct integral gain for accurate motor control

- **Labels:** `CS506: Backend Dev`, `MCP tool-created issue`
- **Weight:** 1
- **Description:** Fix PWMMotor constructor bug (passes kp as ki). In `control/pwm_motor.py`, the `PWMMotor.__init__` constructor passes `kp` twice: `Pid(kp, kp, kd)` instead of the correct `Pid(kp, ki, kd)`. This means the integral gain is ignored and the controller uses proportional gain for both P and I terms. Fix the constructor and add a unit test verifying correct gain passthrough.
- **Acceptance Criteria:**
  - [ ] `PWMMotor.__init__` calls `Pid(kp, ki, kd)` correctly
  - [ ] A unit test creates a `PWMMotor` with distinct kp, ki, kd values and asserts the internal `Pid` object has the correct gains
  - [ ] Existing `run_control_tests.py` still passes

#### As a developer, I want all Python modules consolidated into embedded/core with a unified requirements.txt, so that the FastAPI server can import them directly and dependencies are managed in one place

- **Labels:** `CS506: Architecture`, `MCP tool-created issue`
- **Weight:** 2
- **Description:** Consolidate Python modules into embedded/core and add unified requirements.txt. The Python code is currently scattered across 3 top-level directories (`control/`, `frequency_mapping/`, `YinPitch/`) that are separate from `embedded/core/` where the FastAPI app will live. Move or import these modules into a unified structure under `embedded/core/` so the FastAPI server can import them directly. Create a single `requirements.txt` that covers all dependencies.
- **Acceptance Criteria:**
  - [ ] `embedded/core/` contains (or imports from) `yin_pitch`, `freq_to_note`, `pid`, `pwm_motor` modules
  - [ ] A single `embedded/core/requirements.txt` includes all deps: `fastapi`, `uvicorn`, `numpy`, `scipy`, `sounddevice`, `gpiozero`
  - [ ] All existing tests (`test_yin.py`, `TestFreqToNote.py`, `run_control_tests.py`) pass from the new location
  - [ ] The top-level directories can be marked deprecated or removed

#### As a developer, I want the local Java backend reorganized into embedded/backend, so that the embedded directory has a clean and consistent structure for both Java and Python components

- **Labels:** `CS506: Architecture`, `MCP tool-created issue`
- **Weight:** 2
- **Description:** Reorganize local backend Java files into embedded/backend. The local Java Manager app currently lives at `embedded/manager/demolocal/`, a deeply nested path that doesn't reflect its role. Rename and relocate it to `embedded/backend/` (or `embedded/backend/local/`) to mirror the `embedded/core/` Python directory and give the `embedded/` tree a consistent layout. Update any references in Docker Compose files, build scripts, and documentation.
- **Acceptance Criteria:**
  - [ ] The local Spring Boot Manager app is located at `embedded/backend/` with a clean Gradle project structure
  - [ ] `settings.gradle` `rootProject.name` is updated to reflect the new directory name
  - [ ] The Java package remains `com.santana.demolocal` (rename is out of scope — just move the directory)
  - [ ] `gradlew bootRun` succeeds from the new directory and the app starts on port 8081
  - [ ] All existing tests (36 JUnit tests) pass from the new location
  - [ ] The old `embedded/manager/` directory is removed

---

## Sprint 2 Summary

| # | Issue | Weight | Labels | Depends On |
|---|---|---|---|---|
| A | Deploy remote-backend to CS VM | 3 | Backend, Database | — |
| B | Update sync scheduler to target CS VM | 2 | Backend | A |
| C | Preset JPA entity + REST API | 3 | Backend, Database | — |
| D | Seed preset data into local init.sql | 1 | Database | — |
| E | Frontend dynamic preset loading | 3 | Frontend | C, D |
| F | FastAPI server (pitch + motor + control loop) | 5 | Backend | H, I |
| G | Wire Java Manager → Python FastAPI | 3 | Backend | F, C |
| H | Fix PWMMotor kp/ki bug | 1 | Backend | — |
| I | Consolidate Python modules into embedded/core | 2 | Architecture | — |
| J | Reorganize Java backend into embedded/backend | 2 | Architecture | — |
| | **Total** | **25 SP** | | |

### Suggested Priority Order

H → I → J → D → A → C → B → F → E → G

### Relation to Open Backlog

- **#37** is addressed within Issue F (yin_pitch + FreqToNote integration inside the FastAPI tuning loop) — implementation already complete in MR !33, pending merge
- **#36** is addressed by Issues C + E (presets served from DB via REST, consumed by frontend; Python core receives target_hz from Java Manager, not directly from DB)
- **#3** is closed by Issue A (DB deployed to CS506 VM)
