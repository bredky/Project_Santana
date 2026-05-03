# Project Santana — Final Exam Study Guide

**Course:** CS 506 (sp2026) · **Team:** 11 · **Project:** Santana — Automatic Guitar Tuner

> Format mirrors the midterm: Part A (480 pts, project basics — full points expected), Part B (480 pts target out of 960 pts available — attempt 600+, partial credit OK), Part C (240 pts, 24 MC × 10 pts on lecture/reading material). Pacing is ~10 points per minute.
>
> **Important:** every team in CS 506 takes the *same* exam paper, but each team built a *different* capstone project. Questions on Parts A and B are written generically about "your project." Common course requirements across all teams: **Docker, Spring Boot, JUnit, MySQL, GitLab CI**. Don't expect any question to mention guitars, YIN, FastAPI, or any other Santana-specific term.
>
> Answers below are sized for handwriting in the allotted minutes (≈ 15–20 wpm) and are written using **Project Santana** as the concrete example, since that's what we built. When you see a "Sample answer:" block, that's how *you* would answer the generic question on the day, with our project's specifics filled in.

---

## Quick-recall cheat sheet (memorize before walking in)

### One-paragraph project description

Project Santana is an **automatic guitar tuner** built on a **Raspberry Pi 5**. A user opens a browser dashboard served by a **Spring Boot** backend on the Pi, logs in with a JWT issued by a **remote Spring Boot** backend on a campus VM, picks a preset (e.g., E Standard), selects a string, and presses **Tune**. The local backend forwards the target frequency to a **FastAPI Python core** which captures audio via USB, runs the **YIN pitch-detection algorithm**, compares the detected pitch to the target via `FreqToNote` (5-cent tolerance), and drives a **continuous-rotation servo** through a **PID controller** until the string reads in-tune for several consecutive frames. Presets and tuning logs persist in **MySQL** (Docker on port 3306 locally, 3307 remotely); a `LogSyncScheduler` pushes unsynced logs to the cloud every 30 seconds.

### Key numbers (not necessary to memorize)


| Thing                                | Value                                            |
| ------------------------------------ | ------------------------------------------------ |
| Local backend port                   | **8081**                                         |
| Python Core (FastAPI) port           | **8001**                                         |
| Remote backend port                  | **8080**                                         |
| Local MySQL port                     | **3306**                                         |
| Remote MySQL port                    | **3307**                                         |
| Java version                         | **21**                                           |
| Spring Boot version                  | **4.0.3**                                        |
| Sample rate                          | **44100 Hz**                                     |
| Frame size / hop size                | **4096 / 1024 samples**                          |
| In-tune tolerance                    | **±5 cents**                                     |
| YIN confidence threshold             | **0.8** (`FreqToNote`), **0.75** (motor gate)    |
| Consecutive in-tune frames to "done" | **5** (`IN_TUNE_DETECT`)                         |
| Log sync interval                    | **30 s** (`@Scheduled(fixedRate = 30_000)`)      |
| Frontend state poll interval         | **2 s**                                          |
| JWT algorithm / lifetime             | **HMAC-SHA / 7 days**                            |
| Password hashing                     | **BCrypt (cost 10)**                             |
| E Standard freqs (high → low)        | 329.63, 246.94, 196.00, 146.83, 110.00, 82.41 Hz |
| Drop D differs only on low E         | 73.42 Hz                                         |


### The five subsystems

1. **Local backend** — Java 21 / Spring Boot 4 in `embedded/backend/` (Pi, port 8081).
2. **Remote backend** — Java 21 / Spring Boot 4 in `embedded/remote-backend/` (cloud VM, port 8080).
3. **Python Core** — FastAPI in `embedded/core/` (Pi, port 8001).
4. **Note control** — Python signal-processing & motor code in `embedded/note_control/` (`yin_pitch.py`, `FreqToNote.py`, `pid.py`, `pwm_motor.py`, `string_tuning.py`).
5. **Frontend** — vanilla HTML/CSS/JS (`embedded/backend/src/main/resources/static/index.html`, `login.html`, `tuner-helpers.js`).

### Three runtime modes (resolved from env vars)

- `mock` — `MOCK_HARDWARE=true` — simulates convergence without audio or servo.
- `listen_only` — `MOCK_MOTOR=true` — real audio, no servo movement (manual-tuner mode).
- `motor` — default on Pi — real audio + PID-driven servo.

### Five SDLC steps actually used

Requirements (GitLab issues / user stories) → Design (mermaid arch diagram, walking skeleton) → Implementation (`feature/*` branches + MRs) → Verification (CI lint/build/test/coverage) → Deployment (`deploy/santana-setup.sh`, `santana-startup.sh`, systemd units).

### Code Review Order

First to Last: Sam, Mugdh, Max, Jack, Kyran, Matthew

---

## How to budget the exam


| Part   | Pts        | Min | Strategy                                                                                       |
| ------ | ---------- | --- | ---------------------------------------------------------------------------------------------- |
| A      | 480        | ~48 | Answer **every** question in full. Add a small diagram or bullet list for any 30+ pt question. |
| B      | 480 of 960 | ~48 | Attempt **600+ pts** worth. Partial answers across many beats one perfect answer.              |
| C      | 240        | ~25 | 24 MC, ~1 min each. Easy ones first, then return.                                              |
| Buffer | —          | ~9  | Re-read Part A for completeness.                                                               |


If you have to choose Part B questions, prefer ones touching **components you personally worked on**. The question set is intentionally over-specified so different team members find different strengths.

---

# PART A — Project basics (480 pts, ~48 min)

> Every team member should be able to fully answer all of these. Each question is generic; answers are written using Santana as the example.

## A1. Describe your team's project: what does it do, and who is it for? *(40 pts, ~4 min)*

**Sample answer:** Project Santana is an automatic guitar tuner built around a Raspberry Pi 5. The user plugs their guitar into a USB audio cable, opens a web dashboard hosted by the Pi, picks a tuning preset (e.g., E Standard or Drop D) and a string, and presses **Tune**. A continuous-rotation servo, mechanically coupled to the tuning peg, rotates under closed-loop PID control until the detected pitch is within ±5 cents of the target for several consecutive frames. It is aimed at guitarists who want hands-free, fast retuning between songs in rehearsal or performance. The full stack (Spring Boot, FastAPI, MySQL, dashboard) runs on the Pi; an optional cloud VM stores user accounts, archives device logs, and issues authentication tokens.

*(A small diagram of guitar → ADC → Pi → servo → peg helps cement the score.)*

## A2. Draw or describe the high-level architecture of your project and the major subsystems. *(40 pts, ~4 min)*

**Sample answer:** Five subsystems:

1. **Browser dashboard** (HTML/CSS/JS) on the user's laptop or phone.
2. **Local Spring Boot backend** on the Pi (port 8081) — serves the static dashboard, exposes `/api/presets`, `/api/tuning/*`, `/api/skeleton/logs`, and validates JWTs.
3. **Python FastAPI Core** on the Pi (port 8001) — owns the `TuningSession` worker thread; exposes `GET /status`, `POST /tune`, `POST /stop`.
4. **Local MySQL 8** in Docker on the Pi (port 3306) — stores `preset`, `device_log`, `skeleton_log`.
5. **Remote Spring Boot backend** on a CS-506 VM (port 8080) + remote MySQL (port 3307) — handles JWT login/register and archives synced logs.

Data flows: User → dashboard → local backend → Python Core → audio/servo on guitar → audio loops back. Logs flow Pi → cloud every 30 s. Auth flows browser → cloud; cloud-issued JWT is then validated by the local backend.

## A3. What technologies / languages did your team use, and why each? *(40 pts, ~4 min)*

**Sample answer:**


| Layer             | Tech                          | Reason                                                                                                                  |
| ----------------- | ----------------------------- | ----------------------------------------------------------------------------------------------------------------------- |
| Embedded backend  | Java 21 / Spring Boot 4       | Course requirement; mature REST + JPA stack.                                                                            |
| Tuning core       | Python 3 / FastAPI / Uvicorn  | Python has the scientific stack; FastAPI gives Pydantic validation and async.                                           |
| Signal processing | NumPy, SciPy, custom YIN      | YIN is robust on plucked strings where the fundamental can be quieter than harmonics — better than autocorrelation/FFT. |
| Motor control     | `gpiozero` Servo + custom PID | Continuous-rotation servo + PWM is the simplest way to drive a tuning peg from the Pi.                                  |
| Database          | MySQL 8 in Docker             | Course requirement; Docker keeps the schema reproducible from `init.sql`.                                               |
| Frontend          | Vanilla HTML/CSS/JS           | No build step; small, ~1-file UI; works offline on the Pi.                                                              |
| Deployment        | Bash + systemd + AppCDS       | systemd auto-starts on boot; AppCDS cuts JVM startup time on the Pi.                                                    |
| CI                | GitLab CI/CD                  | Required by course; runs lint, build, test, coverage on every push.                                                     |


## A4. Describe a typical end-to-end user flow in your project. *(40 pts, ~4 min)*

**Sample answer:**

1. User browses to `http://<pi-ip>:8081/`. With no JWT in `localStorage`, the page redirects to `/login.html`.
2. User logs in or registers via `POST <remote>/api/auth/login` (or `/register`); cloud responds with a signed JWT and username, which the browser stores.
3. Dashboard reloads at `/`, shows the **Tuner** tab; `GET /api/presets` populates the preset dropdown and per-string grid.
4. User selects a preset and string, clicks **Tune** → `POST /api/tuning/start { targetHz, stringIndex, presetName, stringLabel }`.
5. Local backend forwards `POST /tune { target_hz, string_index }` to FastAPI, which spawns a worker thread running YIN + FreqToNote + (optional) PID/servo.
6. Frontend polls `GET /api/tuning/state` every 2 s; UI shows live `current_hz`, an `in_tune` / `flat` / `sharp` indicator, and a needle.
7. After 5 consecutive in-tune frames the session moves to `done`; user can stop earlier with **Stop**.
8. Each start/stop writes a `skeleton_log` row; `LogSyncScheduler` pushes unsynced rows to the cloud every 30 s.

## A5. Describe your team's process: sprints, roles, source-control workflow, code review. *(40 pts, ~4 min)*

**Sample answer:** Agile-style **Scrum** with three sprints (0/1, 2, 3). Each sprint had a rotating Scrum Master and Product Owner (see `ROLES.md`). Work is tracked as **GitLab Issues** labeled by area (`CS506: Backend Dev`, `CS506: Frontend Dev`, `CS506: Database`, `CS506: Architecture`, `CS506: Project Management`, `CS506: Documentation`, `CS506: Research`) and `Priority::*`. We had ~97 issues total over the semester (#1–#98 with #71 missing); 94 are closed. Branches follow `feature/<short-name>`; commits are short, imperative ("Add login validation"). Every change goes through a **Merge Request** with at least one peer review (see `DOCUMENTATION/code_review_guide.md`). The MR cannot merge until the GitLab CI pipeline (lint → build → test → coverage) is green on the `cs506` group runner.

## A6. What were the major milestones / deliverables across the semester? *(40 pts, ~4 min)*

**Sample answer:**

1. **Sprint 0** — Course scaffolding: `ROLES.md`, `STYLE.md`, `README.md`, `.gitignore`, logo, research reports (`RESEARCH/*.md` on signal processing, motors, sensors, processors).
2. **Walking Skeleton** (issue #30, `SKELETON.md`) — "Echo Log" feature: dashboard text box → local Pi DB → remote VM DB. Validated the hybrid offline-first connectivity with no audio or motor in the loop.
3. **Sprint 1** — Pitch detection (#21, #22, #25, #35–#37), motor (#24, #31, #38, #50), local DB & dashboard (#28, #29, #34, #45–#47), Walking Skeleton.
4. **Sprint 2** — FastAPI Core (#48), Java↔Python wiring (#49), full Pi deployment (#57, #67), AppCDS startup (#69), CI pipeline (#54).
5. **Sprint 3 / final** — JWT auth (#85, #92), custom tunings (#55, #83, #87, #90), real-string integration test (#59), CI coverage push (#98), repo cleanup & final docs (#97).

## A7. Describe your project's database schema and the major design decisions in it. *(30 pts, ~3 min)*

**Sample answer:** Two MySQL schemas (`database/init.sql` and `database/init.remote.sql`).


| Table          | Where          | Purpose                                                                                                |
| -------------- | -------------- | ------------------------------------------------------------------------------------------------------ |
| `preset`       | local + remote | id, name (unique), six DECIMAL(6,2) string frequencies, created_at. Seeded with E Standard and Drop D. |
| `device_log`   | local + remote | id, device_id, message TEXT, synced BOOL, created_at, synced_at. Pushed Pi → cloud.                    |
| `skeleton_log` | local + remote | Same shape as `device_log`; used by Walking Skeleton + tuning audit log.                               |
| `users`        | remote only    | id, username (unique), email (unique), password_hash, created_at.                                      |
| `device_info`  | remote only    | id, hostname (unique), ip, port (default 8081), registered_at. Pi self-registers via SSH tunnel.       |


JPA entities: `Preset`, `SkeletonLog`, `User`, `DeviceInfo`, `DeviceLog`. `spring.jpa.hibernate.ddl-auto=validate` on the local backend so Hibernate fails fast if the entity drifts from the table. `DECIMAL(6,2)` not `DOUBLE` for frequencies to avoid float drift.

## A8. How is your project's compute distributed? What runs where, and why? *(30 pts, ~3 min)*

**Sample answer:** Two physical machines:

- **Edge (Raspberry Pi 5):** local Spring Boot backend (port 8081), Python FastAPI Core (port 8001), local MySQL container (port 3306), the dashboard's static files, and the audio + servo hardware. Started by `deploy/santana-startup.sh` and supervised by two systemd units (`santana.service`, `santana-db.service`). All real-time code lives here so latency stays low.
- **Cloud (campus VM, behind WiscVPN):** remote Spring Boot backend (port 8080) and remote MySQL (port 3307), both run by `embedded/docker-compose.remote.yml`. Owns user accounts, JWT issuance, log archive, and device IP registration. Doesn't need to be real-time.

The Pi is reachable on a static LAN IP. The VM is only reachable through WiscVPN, which both the Pi (for log sync / auth) and the user's browser (for login) must be connected to. **Why split:** the device must work even if the cloud is unreachable (offline-first); the cloud is the system of record for logs and accounts.

## A9. How does your project handle failures and partial outages? *(30 pts, ~3 min)*

**Sample answer:** Designed offline-first with explicit graceful degradation:

- If the **Python Core** is unreachable, `TuningService` catches the `RestClientException`, sets `TuningState.Status.ERROR`, and the dashboard shows a failure banner instead of freezing.
- If **hardware libs are missing** (`sounddevice` or `gpiozero`), conditional imports leave them as `None` and the session falls back to mock or listen-only mode at startup — no crash.
- If the **remote backend is unreachable**, `LogSyncScheduler` swallows the exception, leaves rows `synced = false`, and retries on the next 30-second tick (eventual consistency).
- **Expired/invalid JWT** → frontend redirects back to `/login.html` instead of breaking silently.
- **Concurrent start/stop** races inside `TuningSession` are closed by a coarse `_transition_lock` and a fine `_lock`, so the worker thread can never be split-brained.
- **Audio silence / low confidence** is gated (RMS > 0.02, confidence ≥ 0.8); the motor `stop()`s when there's no signal.

## A10. Does your project have multiple runtime modes / configurations? Describe them. *(20 pts, ~2 min)*

**Sample answer:** Yes — three:

- **`mock`** (no hardware, simulated convergence) for laptop dev and unit tests; no audio, no servo.
- **`listen_only`** (real audio, no motor) for manual-tuner mode and bench testing without the servo wired up.
- **`motor`** (full closed loop, default on Pi) — real audio + PID-driven servo.

Mode is resolved in `TuningSession._resolve_requested_mode()` by checking, in order: explicit argument → `TUNING_MODE` env var → `MOCK_HARDWARE=true` → `MOCK_MOTOR=true` → default `motor`. Aliases (`live`, `full`, `manual`, `monitor`, `adc_only`) collapse to the canonical three. Lets the same JAR/Python code run on a laptop, a bench rig, or the deployed Pi without code changes.

## A11. Describe a key algorithm or data-processing technique your project uses, and why you chose it. *(20 pts, ~2 min)*

**Sample answer:** **YIN pitch detection** (de Cheveigné & Kawahara, 2002), implemented in `embedded/note_control/yin_pitch.py`. It estimates the fundamental frequency of an audio frame in four steps: squared difference function, cumulative-mean-normalized difference (CMND), absolute threshold, parabolic interpolation. We chose YIN over FFT (whose linear bin spacing gives ~225 cents per bin at low E — useless for ±5-cent tuning) and over autocorrelation (which often picks octave-up harmonics on plucked strings because the second harmonic is louder than the fundamental). YIN's CMND specifically dips deeper at the fundamental than at harmonics, so it locks onto the real period.

## A12. How is security handled in your project? *(30 pts, ~3 min)*

**Sample answer:** JWT-based stateless auth, end-to-end:

1. The **remote backend** is the only token issuer (`POST /api/auth/register` and `/login` in `AuthController`). Passwords are **BCrypt**-hashed (cost 10); the raw password is never stored or logged.
2. Tokens are **HMAC-SHA**-signed JWTs (jjwt library) with claims `sub` (email), `username`, `userId`, `iat`, `exp` (default 7 days).
3. Both backends share a base64-encoded `jwt.secret` so the **local Pi backend** can validate tokens it never minted.
4. Each backend has a `JwtAuthenticationFilter` (extends `OncePerRequestFilter`) inserted before `UsernamePasswordAuthenticationFilter`. It reads `Authorization: Bearer <token>`, calls `JwtUtils.isValid()`, and on success places a `UsernamePasswordAuthenticationToken` in the `SecurityContextHolder`.
5. `SecurityConfig` is **stateless** (`SessionCreationPolicy.STATELESS`), CSRF disabled (no cookies), HTTP basic and form login disabled. Static pages are `permitAll`; everything under `/api/**` is `authenticated`.
6. Identical 401 message for bad email vs bad password prevents user enumeration.
7. `GlobalExceptionHandler` (`@RestControllerAdvice`) converts errors into `{"error": "..."}` JSON.

## A13. How is your project deployed? *(30 pts, ~3 min)*

**Sample answer:** One-shot install with `deploy/santana-setup.sh`: installs apt packages, creates `embedded/.venv`, installs Python deps from `core/requirements.txt` and `note_control/requirements.txt`, builds the local backend fat JAR with `./gradlew bootJar`, generates an **AppCDS** archive (`app.jsa`) for ~50 % faster JVM startup, and writes default `deploy/santana.env`.

`deploy/santana-startup.sh` orchestrates startup in order: (1) start MySQL via Docker Compose; (2) wait for `mysqladmin ping`; (3) start FastAPI under uvicorn, wait for `/status`; (4) launch the JAR with `-XX:SharedArchiveFile=app.jsa`. Two systemd units (`santana-db.service`, `santana.service`) bring it all up on boot.

The remote VM is just `docker compose -f docker-compose.remote.yml up`, which runs MySQL on 3307 and the API container on 8080.

## A14. How does your project externalize configuration? *(20 pts, ~2 min)*

**Sample answer:** Two layers. **Spring** reads `application.properties` with `${ENV_VAR:default}` placeholders (`spring.datasource.password=${DB_PASSWORD:santana}`, `remote.base-url=${REMOTE_BASE_URL:http://...}`). **The deploy stack** sources `deploy/santana.env` before launching, so changing a port, GPIO pin, or PID gain doesn't require a rebuild. Important env keys: `MOCK_HARDWARE`/`MOCK_MOTOR` (mode selection), `AUDIO_DEVICE_INDEX`, `SERVO_GPIO_PIN`, `PID_KP/KI/KD`, `REMOTE_BASE_URL`, `CORE_PORT`, `BACKEND_PORT`, `BACKEND_JVM_OPTS` (Pi-friendly: `-Xms128m -Xmx256m -XX:+UseSerialGC`). FastAPI reads its own knobs (`TUNING_MODE`, `AUDIO_DEVICE_INDEX`) from `os.getenv` directly. Following 12-factor: secrets and host-specific values stay outside the repo.

## A15. What is the role distribution on your team? *(20 pts, ~2 min)*

**Sample answer:** Three rotating role pairs across the three sprints (`ROLES.md`): Sprint 0/1 Scrum Master Sam Odell, Product Owner Max Zeaman; Sprint 2 Scrum Master Mugdh Tyagi, Product Owner Kyran Sinha; Sprint 3 Scrum Master Matthew Kasper, Product Owner Jack Kienbaum. **Scrum Master** responsibilities: standups, MR triage, sprint demos; **Product Owner**: backlog and acceptance criteria. All members write code; specialization happened informally — for example, whoever built `pid.py`/`pwm_motor.py` also calibrated kp/ki/kd, and whoever prototyped JWT also owned the login/register flow.

## A16. What testing did you build into your project? *(40 pts, ~4 min)*

**Sample answer:** Five-stage GitLab CI pipeline (`.gitlab-ci.yml`):

1. **`python_lint`** — pylint over `embedded/`, JSON code-quality artifact.
2. **`python_test`** — runs `run_control_test`, `yin_test`, `FreqToNote_test`, and pytest on `test_tuning_session.py` with `pytest-cov` cobertura coverage.
3. **`java_lint_build`** — `./gradlew build -x test` on both backends with **Checkstyle**.
4. **`java_test`** — JUnit 5 + Mockito + MockMvc; uses **H2** in-memory DB; **JaCoCo** for coverage; a `doLast` block prints `Total coverage: XX.XX%` for the GitLab regex.
5. **`frontend_test`** — Node `--test` runner over `frontend-tests/*.test.mjs` with `c8` cobertura coverage on `tuner-helpers.js`.

Coverage feeds GitLab's project-level coverage badge from all three languages. Issue **#98** drove the final coverage push.

## A17. What was the hardest integration problem and how was it solved? *(40 pts, ~4 min)*

**Sample answer:** Closing the closed-loop end-to-end: dashboard → Java → Python → audio → servo → guitar → audio → loop. Specifically:

- At first, `TuningService.start/stop` had only TODOs (issue #49). We added a `RestTemplate` call to FastAPI's `/tune` and `/stop`, plus a `getState()` that GETs `/status` every 2 s and folds `current_hz`, `confidence`, `detected_note`, `tuning_result`, `hardware_mode`, and `motor_enabled` into the `TuningState` returned to the frontend.
- **Concurrency**: two simultaneous `start()` calls used to leave a stale audio buffer (the `_audio_callback` was writing into the buffer while the new YIN call read it). Fixed by introducing `_transition_lock` (coarse) + `_lock` (fine) and zeroing `self.buffer` *only after* the prior worker is joined.
- **PID transient state**: a long pause between sessions produced a multi-second `dt` that saturated the integrator on the first step. Fixed by adding `Pid.reset()` and calling it from `TuningSession.start()` and `PWMMotor.reset()`.
- **PWMMotor constructor swap (#50)**: `Pid(kp, kp, kd)` → `Pid(kp, ki, kd)` plus a unit test asserting gain pass-through.

---

# PART B — Implementation specifics (480 of 960 pts, ~48 min)

> 30+ generic candidate questions follow. Pick ones you can fully or partially answer; aim for **600+ pts** of attempts. Don't perfect any one — partial credit beats one heroic answer.

## Group I — Backend / API design

### B1. Walk through one REST endpoint in your project from HTTP request to database. *(40 pts, ~4 min)*

**Sample answer:** Take `POST /api/tuning/start`:

1. Browser sends `{ targetHz: 110.0, stringIndex: 4, presetName: "E Standard", stringLabel: "A2" }` with `Authorization: Bearer <jwt>`.
2. `JwtAuthenticationFilter.doFilterInternal` validates the token via `JwtUtils.isValid` and places `UsernamePasswordAuthenticationToken` in `SecurityContextHolder`.
3. Spring routes to `TuningController.start(@RequestBody TuningRequest)` (a Java record DTO).
4. `TuningService.start()` (`@Service` singleton) POSTs `{ target_hz, string_index }` to `http://localhost:8001/tune` via `RestTemplate`. On success it builds an `ACTIVE` `TuningState`.
5. Controller calls `SkeletonLogService.createLog("pi-001", "Tuning Started: ...")`. The service wraps `SkeletonLogRepository.save()`, which Spring Data JPA translates into `INSERT INTO skeleton_log ...`.
6. Returns `200 OK` with `TuningState` JSON via Jackson.
7. Later, `LogSyncScheduler@Scheduled(fixedRate=30_000)` finds the unsynced row and POSTs it to the remote backend's `/api/logs/sync`.

### B2. Describe how layered architecture (e.g., Controller → Service → Repository) is used in your project, and why. *(20 pts, ~2 min)*

**Sample answer:** Each layer has one job. **Controller** is HTTP only — request/response, validation, status codes. **Service** is business logic, scheduling, IPC, and is the only place that mutates `TuningState`. **Repository** is `extends JpaRepository<T, ID>` — no SQL written, methods generated from names (`findBySyncedFalse`, `findByName`). Result: swapping MySQL for Postgres only touches the repo, swapping the call to FastAPI only touches the service, and swapping JSON for XML only touches the controller annotations. It also makes mocking trivial in tests (mock the repo, test the service in isolation).

### B3. Explain how dependency injection works in your project. Give a concrete example. *(20 pts, ~2 min)*

**Sample answer:** Constructor injection throughout — for example, `TuningController(TuningService, SkeletonLogService)`, `TuningService(@Value("${core.base-url}") String, RestTemplate)`, `SecurityConfig(JwtAuthenticationFilter)`. Spring scans `com.santana.localbackend.*`, sees `@RestController`, `@Service`, `@Repository`, `@Component` (the JWT filter), wires them automatically, and respects `@Value` for `application.properties` injection. Constructor injection makes fields `final`, makes dependencies obvious, and makes the class testable without Spring (just `new TuningService(mockRestTemplate, "http://x")`).

### B4. How do different services / processes / tiers in your project communicate? *(40 pts, ~4 min)*

**Sample answer:** Three communication channels:

- **Browser ↔ Local backend** — HTTPS-style HTTP/JSON. Static files (`index.html`, `login.html`) plus REST under `/api/*`. State polled every 2 s.
- **Local backend ↔ Python Core** — HTTP/JSON over `localhost:8001`. Java's `RestTemplate` POSTs `/tune` and `/stop`, GETs `/status`. Both processes on the same Pi but cleanly separated for language reasons (Java has Spring, Python has the scientific stack).
- **Local backend ↔ Remote backend** — HTTP/JSON over `${remote.base-url}/api/*`. `LogSyncScheduler@Scheduled(fixedRate=30_000)` POSTs unsynced logs to `/api/logs/sync`. Browser also talks directly to the remote for `/api/auth/login` and `/register`.
- **JWT** is the shared identity primitive: the remote backend is the *only* issuer, both backends share the same base64 secret, so a token from cloud auth can be validated on the Pi without a network call.
- **Audio** is in-process between sounddevice → numpy buffer → YIN inside the Python Core — no cross-service IPC for the hot loop.

### B5. How do you validate incoming requests? *(20 pts, ~2 min)*

**Sample answer:** Two ways. **Pydantic** in FastAPI: `TuneRequest` declares `target_hz: float = Field(..., gt=0)` and `string_index: int = Field(..., ge=0, le=5)`, so malformed bodies fail with `422` before reaching the handler. **Bean Validation** in Spring: controller params are annotated `@Valid`, request DTOs (`RegisterRequest`, `LoginRequest`) carry `@NotBlank`, `@Email`, `@Size(min=8)`, etc., and `MethodArgumentNotValidException` is caught by `GlobalExceptionHandler` (`@RestControllerAdvice`) into a `400` with `{"error": "field: msg, ..."}`. Manual nullable checks (`hostname.isBlank()`) exist where annotation validation is overkill.

### B6. How does your project handle errors and turn them into responses? *(20 pts, ~2 min)*

**Sample answer:** Three layers. **Controller-local** throws `ResponseStatusException` for business-rule violations (`409 Conflict` for duplicate email, `401 Unauthorized` for bad password). **`@RestControllerAdvice`** (`GlobalExceptionHandler`) catches both `ResponseStatusException` and `MethodArgumentNotValidException` and wraps them in a consistent `{"error": "..."}` JSON shape, so clients always get a parseable body instead of Spring's empty default. **Service-internal** failures (e.g., `RestClientException` when the Python Core is unreachable) are caught by the service itself and converted into a `TuningState.ERROR` with a human-readable message — never a 500.

## Group II — Database

### B7. Walk through your project's full schema and explain each design decision. *(40 pts, ~4 min)*

**Sample answer:** Five tables across two near-identical schemas (the remote schema adds `users` and `device_info`).

- `preset(id PK, name UNIQUE, string0..5 DECIMAL(6,2), created_at)` — `DECIMAL` not `DOUBLE` to avoid binary float drift on hand-typed frequencies; `name UNIQUE` lets us upsert.
- `device_log` and `skeleton_log` — same shape: `(id, device_id, message TEXT, synced BOOLEAN, created_at, synced_at)`. Two tables exist because `device_log` is the *remote* archive of synced events and `skeleton_log` is the *local* source of truth that's still being created locally.
- `users(id, username UNIQUE, email UNIQUE, password_hash, created_at)` — both columns unique because email is the login key, username is the human-readable display name (and the JWT principal vs. claim split).
- `device_info(id, hostname UNIQUE, ip, port DEFAULT 8081, registered_at ON UPDATE CURRENT_TIMESTAMP)` — the Pi self-registers its own LAN IP so a roaming device can still be found.

All schema changes go in `init.sql` / `init.remote.sql`; Hibernate is `ddl-auto=validate` so it never edits live tables. Seed data uses `INSERT ... ON DUPLICATE KEY UPDATE` so reseeding is idempotent.

### B8. Why MySQL? Why Docker Compose? *(20 pts, ~2 min)*

**Sample answer:** MySQL is the course requirement and JDBC support is mature in Spring Data JPA. Docker Compose pins MySQL **8.0**, mounts `init.sql` as a one-shot init script, declares a healthcheck (`mysqladmin ping`), and a named volume (`local-db-data`) so data survives container restarts. We get a reproducible DB on every machine — Pi, dev laptop, CI runner — with one command (`docker compose up -d`). Local exposes 3306; remote exposes 3307 to avoid clashing with a local MySQL on the same machine.

### B9. Show one entity in your project and explain the ORM / annotation choices. *(20 pts, ~2 min)*

**Sample answer:** `Preset.java`:

- `@Entity` + `@Table(name="preset")` maps the class to a DB table.
- `@Id` + `@GeneratedValue(strategy = GenerationType.IDENTITY)` makes `id` an auto-incrementing PK.
- `@Column(name="string5", nullable=false)` maps each field to a column with `NOT NULL`. Field type `BigDecimal` mirrors `DECIMAL(6,2)` exactly, no float rounding.
- JPA requires a no-arg constructor; we use a public no-arg + getters/setters because Hibernate uses reflection.
- `@Column(nullable=false, unique=true)` on `name` lets `findByName(...)` use a unique index and lets seed-data upserts be idempotent.

### B10. How do you keep the schema and the code in sync over time? *(20 pts, ~2 min)*

**Sample answer:** Schema lives in version control (`database/init.sql` and `init.remote.sql`) — those scripts are the source of truth and run automatically when a fresh Docker MySQL container starts. Spring is configured `spring.jpa.hibernate.ddl-auto=validate`, which means Hibernate refuses to start if a `@Column` doesn't match a column in the live schema. So a forgotten DDL update fails *at boot* on the developer's machine rather than producing silent runtime bugs. We don't use a migration tool (Flyway/Liquibase) — schema changes happen rarely enough that hand-edited `init.sql` + DROP-and-rebuild of the local container is faster.

## Group III — Authentication & security

### B11. Explain the authentication lifecycle in your project from registration to a protected request. *(40 pts, ~4 min)*

**Sample answer:**

1. **Register** — `POST /api/auth/register {username, email, password}` hits `AuthController.register`. `AuthService.register` checks `existsByEmail` and `existsByUsername` (409 on conflict), `BCrypt`-hashes the password, saves the `User`, and calls `JwtUtils.generateToken(user)` to mint a token with claims `sub=email`, `username`, `userId`, `iat`, `exp = now + 7 d`.
2. **Browser** stores `{token, username}` in `localStorage` and from then on attaches `Authorization: Bearer <token>` on every fetch.
3. **Login** is the same minus the create — `BCrypt.matches(rawPwd, user.passwordHash)`; identical error string for bad email or bad password to prevent user enumeration.
4. **Protected request** — `JwtAuthenticationFilter.doFilterInternal` strips `Bearer` , calls `JwtUtils.isValid(token)` (parses claims and verifies HMAC; expired/tampered → `false`), extracts the email, loads the `User` (remote) or just trusts the email (local Pi), and places the `UsernamePasswordAuthenticationToken` in `SecurityContextHolder`.
5. `SecurityConfig` says `/api/**` requires `authenticated()`, so missing/bad tokens get `401`.
6. Stateless: no `JSESSIONID`, no CSRF token, no in-memory user list.

### B12. What is your password storage strategy and why? *(20 pts, ~2 min)*

**Sample answer:** **BCrypt** via Spring Security's `BCryptPasswordEncoder`, default cost 10. Plain hashes (SHA-256, MD5) are too fast — a modern GPU brute-forces SHA-256 at billions of guesses per second. BCrypt is intentionally slow with an adjustable cost factor (~100 ms per hash), uses a **per-user random salt** baked into the hash so two users with the same password get different hashes, and is rainbow-table-resistant. The only thing in our DB is `password_hash` — no separate salt column needed because BCrypt embeds it.

### B13. Where does authentication state live in your system, and how do different services verify it? *(20 pts, ~2 min)*

**Sample answer:** Stateless — auth state lives entirely in the **JWT** the client carries. The remote backend is the only token issuer; both backends share a base64-encoded `jwt.secret` so the local Pi backend uses `Keys.hmacShaKeyFor(decoded)` and `Jwts.parser().verifyWith(key).parseSignedClaims(token)` to validate without a network call. There is **no** shared session store, no Redis, no callback to the remote backend on each request. The cost is that revocation is hard — if a token is compromised before its `exp`, we'd need to rotate the secret or add a deny-list. We accepted that trade for the simplicity of a fully stateless, offline-tolerant Pi.

### B14. What attack surfaces did your project address (or knowingly defer)? *(20 pts, ~2 min)*

**Sample answer:** Addressed: SQL injection (parameterized JPA), password storage (BCrypt), user enumeration (same `401` for both), token forgery (HMAC-signed JWT), CORS (configured per-origin in remote `SecurityConfig`), input validation (Pydantic + `@Valid`). Deferred / intentional: CSRF disabled (we're a JSON API with `Authorization` header, not cookies); CORS allowed-origin pattern is `*` (would tighten in production); JWTs in `localStorage` (vulnerable to XSS if we ever ship user-generated content — fine since we control all UI strings); no rate-limiting on `/api/auth/login` (would add `bucket4j` or `nginx limit_req` in production).

## Group IV — Algorithms / domain logic

### B15. Walk through the most algorithmically complex piece of code in your project. *(40 pts, ~4 min)*

**Sample answer:** **YIN pitch detection** (`embedded/note_control/yin_pitch.py`). Four canonical steps plus pre/post-processing:

1. **Pre-process** — subtract the mean (DC removal); reject frames below `rms_threshold` (silence gate); 4th-order Butterworth bandpass at [60, 400] Hz; trim the first 20 ms of transients; multiply by a Hann window to limit spectral leakage.
2. **Difference function** `d[τ] = Σ (x[i] − x[i+τ])²` for τ ∈ [1, τ_max]. A true period τ makes the sum near zero.
3. **Cumulative-mean-normalized difference (CMND)** — `cmnd[τ] = d[τ] · τ / Σ_{k≤τ} d[k]`, with `cmnd[0] = 1`. Flattens YIN's natural growth with τ.
4. **Absolute threshold** — first τ ≥ 2 with `cmnd[τ] < 0.1`; slide right while `cmnd[τ+1] < cmnd[τ]` to find the local minimum (avoids settling on a shoulder).
5. **Parabolic interpolation** — fit a parabola through `(τ−1, τ, τ+1)` of CMND and refine to fractional τ.
6. Output `frequency = sample_rate / τ_refined`, `confidence = 1 − cmnd[τ]` ∈ [0, 1].

Returns `(None, 0.0)` on silence, no valid dip, or `τ_refined ≤ 0`.

### B16. Why did your project choose this algorithm/approach over alternatives? *(20 pts, ~2 min)*

**Sample answer:** We picked YIN over FFT and autocorrelation. FFT bins are linearly spaced, so at low frequencies a single bin spans many cents (44100 / 4096 ≈ 10.7 Hz, which is ~~225 cents at E2 — useless for ±5-cent tuning). Plain autocorrelation also picks octave-up harmonics on plucked strings because the second harmonic is often louder than the fundamental. YIN's CMND specifically dips deeper at the fundamental than at harmonics, and parabolic interpolation gives sub-bin resolution. We get reliable ±5-cent accuracy with a 4096-sample frame (~~93 ms latency at 44.1 kHz).

### B17. How does your project map raw measurements onto user-facing categories? *(20 pts, ~2 min)*

**Sample answer:** `FreqToNote` precomputes `upper = f_target * 2^(5/1200)` and `lower = f_target / 2^(5/1200)` for each string at construction (5 cents = ratio 1.00289). On each frame: drop if `confidence < 0.8` ("waiting_for_signal"); reject if `freq` is outside [60, 400] Hz ("out_of_range"); else `freq < lower → flat`, `freq > upper → sharp`, otherwise `in_tune`. We use cents (logarithmic) instead of Hz because a fixed Hz tolerance is too tight on bass strings (low E ±5 c ≈ ±0.24 Hz) and too loose on treble (high E ±5 c ≈ ±0.95 Hz).

### B18. Describe a control loop, optimization, or feedback mechanism in your project. *(40 pts, ~4 min)*

**Sample answer:** **PID controller** in `embedded/note_control/pid.py`, called from `pwm_motor.py`. `step(error, time)` returns `kp·error + ki·∫error dt + kd·d(error)/dt` where `error = target_hz - measured_hz`.

- **P** drives the servo proportionally to how far off pitch we are.
- **I** removes residual offset — without it the servo would stop just short of in-tune because P alone goes to zero too quickly when the error is small.
- **D** damps overshoot — without it the servo oscillates around the target.

Implementation details that mattered: a `_previous_time = -1` sentinel so the first call doesn't see a huge `dt` and saturate; `Pid.reset()` clears `_integral`, `_previous_error`, `_previous_time` between sessions (long-pause `dt` would otherwise saturate the integrator); `PWMMotor.control_step` negates the raw command (sign convention for the servo wiring), applies `control_offset` to bias against gear backlash, then clips to `[-0.9, 0.9]` (slightly inside `[-1, 1]` for the gpiozero bounds check); a `stop_deadband=0.015` keeps the motor quiet when `|raw| < 0.015`.

### B19. How does your project handle noisy / flaky / single-frame measurements? *(20 pts, ~2 min)*

**Sample answer:** Hysteresis. One in-tune frame can happen by luck — the string is decaying through the target frequency, or YIN's parabolic refinement landed on the right bin for that one frame. Requiring `IN_TUNE_DETECT = 5` consecutive frames before transitioning the session to `done` avoids "claimed in tune" false positives. An `out_of_tune` reading decrements the counter (clamped at 0), so a single glitch resets progress without throwing away earlier in-tune frames. We also gate the motor itself on YIN confidence ≥ 0.75 — a noisy frame doesn't cause the servo to twitch.

## Group V — Concurrency / threading

### B20. Walk through any concurrency / threading design in your project. Why those specific synchronization primitives? *(40 pts, ~4 min)*

**Sample answer:** `TuningSession` has **two locks** plus a stop event:

- `_lock` is a fine-grained data lock. It guards reads/writes of `current_hz`, `confidence`, `detected_note`, `tuning_result`, `status`, and `buffer`. Held briefly. `get_status()` only takes this lock so a slow `start()` never blocks a 2-second status poll.
- `_transition_lock` is a coarse lifecycle lock. It serializes the entire `start()` and `stop()` sequence: signal the old worker to stop, join it, zero the audio buffer, reset PID state, set new `target_hz` and `string_index`, spawn a new daemon thread. Without it, two simultaneous `start()` calls could both observe the prior thread, both join it, and both spawn a new worker — a TOCTOU on the worker handle.

Splitting them was important: with one lock we'd either drop status polls during a `start()` or open the TOCTOU window. The audio callback writes into `self.buffer` from sounddevice's C thread *without* holding `_lock`; the worker reads `self.buffer.copy()`. CPython's GIL makes contiguous-array writes atomic enough in practice; we documented that a true free-threaded runtime would need a dedicated lock there.

On the Java side, `TuningService.currentState` is `volatile` and methods are `synchronized` so multiple HTTP request threads can read state without seeing a half-updated reference.

### B21. Describe a race condition you hit in development and how you fixed it. *(20 pts, ~2 min)*

**Sample answer:** Calling `start()` twice in rapid succession (e.g., user double-clicks **Tune**) used to produce a "confidence high on the very first frame, then garbage" sequence. Cause: the prior worker's sounddevice callback was still writing into `self.buffer` after we'd zeroed it at the top of the new `start()`, so YIN saw a half-overwritten buffer and locked onto a phantom pitch. **Fix**: introduced `_transition_lock` and moved `self.buffer = np.zeros(FRAME_SIZE)` to *after* the prior worker is joined (`prior_thread.join(timeout=1.0)`). Also added `Pid.reset()` in the same critical section so the new session doesn't inherit a saturated integrator.

## Group VI — Frontend

### B22. Walk through your frontend's flow with the relevant code hooks. *(40 pts, ~4 min)*

**Sample answer:** `index.html` runs an IIFE so nothing leaks onto `window`. On load:

1. If `localStorage.token` is missing → redirect to `/login.html`.
2. `loadPresets()` does `apiGet("/api/presets")` and populates the `<select>` and string grid; falls back to a hardcoded array if the API errors.
3. `populatePresets()`, `renderStringGrid()`, `updateFreqDisplay()` build the DOM.
4. `checkConnection()` pings `/api/tuning/state` and toggles the green/red status dot.
5. **Tune** click → `apiPost("/api/tuning/start", {targetHz, stringIndex, presetName, stringLabel})`, then `setInterval` polls `/api/tuning/state` every 2 s and updates the needle, current-Hz display, and status banner. The poll auto-stops when `state.status !== "ACTIVE"`.
6. **Logs** tab uses lazy loading — `apiGet("/api/skeleton/logs")` runs only the first time the tab is opened, and re-renders on **Refresh**.
7. **Custom Tunings** tab fetches the same presets, gates Save/Update/Delete by `presetId === "new"`, and `POST/PUT/DELETE` to `/api/presets[/{id}]`. Seeded presets are filtered out of the editable list.

### B23. How is your frontend code organized for testability? *(20 pts, ~2 min)*

**Sample answer:** The IIFE in `index.html` keeps state private but makes unit testing impossible because nothing's exported. We split pure helpers into `tuner-helpers.js` with a UMD wrapper: in the browser it attaches `SantanaTunerHelpers` to `window`; under Node it sets `module.exports`. Pure helpers — `noteToFrequency`, `generateVariants`, `centsBetween`, `indicatorState`, `renderLogTable` — live there with no DOM access. `frontend-tests/tuner-helpers.test.mjs` runs them under Node's built-in test runner, and `c8` produces a cobertura report that feeds GitLab's coverage badge alongside Java/Python.

### B24. What's your frontend technology choice and why? *(10 pts, ~1 min)*

**Sample answer:** Vanilla HTML/CSS/JS, no framework. The dashboard is small (one tuning page, one logs page, one custom-tunings page), so React/Vue would add a build step and bundle size for no gain on a Pi. Spring Boot already serves `static/` directly. There's no Node-level dependency to install on the Pi or in CI. Cost: one ~600-line `index.html`, controlled with strict CSS scoping and an IIFE.

## Group VII — DevOps / CI / deployment

### B25. Walk through your CI pipeline. *(40 pts, ~4 min)*

**Sample answer:** Five sequential stages, all on the `cs506` GitLab group runner:

1. **`python_lint`** — `python:3.11`, installs core + note_control + pylint-gitlab, runs `pylint --recursive=y embedded/`, emits `codeclimate.json` as a code-quality artifact, `allow_failure: true`.
2. **`java_lint_build`** — two parallel jobs on `eclipse-temurin:21`, one per backend: `./gradlew build -x test` runs Checkstyle and produces `*.jar` artifacts. `allow_failure: true`.
3. **`python_test`** — runs three module test scripts and `pytest test_tuning_session.py -v --cov=embedded --cov-report=xml`. Coverage regex `TOTAL.*? (...)%` feeds GitLab.
4. **`java_test`** — `./gradlew test jacocoTestReport` for both backends. `build.gradle` adds a `doLast` block that prints `Total coverage: XX.XX%`, matched by the GitLab `coverage:` regex; XML feeds the `jacoco` `coverage_report`.
5. **`frontend_test`** — `node:22-alpine`, `npm install`, `npm run coverage` (Node `--test` + `c8` cobertura). Regex `Lines\s*:\s*([\d.]+)`.

Net effect: every push runs lint + build + test + coverage across three languages, with coverage artifacts visible on the MR.

### B26. What performance optimizations did your project apply? *(20 pts, ~2 min)*

**Sample answer:** Three categories.

- **JVM startup**: built a fat JAR with `bootJar` and used **AppCDS** (`-XX:ArchiveClassesAtExit=app.jsa` on a training run, then `-XX:SharedArchiveFile=app.jsa` on production launches). Cut Pi cold start by tens of percent. Paired with `-Xms128m -Xmx256m -XX:+UseSerialGC` to keep the footprint low on a 4-GB Pi.
- **Audio loop**: zero-copy `numpy` ring buffer (`buffer[:-n] = buffer[n:]; buffer[-n:] = new`), hop size of 1024 samples (~23 ms), bandpass filter pre-FFT to keep YIN's search range tight, RMS gate to skip silence frames entirely.
- **Database / API**: lazy-load logs only when the Logs tab is opened (no startup roundtrip); `findBySyncedFalse()` uses a Spring Data derived query backed by an index implicit on `synced` for the small row counts we deal with. The 30-second `@Scheduled` sync rate is intentionally slow — eventual consistency is fine for audit logs.

### B27. How does your project auto-start / supervise its services on a deployed machine? *(20 pts, ~2 min)*

**Sample answer:** Two systemd units in `deploy/`:

- `santana-db.service` brings up the local MySQL Docker container on boot (independent so the DB stays available even if the app stack restarts).
- `santana.service` runs `santana-startup.sh`, which waits for MySQL health, starts uvicorn, waits for `/status`, then launches the JAR with the AppCDS archive. `enable` then `start` once.

The split lets us `systemctl restart santana.service` (e.g., to pick up new code) without bouncing MySQL — the DB stays up, presets and logs persist. Document any `Restart=` policy in `deploy/*.service`; our repo focuses on deterministic startup scripts.

### B28. How does your system handle service discovery or dynamic addresses? *(10 pts, ~1 min)*

**Sample answer:** Two paths. **Pi → cloud** is a fixed `${REMOTE_BASE_URL}` env var (the cloud VM has a stable address). **Cloud → Pi** *was* `device_info` (the Pi self-registered its LAN IP via SSH-tunneled `POST /api/device/register`, and other clients did `GET /api/device/ip?hostname=pi-001`); we later moved to a static reserved IP on the Pi but kept the contract for forward-compat with roaming devices.

## Group VIII — Project management & Agile

### B29. How are issues organized in your tracker, and how did your team prioritize? *(20 pts, ~2 min)*

**Sample answer:** All work tracked as GitLab issues #1–#98 (with #71 missing). Labels group by area: `CS506: Backend Dev`, `CS506: Frontend Dev`, `CS506: Database`, `CS506: Architecture`, `CS506: Project Management`, `CS506: Documentation`, `CS506: Research`, `CS506: GenAI`, plus `Priority::*` (including oddball names like both `Priority::0_High` and `Priority::2_High` in GitLab's catalog), and `MCP tool-created issue` for AI-assisted backlog generation. We treated `CS506: *` labels as our backlog "epic" axes and Priority labels as the within-axis sort. Sprint planning docs (`DOCUMENTATION/Sprint Planning/SPRINT2_PLAN.md`) explicitly call out dependencies (e.g., **F** depends on **H, I**; **G** depends on **F, C**) and weights, so we never shipped a frontend feature before its backend lift.

### B30. Did your team build a Walking Skeleton? Describe it. *(20 pts, ~2 min)*

**Sample answer:** Yes — the "Echo Log" feature in `SKELETON.md` and issue **#30**: a textarea on the dashboard whose contents traverse the *entire* hybrid stack — browser → local Spring Boot → local MySQL → `LogSyncScheduler` → remote Spring Boot → remote MySQL — and a confirmation timestamp comes back. Audio and motor were intentionally excluded; the Walking Skeleton's job is to **prove the architecture** before complicating it. Verification checklist: type a message, confirm row in local DB, confirm 200 from sync, confirm row in remote DB, confirm UI shows the round-trip timestamp. Validated offline-first persistence with eventual sync long before YIN was integrated.

### B31. Describe how your project evolved across sprints — what changed and why? *(20 pts, ~2 min)*

**Sample answer:** Sprint 0/1: research-heavy (sensors, motors, processors), sprint scaffolding, Walking Skeleton. Sprint 2: integration (FastAPI Core #48, Java↔Python wiring #49, full Pi deployment #57, AppCDS #69, CI #54). Sprint 3: hardening (JWT auth #85, custom tunings #55/#83/#87, real-string integration test #59, coverage #98, doc cleanup #97). Lessons that drove changes: weekly demos uncovered missing `RestTemplate` mocks (added in #49 tests); the kp/ki bug (#50) was caught only after closed-loop hardware testing, motivating issue #82 (verify subsystems separately *before* full integration). The `MCP tool-created issue` label tracks where we used AI tooling to seed the backlog wave for sprint 2 (#65).

### B32. How did your team handle code review? *(20 pts, ~2 min)*

**Sample answer:** Every change goes through a GitLab **Merge Request** off a `feature/<short-name>` branch, with at least one peer reviewer required by the GitLab settings. The reviewer checklist is documented in `DOCUMENTATION/code_review_guide.md` (refreshed for Sprint 2 in issue #78). MRs cannot merge until **all** five CI stages pass (lint + build + test + coverage), so reviewers don't waste time on broken builds. Discussion happens in inline comments on the MR diff; threads must be marked resolved before merge. Commit messages are short, imperative ("Add login validation"), and rebases are preferred over merge commits to keep history linear.

## Group IX — Testing & quality

### B33. How do you test concurrency / threading in your project? *(40 pts, ~4 min)*

**Sample answer:** `embedded/note_control/test_tuning_session.py` patches `threading.Thread` with a `FakeThread` so `start()` doesn't actually spawn a real worker, and `time.sleep` with no-ops, making tests deterministic. Coverage:

- **Mode resolution** — explicit arg > `TUNING_MODE` env > `MOCK_HARDWARE` > `MOCK_MOTOR` > default `motor`. Test each branch with `monkeypatch.setenv` and assert `session.hardware_mode`.
- **Lock semantics** — fire two simultaneous `start()` calls (under FakeThread) and assert only one new worker is spawned and the prior is joined exactly once.
- **Audio callback ring buffer** — synthesize two consecutive blocks of `HOP_SIZE` samples, assert the buffer is shifted left and the new samples land at the tail.
- **Mock convergence** — drive `_run_mock` with a known target and assert the simulated freq monotonically approaches it within tolerance over N steps.
- **Live loop with mocked `sd.InputStream`** — patch with pre-recorded numpy arrays; assert the session transitions `tuning → done` after `IN_TUNE_DETECT` consecutive in-tune frames.

### B34. How do you mock external services / dependencies in your tests? *(20 pts, ~2 min)*

**Sample answer:** **Spring**: Mockito-mock `RestTemplate`. `TuningServiceTest` stubs `restTemplate.postForEntity(eq(url + "/tune"), any(), eq(Void.class))` to return a 200, then calls `service.start(...)` and asserts `TuningState.Status == ACTIVE`. For the unhappy path, it stubs the same call to throw `RestClientException` and asserts `Status.ERROR`. **MockMvc + `@WebMvcTest(TuningController.class)`** with `@MockBean TuningService` exercises the controller in isolation without booting Spring Data or MySQL. **JPA tests** use `testRuntimeOnly 'com.h2database:h2'` so JPA queries run against an in-memory H2 instead of MySQL. **Python**: `unittest.mock.patch` for `sounddevice.InputStream`, `gpiozero.Servo`, and `time.sleep`; pre-recorded numpy arrays substitute live audio.

### B35. How do you measure coverage and what's the workflow? *(20 pts, ~2 min)*

**Sample answer:** Three coverage tools, all feeding GitLab's project-level coverage badge:

- **JaCoCo** for both Java backends. `build.gradle` runs `jacocoTestReport` and a `doLast` block prints `Total coverage: XX.XX%`, matched by the GitLab CI `coverage:` regex; XML is uploaded as a `jacoco` `coverage_report` artifact so per-line coverage shows on MRs.
- **pytest-cov** for Python. `pytest --cov=embedded --cov-report=term --cov-report=xml:coverage.xml`. Cobertura XML uploaded.
- **c8** for the frontend. `c8 --reporter=cobertura --include=embedded/backend/.../tuner-helpers.js node --test`. Cobertura uploaded.

Issue **#98** drove the final coverage push — we identified the lowest-coverage classes (the JWT filter chain, error handlers) and added unit tests until each got > 80 % branch coverage. Coverage isn't a goal in itself — it just identifies untested paths; we still write meaningful assertions, not just "call the method."

### B36. How do you unit-test frontend logic without a browser? *(20 pts, ~2 min)*

**Sample answer:** Pure helpers live in `tuner-helpers.js` behind a UMD wrapper. `frontend-tests/tuner-helpers.test.mjs` requires that file under Node's built-in test runner, asserts on `noteToFrequency("E2") === 82.41`, `centsBetween(target, current)` math, `indicatorState(freq, target)` enum returns, and `generateVariants("E4", 4) === ["E4", "D#4", "D4", "C#4"]`. No JSDOM needed because the helpers are DOM-free. `c8` only includes `tuner-helpers.js`, so coverage isn't diluted by the IIFE inside `index.html`.

## Group X — Hardware / domain

### B37. What hardware (if any) does your project use, and why those parts? *(20 pts, ~2 min)*

**Sample answer:** From `DOCUMENTATION/BOM.txt`: Raspberry Pi 5 (compute), USB ADC guitar cable (audio in), a DIYmall TD-8825MG 25 kg·cm continuous-rotation servo (peg torque), output-shaft coupler (servo to drill bit), drill-bit tuning-peg adapter (mechanical interface), an external 5 V supply (servos draw more than the Pi's rail can comfortably source), jumper wires + breadboard for the GPIO PWM line, an electric guitar, and a laptop for the dashboard. The 25 kg·cm rating was chosen after the motor-torque report (`RESEARCH/motor-torque.md`) — a quick spike showed plain hobby servos stalled on tight strings. We picked a continuous-rotation servo over a stepper (no driver board needed) or a DC motor (no H-bridge, no shaft encoder needed — the audio loop *is* the encoder).

## Group XI — End-to-end features

### B38. Walk through one CRUD feature in your project end-to-end. *(40 pts, ~4 min)*

**Sample answer:** **Custom Tunings** (issues #55, #83, #87, #90).

- The **Custom Tunings** tab in `index.html` shows a `<select>` of every preset from `GET /api/presets`. Selecting one switches the form to **Update / Delete**; selecting `— New Preset —` switches to **Save**.
- Six per-string note dropdowns are generated by `generateVariants(note, stepsDown=4)` from `tuner-helpers.js`, walking down the chromatic scale with octave-rollover handling.
- **Save** does `POST /api/presets {name, string0..5}`. Each `string_n` is `noteToFrequency(noteName)` (12-TET formula, A4 = 440 Hz). Backend `PresetService.savePreset` calls `repository.save(preset)` → JPA `INSERT`.
- **Update** is `PUT /api/presets/{id}`. The service does `findById` first, then copies fields onto the managed entity so JPA emits an `UPDATE` not an `INSERT`. The id in the path wins over any id on the body.
- **Delete** is `DELETE /api/presets/{id}` → `repository.deleteById(id)`.
- Seeded presets (`E Standard`, `Drop D`) are filtered out of the editable list on the frontend so they're protected by convention.

## Group XII — Reflection

### B39. What would you do differently next time? *(20 pts, ~2 min)*

**Sample answer:** Tighten secrets management — `application.properties` currently ships a checked-in JWT secret and DB password defaults; should move to env-only + a 12-factor `.env` template with secret-store integration. Stop allowing `Priority::0_High` and `Priority::2_High` simultaneously (label naming collision in our GitLab project). Earlier hardware-loop integration test (#82 came too late, the kp/ki swap #50 lived in main for weeks). Front the remote API with nginx + rate-limiting before exposing it outside the campus VPN. And set up a real migration tool (Flyway) instead of hand-edited `init.sql`, even though we got away with it at this scale.

### B40. What's the riskiest part of your project going forward? *(10 pts, ~1 min)*

**Sample answer:** Mechanical: the drill-bit-to-peg adapter is friction-fit; if it slips under torque the closed loop diverges. The pitch detection and PID can correct slow drift but they can't compensate for a slipping coupler — the audio says "still flat" while the servo spins forever. A keyed coupler or a torque-limiting clutch would close that out.

---

# PART C — Lecture / reading material (240 pts, ~25 min, 24 MC × 10 pts)

> Reasonable topics per the syllabus: Agile/Scrum, estimation, requirements, SDLC, Waterfall, Docker, SQL/JDBC, unit testing, Git/GitLab, mocking/API testing, SWE jargon, SOLID, Design Patterns, ethics, DevOps/CI-CD, the Practical Exam, Ousterhout vs Martin, origins of OOP. **Not** of interest: precise syntax, specific numbers from the readings.

Below are 30 sample multiple-choice questions covering the topics. Aim ~1 minute each.

### Agile / Scrum / process

**1.** In Scrum, who owns the product backlog?

- A. Scrum Master
- B. Developers
- C. Product Owner ✓
- D. Stakeholders

**2.** A "user story" is best described as:

- A. A bug report from a user
- B. A short, end-user-facing description of value, often "As a X, I want Y so that Z" ✓
- C. A test plan
- D. A technical design document

**3.** Which is *not* a Scrum ceremony?

- A. Sprint planning
- B. Daily standup
- C. Sprint retrospective
- D. Quarterly business review ✓

**4.** Story points measure:

- A. Hours of work
- B. Relative effort/complexity ✓
- C. Lines of code
- D. Dollars

**5.** A "sprint" is typically:

- A. 1 day
- B. 1–4 weeks ✓
- C. 1 quarter
- D. As long as it takes

**6.** The Walking Skeleton pattern's purpose is to:

- A. Build a UI mockup with no backend
- B. Build the thinnest end-to-end slice that exercises the full architecture ✓
- C. Document the system before any code
- D. Stress-test the database

### SDLC / Waterfall

**7.** Compared to Waterfall, Agile primarily differs by:

- A. Avoiding documentation entirely
- B. Iterating with feedback rather than fixing scope up front ✓
- C. Skipping testing
- D. Using only one engineer

**8.** Which SDLC step typically happens *last*?

- A. Requirements
- B. Design
- C. Implementation
- D. Maintenance ✓

### Docker / containerization

**9.** A Docker image differs from a container in that:

- A. Images run; containers are static
- B. Images are templates; containers are running instances of an image ✓
- C. They are the same thing
- D. Containers are smaller than images

**10.** A `docker-compose.yml` file lets you:

- A. Compile a Java project
- B. Define and orchestrate multiple containers and their networks/volumes ✓
- C. Replace `Dockerfile`
- D. Push images to Docker Hub

**11.** A Docker volume is used to:

- A. Limit memory
- B. Persist data outside the container's writable layer ✓
- C. Cache build steps
- D. Run as root

### SQL / JDBC

**12.** A `PRIMARY KEY` constraint guarantees:

- A. Speed of `SELECT *`
- B. Uniqueness and non-null on the column ✓
- C. Foreign key validity
- D. Referential integrity

**13.** Which is the safest way to avoid SQL injection?

- A. Escape strings with `replace`
- B. Trust validated client input
- C. Parameterized queries / prepared statements ✓
- D. Disable user input

**14.** JDBC's role in Java is to:

- A. Generate UI
- B. Provide a vendor-neutral API to talk to relational databases ✓
- C. Replace SQL
- D. Provide an ORM

**15.** `INSERT ... ON DUPLICATE KEY UPDATE` is most useful when:

- A. You want to skip duplicates silently
- B. You want an atomic upsert keyed on a unique index ✓
- C. You want to delete then re-insert
- D. You want to update without inserting

### Unit testing / mocking

**16.** A unit test should:

- A. Test the entire system end-to-end
- B. Test one unit of behavior in isolation, with deterministic results ✓
- C. Always hit the real DB
- D. Always require manual setup

**17.** Mocking is preferred over a real dependency when:

- A. The dependency is slow, flaky, or has side effects ✓
- B. You don't understand the dependency
- C. You want lower coverage
- D. The dependency has no API

**18.** Code coverage:

- A. Proves the code is correct
- B. Measures which lines/branches were executed by tests, not whether assertions are meaningful ✓
- C. Replaces testing
- D. Should always be 100 %

### Git / GitLab

**19.** A Merge Request / Pull Request is:

- A. A way to fork a repo
- B. A code-review request to merge a feature branch into a base branch ✓
- C. A commit message
- D. A way to delete a branch

**20.** `git rebase` differs from `git merge` in that rebase:

- A. Always loses commits
- B. Replays your commits onto a new base, rewriting history ✓
- C. Cannot be used after a push
- D. Is identical to merge

### Mocking / API testing

**21.** Postman is most directly useful for:

- A. Compiling code
- B. Manually exercising HTTP APIs and saving collections of requests ✓
- C. Mocking the database
- D. Running unit tests

**22.** A 401 response means:

- A. Server error
- B. Unauthorized (no/invalid auth) ✓
- C. Forbidden
- D. Not found

### SOLID / design

**23.** The **S** in SOLID stands for:

- A. Synchronous
- B. Single Responsibility ✓
- C. Stateless
- D. Sealed

**24.** Dependency Inversion (DIP) says:

- A. Depend on concrete classes
- B. High-level modules should depend on abstractions, not details ✓
- C. Always inject dependencies through fields
- D. Avoid interfaces

**25.** The **Strategy** design pattern:

- A. Maps requests to handlers
- B. Encapsulates a family of algorithms behind a common interface so they can be swapped ✓
- C. Wraps an object to add behavior
- D. Replaces inheritance with composition

### Ethics

**26.** Storing passwords as plain text is unethical because:

- A. It makes login slower
- B. A breach exposes user credentials, possibly reused across sites ✓
- C. It violates Spring Boot conventions
- D. It uses too much disk

### DevOps / CI/CD

**27.** Continuous Integration's main purpose is to:

- A. Automatically deploy to production
- B. Catch integration problems early by building and testing on every push ✓
- C. Skip code review
- D. Replace QA

**28.** A pipeline `stage` typically:

- A. Runs in parallel with all others
- B. Runs after the previous stage's jobs succeed (or fail, if `allow_failure: true`) ✓
- C. Cannot fail
- D. Is the same as a job

### Ousterhout vs Martin

**29.** Ousterhout argues that good design favors:

- A. Many short methods over deep modules
- B. Deep modules with simple interfaces over many shallow ones ✓
- C. No comments
- D. Always TDD

**30.** Martin's *Clean Code* emphasizes:

- A. Comments first, code second
- B. Short, single-responsibility functions and meaningful names ✓
- C. Premature optimization
- D. Avoiding testing

---

## Issue groupings (memorize one or two per group for Part B citations)

Quoting an issue # in your answer is cheap evidence you actually worked on the project — graders love it. Pick ~6 to remember.

### Architecture & deployment

**#30** sync local logs to cloud · **#44** repoint sync to CS-VM · **#51** consolidate Python under `embedded/core` · **#52** local Java backend → `embedded/backend` · **#57** full Pi stack · **#58** 3D-printed enclosure · **#67** single startup script + systemd · **#75** consolidated hardware list · **#80** Javadoc remote backend · **#97** final docs cleanup.

### CI / quality / testing

**#54** introduce GitLab CI · **#63** unit tests for `DeviceLogController` · **#68** rename Python tests to `_test.py` · **#79** fix CI Python lint · **#93** run all Python suites · **#95** CI/CD docs · **#98** increase coverage.

### Frontend

**#17** remote tuner config · **#29** local web dashboard · **#39** SkeletonLog API integration · **#40** start/stop/state REST · **#41** product UX · **#47** dynamic preset load · **#55** custom presets · **#61** visual pitch meter · **#62** polished dashboard · **#72** route protection · **#83** custom tuning HTML page · **#87** custom tuning integrated · **#92** dashboard auth against remote.

### Pitch / DSP / motor

**#24** fast/accurate peg movement · **#25** Python noise reduction · **#26** Pitch object on backend · **#31** continuous servo via Python · **#32** raw USB audio · **#35** nearest-note + flat/sharp/in_tune · **#36** FreqToNote callable from FastAPI · **#37** integrate FreqToNote with `yin_pitch` · **#38** bidirectional motor IPC · **#42** kp/ki bug + hardware tests · **#48** FastAPI wraps pitch + motor · **#49** Java `TuningService` calls FastAPI · **#50** PWMMotor `Pid(kp,kp,kd)` swap fix · **#59** real-string integration test · **#60** PID gain calibration · **#74** wire start/stop · **#82** verify subsystems before integration · **#88** sub-300 ms latency · **#90** custom-tuning tab integration.

### Spring resilience / mapping

**#34** Spring Boot layered template · **#64** graceful Python-Core unreachable · **#73** note-name ↔ Hz mapping.

### Auth / security / connectivity

**#43** deploy remote stack to CS-VM · **#85** JWT register/login + bcrypt · **#89** Pi self-IP via SSH tunnel · **#92** dashboard authenticated against remote.

### Database / persistence

**#20** quick favorite tunings · **#23** save custom presets to cloud · **#27** remote Cloud Archive · **#28** local Pi DB · **#45** `Preset` JPA + REST · **#46** seed presets in `init.sql`.

### Documentation

**#66** rename + Javadoc FreqToNote · **#69** AppCDS startup · **#76** comment frontend JS + JUnit tests · **#78** refresh code-review guide for Sprint 2 · **#91** docs / tests for `string_tuning.py`.

### Lab research

**#21** signal capture · **#22** ADC feasibility · **#56** servo-shaft adapters · **#86** servo bench supply.

### Open / unresolved

**#2 / #3** evergreen MySQL + CS-VM requirements · **#96** discover other users' custom tunings (only open backlog issue worth mentioning).

---

## Things to bring up if you have spare time on Part B

Each of these is an easy 10–20 partial points if you can sketch them in 1–2 minutes:

- **AppCDS** measured startup improvement on Pi.
- **PID `reset()`** between sessions and *why* (long-pause `dt` saturating the integrator).
- **Two-lock model** in `TuningSession` and *why one lock isn't enough*.
- **Cents vs Hz tolerance** and the math `f * 2^(c/1200)`.
- **Confidence-gated motor**: PID only runs when YIN confidence ≥ 0.75.
- **`hardware_mode` resolution order**: arg → `TUNING_MODE` → `MOCK_HARDWARE` → `MOCK_MOTOR` → default.
- **`Authorization: Bearer ...`** flow across both backends with the same shared secret.
- **`@Scheduled(fixedRate = 30_000)`** for log sync and *why fixedRate* (catch up when behind).
- **Eventual consistency** for logs vs **strong consistency** for presets.
- **`ddl-auto=validate`** on local backend (safer than `update`/`create`).
- **`spring-boot-starter-security`** + `OncePerRequestFilter` mechanics.
- **`@RestControllerAdvice`** + `GlobalExceptionHandler` for JSON error shape.
- **Pydantic vs Bean Validation** — same idea, different language.
- **`gpiozero.Servo`** + **`min_pulse_width=0.5 ms, max=2.5 ms, frame_width=20 ms`** for the continuous-rotation servo.

---

## Final-day checklist

- Re-read this guide once, cold.
- Memorize the **Quick-recall cheat sheet** numbers and the five subsystems.
- Pick your **top-12 Part B questions** ahead of time and order them by confidence.
- Prepare 2–3 **issue numbers** to drop in answers (#48, #49, #54, #85, #98 are good general-purpose ones).
- Bring a watch — pacing matters more than completeness on any one answer.

Good luck.