# Specification Document

## TeamName

Team_11 Project Santana

### Project Abstract

Project Santana is a guitar tuning system built around a Raspberry Pi, a servo motor, and a web dashboard. The user places the device on a tuning peg, selects a string or tuning preset, and plucks the string. The system reads the pitch and either reports the tuning state or turns the peg until the string is tuned.

The software has two main parts on the device. The local Java Spring Boot backend serves the dashboard and stores presets and logs in MySQL. The Python FastAPI core handles pitch detection and motor control. A separate remote Spring Boot backend stores synced logs and device registration data.

### Customer

Customer 1: CS506 instructional staff, who require a working full-stack system with a documented architecture, a MySQL database, and a deployable implementation.

Customer 2: Casual guitar players who want a faster and simpler way to tune a guitar.

Customer 3: Performing musicians who need to change tunings quickly during rehearsal or live performance.

### Specification

#### Technology Stack

| Layer | Technology | Purpose |
|---|---|---|
| Embedded web/backend | Java 21, Spring Boot 4, Spring Web, Spring Data JPA | Serves the dashboard, exposes REST endpoints, stores presets/logs, and coordinates with the Python core |
| Embedded tuning core | Python 3, FastAPI, Uvicorn | Hosts the local tuning API and manages tuning sessions |
| Signal processing | NumPy, SciPy, custom YIN pitch detection | Detects the current note frequency from microphone or ADC input |
| Motor control | `gpiozero`, custom PID controller, PWM servo driver | Rotates the tuning peg when motor mode is enabled |
| Databases | MySQL 8 | Stores presets, local logs, remote logs, users, and device registration data |
| Containerization | Docker Compose | Runs local and remote MySQL instances |
| Frontend | HTML, CSS, vanilla JavaScript | Provides the tuner dashboard, logs page, and custom-tuning prototype UI |
| Deployment | Bash, systemd, AppCDS | Automates setup, startup, boot-time services, and lower-overhead backend startup on Raspberry Pi |

The current implementation supports three runtime modes:

- `mock`: simulates pitch convergence and tuning without hardware
- `listen_only`: reads live audio and reports tuning status without moving the motor
- `motor`: reads live audio and drives the servo toward the target frequency

#### Database

The Pi and remote VM use similar schemas. The remote schema includes extra tables for authentication and device registration.

| Table | Location | Purpose |
|---|---|---|
| `preset` | Local + remote | Stores named six-string tuning presets such as `E Standard` and `Drop D` |
| `device_log` | Local + remote | Stores device events that can be synced to the remote backend |
| `skeleton_log` | Local + remote | Stores local log entries shown on the dashboard |
| `users` | Remote only | Stores remote user accounts |
| `device_info` | Remote only | Stores the latest hostname, IP, and port registered by a Pi |

Local database:

- Runs in Docker on port `3306`
- Is initialized from [`database/init.sql`](database/init.sql)
- Is used by the local Spring Boot backend on port `8081`

Remote database:

- Runs in Docker on port `3307` inside the remote stack
- Is initialized from [`database/init.remote.sql`](database/init.remote.sql)
- Supports remote log ingestion, authentication, and device IP lookup

Seeded presets:

- `E Standard`
- `Drop D`

#### Class Diagram

```mermaid
classDiagram
    class TuningController {
        +start(request)
        +stop()
        +state()
    }

    class TuningService {
        -RestTemplate restTemplate
        -String coreBaseUrl
        -TuningState currentState
        +start(targetHz, stringIndex, stringLabel, presetName)
        +stop()
        +getState()
    }

    class TuningState {
        +Status status
        +double targetHz
        +int stringIndex
        +String stringLabel
        +String presetName
        +String message
        +Double currentHz
        +Double confidence
        +String detectedNote
        +String tuningResult
        +String hardwareMode
        +Boolean motorEnabled
    }

    class PresetController {
        +getAllPresets()
        +getById(id)
        +getByName(name)
    }

    class PresetService {
        +getAllPresets()
        +getPresetById(id)
        +getPresetByName(name)
    }

    class SkeletonLogController {
        +createLog(request)
        +getAllLogs()
    }

    class SkeletonLogService {
        +createLog(deviceId, message)
        +getAllLogs()
    }

    class LogSyncScheduler {
        +syncUnsyncedLogs()
    }

    class TunerService {
        +start(target_hz, string_index)
        +stop()
        +get_status()
    }

    class TuningSession {
        +start(target_hz, string_index)
        +stop()
        +get_status()
        -run_live(string_index)
        -run_mock(string_index)
    }

    class FreqToNote {
        +note_tuned(freq, string_index, confidence)
    }

    class PWMMotor {
        +control_step(desired_pitch_hz, measured_pitch_hz)
        +stop()
        +reset()
    }

    class Pid {
        +step(error, time)
        +reset()
    }

    TuningController --> TuningService
    TuningController --> SkeletonLogService
    TuningService --> TuningState
    TuningService --> TunerService : REST /tune /stop /status
    PresetController --> PresetService
    SkeletonLogController --> SkeletonLogService
    LogSyncScheduler --> SkeletonLogService
    TunerService --> TuningSession
    TuningSession --> FreqToNote
    TuningSession --> PWMMotor
    PWMMotor --> Pid
```

#### Flowchart

```mermaid
flowchart TD
    A[User selects preset and string in dashboard] --> B[POST /api/tuning/start to local backend]
    B --> C[TuningController validates request and logs start event]
    C --> D[TuningService forwards target_hz and string_index to Python Core]
    D --> E[POST /tune to FastAPI]
    E --> F[TuningSession starts worker thread]
    F --> G{Runtime mode}
    G -->|mock| H[Simulate convergence toward target frequency]
    G -->|listen_only| I[Read live audio and detect pitch]
    G -->|motor| J[Read live audio and detect pitch]
    J --> K[PID computes servo command]
    K --> L[Servo rotates tuning peg]
    H --> M[Compare current frequency to target]
    I --> M
    L --> M
    M --> N{Within tolerance for enough frames?}
    N -->|no| O[Update status: flat, sharp, waiting, or out_of_range]
    O --> P[Frontend polls /api/tuning/state]
    P --> M
    N -->|yes| Q[Mark session done]
    Q --> R[Frontend shows in-tune state]
```

### System Architecture Diagram

```mermaid
graph TD
    UserPhone(("User (Laptop/Phone)"))
    Guitar(("Electric Guitar"))

    subgraph Cloud_VM ["Remote Linux VM (The Archive)"]
        style Cloud_VM fill:#e1f5fe,stroke:#01579b,stroke-width:2px, color:#000

        RemoteAPI["Spring Boot API<br/>(Java 21)"]
        RemoteDB[("Remote MySQL<br/>(Docker)")]

        RemoteAPI -- JDBC --> RemoteDB
    end

    subgraph Raspberry_Pi ["Raspberry Pi 5 (The Device)"]
        style Raspberry_Pi fill:#f3e5f5,stroke:#4a148c,stroke-width:2px,color:#000

        subgraph Local_Docker ["Docker Engine"]
            style Local_Docker fill:#ffffff,stroke:#666,stroke-dasharray: 5 5, color:#000
            LocalDB[("Local MySQL")]
        end

        subgraph Java_Manager ["Application B: Manager (Java Spring Boot)"]
            style Java_Manager fill:#fff3e0,stroke:#e65100,stroke-width:2px,color:#000

            LocalWeb["Web Dashboard<br/>(Controllers + Static UI)"]
            SyncTask["Sync Service<br/>(@Scheduled Task)"]
            RestClient["REST Client<br/>(RestTemplate)"]

            LocalWeb -- Reads/Writes --> LocalDB
            LocalWeb -- Triggers --> SyncTask
            LocalWeb -- Commands --> RestClient
        end

        subgraph Python_Core ["Application A: Core (Python 3)"]
            style Python_Core fill:#e8f5e9,stroke:#1b5e20,stroke-width:2px,color:#000

            PythonAPI["Internal REST API Server<br/>(FastAPI)"]

            subgraph Motor_Logic ["Motor Control Logic (Closed Loop)"]
                style Motor_Logic fill:#c8e6c9,stroke:#2e7d32,stroke-width:1px,stroke-dasharray: 5 5,color:#000

                TargetFreq("Target Freq (Hz)")
                ErrorCalc{"Calculate Error"}
                PID["PID Controller<br/>(P/I/D Adjustments)"]
                MotorThrottle["Set Motor Throttle<br/>(gpiozero PWM)"]
                DSP["Read & Detect Pitch<br/>(YIN / NumPy / sounddevice)"]
                StopMotor["Stop Motor<br/>(In Tune)"]

                TargetFreq --> ErrorCalc
                ErrorCalc -- "Error > Tolerance" --> PID
                PID --> MotorThrottle
                MotorThrottle -. "Changes Pitch" .-> DSP
                DSP -- "Current Hz" --> ErrorCalc
                ErrorCalc -- "Error approx 0" --> StopMotor
            end

            PythonAPI -- "Start Tuning<br/>{target_hz, string_index}" --> TargetFreq
        end

        subgraph Peripherals ["Hardware"]
            style Peripherals fill:#f5f5f5,stroke:#666,color:#000
            USB_ADC["USB Guitar Cable / Mic Input"]
            Servo["Continuous Rotation Servo"]
            ExtPower["5V/3A External Power"]
        end

        DSP -- "Reads Audio Stream" --> USB_ADC
        MotorThrottle -- "PWM Signal" --> Servo
        ExtPower -- "High Current Power" --> Servo
    end

    UserPhone -- "1. HTTP GET/POST<br/>(Dashboard)" --> LocalWeb
    SyncTask -- "2. HTTP POST (JSON)<br/>(Backup Logs)" --> RemoteAPI
    RestClient -- "3. Local HTTP POST/GET" --> PythonAPI
    Guitar -- "Audio Input" --> USB_ADC
    Servo -- "Physically Turns Peg" --> Guitar
```

### Repo Structure

```bash
Project_11/
├── .gitignore
├── README.md
├── ROLES.md
├── SKELETON.md
├── STYLE.md
├── testing.md
├── logo.png
├── get-pi-ip.sh
│
├── database/
│   ├── init.sql
│   └── init.remote.sql
│
├── DOCUMENTATION/
│   ├── code_review_guide.md
│   ├── gl-code-quality-report.md
│   ├── supplementary_reference.md
│   ├── BOM.txt
│   └── Sprint Planning/
│       ├── SPRINT2_PLAN.md
│       └── SPRINT2_PLAN2.md
│
├── RESEARCH/
│   ├── INSTRUCTIONS.md
│   ├── motor-report.md
│   ├── motor-library-report.md
│   ├── motor-torque.md
│   ├── processors.md
│   ├── sensors.md
│   ├── signal-processing-report.md
│   └── servo_motor_attatchment_report.md
│
├── TROUBLESHOOTING/
│   └── santana-troubleshooting-report.docx
│
├── deploy/
│   ├── santana-setup.sh
│   ├── santana-startup.sh
│   ├── santana-register-ip.sh
│   ├── santana.service
│   ├── santana-db.service
│   └── santana-register-ip.service
│
└── embedded/
    ├── __init__.py
    ├── docker-compose.yml
    ├── docker-compose.remote.yml
    ├── init.remote.sql
    │
    ├── core/
    │   ├── __init__.py
    │   ├── api.py
    │   ├── tuner.py
    │   ├── api.md
    │   └── requirements.txt
    │
    ├── note_control/
    │   ├── __init__.py
    │   ├── README.md
    │   ├── yin_pitch.py
    │   ├── yin_pitch.md
    │   ├── FreqToNote.py
    │   ├── FreqToNote_test.py
    │   ├── string_tuning.py
    │   ├── LiveNoteDetection.py
    │   ├── live_test.py
    │   ├── pid.py
    │   ├── pwm_motor.py
    │   ├── run_control_test.py
    │   ├── run_hardware_test.py
    │   ├── test_tuning_session.py
    │   ├── yin_test.py
    │   └── requirements.txt
    │
    ├── backend/
    │   ├── README.md
    │   ├── build.gradle
    │   ├── settings.gradle
    │   ├── gradlew
    │   ├── gradlew.bat
    │   ├── config/checkstyle/checkstyle.xml
    │   ├── gradle/wrapper/
    │   └── src/
    │       ├── main/java/com/santana/localbackend/
    │       │   ├── controller/
    │       │   ├── model/
    │       │   ├── repository/
    │       │   └── service/
    │       ├── main/resources/
    │       │   ├── application.properties
    │       │   └── static/
    │       └── test/
    │
    └── remote-backend/
        ├── build.gradle
        ├── settings.gradle
        ├── gradlew
        ├── gradlew.bat
        ├── config/checkstyle/checkstyle.xml
        ├── gradle/wrapper/
        └── src/
            ├── main/java/com/example/demo/
            ├── main/java/com/santana/remotebackend/
            │   ├── auth/
            │   ├── device/
            │   └── logs/
            ├── main/resources/
            └── test/
```

**Documentation**

- **[Backend setup guide](embedded/backend/README.md)** - Local backend setup, Python Core startup, JAR build, and audio device selection
- **[Style guide](STYLE.md)** - Naming, commenting, branch naming, and commit conventions
- **[Research notes](RESEARCH/signal-processing-report.md)** - Signal-processing rationale and related hardware research

### Deployment / Running on Raspberry Pi

**Prerequisites:** JDK 21, Python 3 with `venv`, Docker with Docker Compose, and OS audio libraries such as `libportaudio2`, `libsndfile1`, and `libatlas-base-dev`.

All deployment scripts live in `deploy/`.

#### First-Time Setup

```bash
chmod +x deploy/santana-setup.sh deploy/santana-startup.sh
deploy/santana-setup.sh
```

This script:

- installs required system packages unless `SKIP_APT=true`
- creates `embedded/.venv`
- installs Python dependencies from `embedded/core/requirements.txt`
- optionally installs hardware dependencies from `embedded/note_control/requirements.txt`
- builds the local backend fat JAR
- optionally generates an AppCDS archive for faster Java startup
- creates `deploy/santana.env` if it does not already exist

Important values in `deploy/santana.env`:

| Variable | Purpose |
|---|---|
| `MOCK_HARDWARE` | Simulate full tuning without audio or servo hardware |
| `MOCK_MOTOR` | Use real audio detection but disable servo movement |
| `AUDIO_DEVICE_INDEX` | Select the microphone or ADC input device |
| `SERVO_GPIO_PIN` | GPIO pin used for the servo PWM output |
| `PID_KP`, `PID_KI`, `PID_KD` | PID controller gains |
| `REMOTE_BASE_URL` | Remote backend used for log sync |
| `CORE_PORT`, `BACKEND_PORT` | Local Python Core and backend ports |

#### Running the Stack Manually

```bash
deploy/santana-startup.sh
```

Startup order:

1. Start local MySQL with Docker Compose
2. Wait for MySQL health
3. Start the Python Core with `uvicorn`
4. Wait for the core health endpoint
5. Start the Spring Boot backend JAR on port `8081`

After startup, the dashboard is available at `http://<pi-ip>:8081/`.

#### IP Registration (SSH Tunnel + Duo)

The Pi can register its hostname, IP, and dashboard port with the remote backend using `deploy/santana-register-ip.sh`.

```bash
deploy/santana-register-ip.sh
```

The script:

- opens a temporary SSH tunnel to the remote host
- handles password entry with `expect`
- auto-selects Duo option `1`
- POSTs the Pi address to `POST /api/device/register`
- closes the tunnel after registration

After registration, the latest device info can be queried with:

```bash
curl http://<remote-vm>:8080/api/device/ip
```

#### Auto-Start on Boot (systemd)

```bash
sudo cp deploy/santana-db.service deploy/santana.service \
    deploy/santana-register-ip.service /etc/systemd/system/
sudo systemctl daemon-reload
sudo systemctl enable santana-db.service santana.service
sudo systemctl start santana.service
```

`santana-register-ip.service` should be started manually after boot so the user can approve the Duo push.

### Behavior

Basic user flow:

1. The dashboard loads presets from `GET /api/presets`.
2. The user selects a preset and string, then starts tuning from the web UI.
3. The local backend sends the target frequency and zero-based string index to the Python Core.
4. The Python Core starts a worker thread and enters `mock`, `listen_only`, or `motor` mode.
5. The frontend polls `GET /api/tuning/state` and shows the current frequency and tuning status.
6. Start and stop actions create local log records, and a scheduler attempts to sync unsynced logs to the remote backend every 30 seconds.

Pitch detection behavior:

- The YIN algorithm estimates frequency from a rolling audio buffer.
- `FreqToNote` compares the current frequency against the target string with a tolerance of 5 cents.
- The system reports `flat`, `sharp`, `in_tune`, `waiting_for_signal`, or `out_of_range`.
- A note must be detected as in tune for multiple consecutive frames before the session is marked complete.

Failure handling:

- If the Python Core cannot be reached, the local backend moves the tuning state to `ERROR`.
- If hardware libraries are unavailable, the tuning session falls back to mock or listen-only behavior instead of crashing.
- If remote log sync fails, logs remain unsynced locally and are retried on the next scheduler run.

#### Sequence Diagram

```mermaid
sequenceDiagram
    participant U as User Browser
    participant LB as Local Spring Boot Backend
    participant DB as Local MySQL
    participant PC as Python Core
    participant HW as Audio/Motor Hardware
    participant RB as Remote Backend

    U->>LB: GET /
    LB-->>U: Dashboard HTML/JS
    U->>LB: GET /api/presets
    LB->>DB: Read preset rows
    DB-->>LB: Preset data
    LB-->>U: Preset JSON

    U->>LB: POST /api/tuning/start
    LB->>PC: POST /tune {target_hz, string_index}
    PC-->>LB: state=tuning
    LB->>DB: Insert local log
    LB-->>U: ACTIVE state

    loop Poll while tuning
        U->>LB: GET /api/tuning/state
        LB->>PC: GET /status
        PC->>HW: Read audio / optionally move servo
        HW-->>PC: Current pitch feedback
        PC-->>LB: current_hz, confidence, tuning_result
        LB-->>U: Updated tuning state
    end

    U->>LB: POST /api/tuning/stop or session completes
    LB->>PC: POST /stop
    LB->>DB: Insert local stop/completion log

    loop Every 30 seconds
        LB->>DB: Query unsynced logs
        LB->>RB: POST /api/logs/sync
        RB-->>LB: 2xx accepted
        LB->>DB: Mark logs synced
    end
```

### Standards & Conventions

Project Santana follows the conventions in [`STYLE.md`](STYLE.md).

Key rules used in this repository:

- Java code uses `camelCase` for methods and variables, and `PascalCase` for classes.
- Python and SQL follow `snake_case` naming.
- Complex logic should be documented; obvious code should not be over-commented.
- Functions should remain small and focused where practical.
- Commit messages should be short, imperative, and descriptive.
- Branch names should use the `feature/...` pattern when creating feature work.
