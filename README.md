<div align="center">

<img src="logo.png" alt="Project Santana logo" width="160" />

<h1 style="font-size: 2.15em; font-weight: 600; margin: 0.35em 0 0.45em; border-bottom: none;">Project Santana</h1>

</div>

Automatic guitar tuning on a **Raspberry Pi**: a browser dashboard, live pitch detection (YIN), and optional servo control to turn the peg until the string is in tune. A **Spring Boot** backend on the Pi serves the UI and talks to a **FastAPI** Python core; **MySQL** stores presets and logs, with an optional **remote Spring Boot** stack for JWT auth, device registration, and log archive.

<div align="center">

[![Java](https://img.shields.io/badge/Java-21-ED8B00?style=flat-square&logo=openjdk&logoColor=white)](https://openjdk.org/) [![Python](https://img.shields.io/badge/Python-3-3776AB?style=flat-square&logo=python&logoColor=white)](https://www.python.org/) [![JavaScript](https://img.shields.io/badge/JavaScript-F7DF1E?style=flat-square&logo=javascript&logoColor=black)](https://developer.mozilla.org/en-US/docs/Web/JavaScript) [![HTML](https://img.shields.io/badge/HTML-E34F26?style=flat-square&logo=html5&logoColor=white)](https://developer.mozilla.org/en-US/docs/Web/HTML) [![CSS](https://img.shields.io/badge/CSS-1572B6?style=flat-square&logo=css3&logoColor=white)](https://developer.mozilla.org/en-US/docs/Web/CSS) [![Bash](https://img.shields.io/badge/Bash-4EAA25?style=flat-square&logo=gnu-bash&logoColor=white)](https://www.gnu.org/software/bash/)

[![pipeline status](https://git.doit.wisc.edu/cdis/cs/courses/cs506/sp2026/team/t_11/Project_11/badges/main/pipeline.svg)](https://git.doit.wisc.edu/cdis/cs/courses/cs506/sp2026/team/t_11/Project_11/-/pipelines?ref=main) [![coverage](https://git.doit.wisc.edu/cdis/cs/courses/cs506/sp2026/team/t_11/Project_11/badges/main/coverage.svg)](https://git.doit.wisc.edu/cdis/cs/courses/cs506/sp2026/team/t_11/Project_11/-/pipelines?ref=main)

</div>

## Table of contents

- [Features](#features)
- [Demo](#demo)
- [Quick links](#quick-links)
- [Context](#context)
- [Specification](#specification)
  - [Technology Stack](#technology-stack)
  - [Database](#database)
  - [Class Diagram](#class-diagram)
- [Repository structure](#repository-structure)
- [Deployment / Running on Raspberry Pi](#deployment--running-on-raspberry-pi)
  - [First-Time Setup](#first-time-setup)
  - [Running the Stack Manually](#running-the-stack-manually)
  - [Accessing the dashboard](#accessing-the-dashboard)
  - [Auto-Start on Boot (systemd)](#auto-start-on-boot-systemd)
- [Behavior](#behavior)
  - [Authentication](#authentication)
  - [Dashboard](#dashboard)
  - [Tuning a string](#tuning-a-string)
  - [Custom Tunings](#custom-tunings)
  - [Pitch detection behavior](#pitch-detection-behavior)
  - [Failure handling](#failure-handling)
- [Standards & Conventions](#standards-conventions)

## Features

- **Dashboard** — Presets, per-string tuning, device logs, and custom tuning editor (HTML, CSS, vanilla JavaScript).
- **Pitch and motor** — FastAPI service with YIN-based detection, PID control, and PWM servo; runtime modes `mock`, `listen_only`, and `motor`.
- **Data** — MySQL 8 via Docker Compose; seeded presets include **E Standard** and **Drop D**.
- **Remote services** — Optional campus VM backend for login, log sync, and device metadata (see deployment notes for VPN).

## Demo

Walkthrough with the hardware (live tuning on a real guitar). Click the thumbnail to open [`demo/demo.MOV`](demo/demo.MOV).

<p align="center">
<a href="demo/demo.MOV" title="Play demo video"><img src="demo/demo-thumb.jpg" alt="Santana tuner demo — thumbnail at 0:27 (opens video)" width="720" /></a>
</p>

## Quick links

- **Deploy on the Pi:** [Deployment / Running on Raspberry Pi](#deployment--running-on-raspberry-pi) · scripts in [`deploy/`](deploy/)
- **Local backend and Python core:** [Backend setup guide](embedded/backend/README.md)
- **Pitch stack and hardware scripts:** [note_control README](embedded/note_control/README.md)
- **Contributing / style:** [STYLE.md](STYLE.md)

## Context

This repository is the capstone delivery for **CS506** (Team 11) at UW–Madison: a **multi-service product** we took from informal requirements through design, implementation, automated verification, and **field deployment on a Raspberry Pi**. The course is structured to mirror a real **software development lifecycle**— **sustained teamwork** on a system large enough to need architecture, integration, and operations.

We ran the project with **Agile-style iteration** (Scrum cadence, collaborative planning, and design thinking), **code review–driven development**, and shared Git workflows. The stack reflects how we actually worked: **GitLab CI** for lint, build, test, and coverage; tracked issues and merge requests; documentation and demos as first-class deliverables; and regular checkpoints that mirror **stakeholder updates** in industry. Along the way we were expected to engage with how modern teams split responsibility across roles—product direction, UX, delivery leadership, development, quality, and **DevOps-style** automation and deployment—which shaped how we scoped features, hardening, and this README.

**Santana** itself is the concrete artifact: a **documented, deployable** full-stack application (embedded device + cloud-backed services) aimed at guitarists who want reliable, fast tuning—including quick preset changes for rehearsal or performance—while satisfying course requirements for architecture, data persistence, and operational readiness.

---

## Specification

### Technology Stack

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

### Database

The Pi and remote VM use similar schemas. The remote schema includes extra tables for authentication and device registration.

| Table | Location | Purpose |
|---|---|---|
| `preset` | Local + remote | Stores named six-string tuning presets such as `E Standard` and `Drop D` |
| `device_log` | Local + remote | Stores device events that can be synced to the remote backend |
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

### Class Diagram

```mermaid
flowchart LR
    User(["User<br/>Browser"])
    Guitar(["Guitar"])

    subgraph Pi["Raspberry Pi 5 — Device"]
        direction LR
        style Pi fill:#f3e5f5,stroke:#4a148c,stroke-width:2px,color:#000
        UI["Dashboard<br/>HTML / JS"]
        LB["Spring Boot · :8081<br/>JWT filter chain"]
        PC["Python Core · :8001<br/>FastAPI · YIN · PID"]
        LDB[("Local MySQL<br/>Docker · :3306")]
        HW{{"USB Audio<br/>Servo (GPIO)"}}

        UI --> LB
        LB --> LDB
        LB --> PC
        PC --> HW
    end

    subgraph VM["Cloud VM — Archive"]
        direction LR
        style VM fill:#e1f5fe,stroke:#01579b,stroke-width:2px,color:#000
        RB["Spring Boot · :8080<br/>Auth · Logs · Device"]
        RDB[("Remote MySQL<br/>Docker · :3307")]
        RB --> RDB
    end

    CI[["GitLab CI/CD<br/>lint → build → test → coverage"]]
    style CI fill:#fff8e1,stroke:#f57f17,stroke-width:2px,color:#000

    User -->|HTTPS| UI
    User -->|"POST /api/auth/login"| RB
    LB -->|"POST /api/logs/sync · 30 s"| RB
    HW <-->|"audio · torque"| Guitar

    CI -. push artifacts .-> Pi
    CI -. push artifacts .-> VM

```

## Repository structure

```bash
Project_11/
├── .gitignore
├── README.md
├── ROLES.md
├── SKELETON.md
├── STYLE.md
├── testing.md
├── logo.png
│
├── database/
│   ├── init.sql              # local Pi schema
│   └── init.remote.sql       # remote VM schema (auth, device_info, …)
│
├── demo/
│   ├── demo.MOV             # walkthrough video (README thumbnail links here)
│   └── demo-thumb.jpg       # poster frame at 0:27 for README
│
├── DOCUMENTATION/
│   ├── BOM.txt
│   ├── code_review_guide.md
│   ├── gl-code-quality-report.md
│   ├── supplementary_reference.md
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
│   ├── santana.env           # runtime config (audio, GPIO, PID, ports, DB, REMOTE_BASE_URL)
│   ├── santana-setup.sh      # one-shot install + JAR build + AppCDS
│   ├── santana-startup.sh    # bring up DB, Python core, then backend
│   ├── santana.service       # systemd unit for the app stack
│   └── santana-db.service    # systemd unit for the local MySQL container
│
├── prototypes/              # proof-of-concept scripts kept out of embedded/ coverage
│   └── note_control/
│       ├── live_note_detection.py
│       └── live_test.py
│
└── embedded/
    ├── __init__.py
    ├── docker-compose.yml         # local Pi MySQL (mounts ../database/init.sql)
    ├── docker-compose.remote.yml  # remote VM MySQL + Spring Boot API (mounts ../database/init.remote.sql)
    │
    ├── core/                  # Python tuning API (FastAPI)
    │   ├── api.py
    │   ├── tuner.py
    │   ├── api.md
    │   └── requirements.txt
    │
    ├── note_control/          # pitch detection + motor control
    │   ├── README.md
    │   ├── yin_pitch.py / yin_pitch.md / yin_test.py
    │   ├── FreqToNote.py / FreqToNote_test.py
    │   ├── string_tuning.py
    │   ├── pid.py
    │   ├── pwm_motor.py
    │   ├── run_control_test.py / run_hardware_test.py / test_tuning_session.py
    │   └── requirements.txt
    │
    ├── backend/               # local Spring Boot backend (serves dashboard, talks to Python core)
    │   ├── README.md
    │   ├── build.gradle / settings.gradle / gradlew[.bat]
    │   ├── config/checkstyle/checkstyle.xml
    │   └── src/
    │       ├── main/java/com/santana/localbackend/
    │       │   ├── controller/   # PresetController, TuningController, SkeletonLogController, …
    │       │   ├── model/
    │       │   ├── repository/
    │       │   └── service/
    │       ├── main/resources/
    │       │   ├── application.properties
    │       │   └── static/       # index.html, login.html
    │       └── test/
    │
    └── remote-backend/        # cloud-side Spring Boot backend (auth, log archive, device info)
        ├── build.gradle / settings.gradle / gradlew[.bat]
        ├── config/checkstyle/checkstyle.xml
        └── src/
            ├── main/java/com/santana/remotebackend/
            │   ├── auth/         # AuthController, JWT filter chain
            │   ├── device/       # DeviceInfoController
            │   └── logs/         # DeviceLogController
            ├── main/resources/
            └── test/
```

**Top-level layout**

- `database/` — canonical MySQL init scripts for the local Pi DB and the remote VM DB. Both `docker-compose` files mount from here.
- `demo/` — walkthrough video (see [Demo](#demo)).
- `deploy/` — bash scripts and systemd units for first-time setup, manual launch, and auto-start on the Pi.
- `prototypes/` — optional mic/hardware scripts kept outside `embedded/` so they do not affect package coverage; see `embedded/note_control/README.md` for how to run them.
- `DOCUMENTATION/` — sprint planning, code review guide, bill of materials, and quality reports.
- `embedded/` — all on-device code: Java local backend, Python tuning core, and the cloud-side remote backend.
- `RESEARCH/` — early research reports on signal processing, motor selection, and hardware.
- `TROUBLESHOOTING/` — diagnostic notes captured during integration.

**Documentation**

- **[Backend setup guide](embedded/backend/README.md)** - Local backend setup, Python Core startup, JAR build, and audio device selection
- **[Style guide](STYLE.md)** - Naming, commenting, branch naming, and commit conventions
- **[Research notes](RESEARCH/signal-processing-report.md)** - Signal-processing rationale and related hardware research
- **[Bill of materials](DOCUMENTATION/BOM.txt)** - Hardware components used in the assembled tuner

## Deployment / Running on Raspberry Pi

**Prerequisites:** JDK 21, Python 3 with `venv`, Docker with Docker Compose, and OS audio libraries such as `libportaudio2`, `libsndfile1`, and `libatlas-base-dev`.

All deployment scripts live in `deploy/`.

### First-Time Setup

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

### Running the Stack Manually

```bash
deploy/santana-startup.sh
```

Startup order:

1. Start local MySQL with Docker Compose
2. Wait for MySQL health
3. Start the Python Core with `uvicorn`
4. Wait for the core health endpoint
5. Start the Spring Boot backend JAR on port `8081`

### Accessing the dashboard

The dashboard runs on the Pi at `http://<PI_STATIC_IP>:8081/`. The Pi is assigned a static IP on the local network so its address does not change between reboots.

The remote backend lives on a campus VM and is only reachable through WiscVPN, so both the Pi (for log sync and authentication) and the client device used to log in must have WiscVPN connected.

### Auto-Start on Boot (systemd)

```bash
sudo cp deploy/santana-db.service deploy/santana.service /etc/systemd/system/
sudo systemctl daemon-reload
sudo systemctl enable santana-db.service santana.service
sudo systemctl start santana.service
```

## Behavior

### Authentication

1. Visiting `/` with no JWT in `localStorage` redirects the browser to `login.html`.
2. From the login page, the user can either log in (`POST <remoteBaseUrl>/api/auth/login`) or register (`POST <remoteBaseUrl>/api/auth/register`); a successful response stores the signed JWT and username in `localStorage`.
3. All subsequent calls to the remote backend carry an `Authorization: Bearer <token>` header. The local backend also validates the token before serving protected endpoints.
4. The header shows the logged-in username and a **Logout** button. Logout clears `localStorage` and returns to the login page. An expired or invalid token also redirects back to login rather than freezing the UI.

### Dashboard

After login, the dashboard exposes three tabs in the header:

- **Tuner** — preset and string selection plus the live tuning meter (default tab).
- **Logs** — local device-log entries with a "synced" / "pending" badge and a manual refresh button.
- **Custom Tunings** — create, edit, and delete user-defined presets.

### Tuning a string

1. The dashboard loads presets from `GET /api/presets`.
2. The user selects a preset and string, then starts tuning from the web UI.
3. The local backend sends the target frequency and zero-based string index to the Python Core.
4. The Python Core starts a worker thread and enters `mock`, `listen_only`, or `motor` mode.
5. The frontend polls `GET /api/tuning/state` and shows the current frequency and tuning status.
6. Start and stop actions create local log records, and a scheduler attempts to sync unsynced logs to the remote backend every 30 seconds.

### Custom Tunings

The Custom Tunings tab lets a logged-in user manage presets beyond the seeded defaults:

- A dropdown lists all existing presets; selecting one populates the editor.
- The form switches between **Save** (when creating a new preset) and **Update** / **Delete** (when editing an existing one).
- New presets are saved with `POST /api/presets`, edits with `PUT /api/presets/{id}`, and deletes with `DELETE /api/presets/{id}`.
- The seeded `E Standard` and `Drop D` presets are protected from edit and delete.

### Pitch detection behavior

- The YIN algorithm estimates frequency from a rolling audio buffer.
- `FreqToNote` compares the current frequency against the target string with a tolerance of 5 cents.
- The system reports `flat`, `sharp`, `in_tune`, `waiting_for_signal`, or `out_of_range`.
- A note must be detected as in tune for multiple consecutive frames before the session is marked complete.

### Failure handling

- If the Python Core cannot be reached, the local backend moves the tuning state to `ERROR`.
- If hardware libraries are unavailable, the tuning session falls back to mock or listen-only behavior instead of crashing.
- If remote log sync fails, logs remain unsynced locally and are retried on the next scheduler run.
- An expired or invalid JWT triggers a redirect to the login page rather than letting the UI break silently.

## Standards & Conventions

Project Santana follows the conventions in [`STYLE.md`](STYLE.md).

Key rules used in this repository:

- Java code uses `camelCase` for methods and variables, and `PascalCase` for classes.
- Python and SQL follow `snake_case` naming.
- Complex logic should be documented; obvious code should not be over-commented.
- Functions should remain small and focused where practical.
- Commit messages should be short, imperative, and descriptive.
- Branch names should use the `feature/...` pattern when creating feature work.

