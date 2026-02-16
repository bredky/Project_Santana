# Specification Document

## TeamName

Team_11 Project Santana

### Project Abstract

Our project uses a motor to tune a guitar to a desired tuning. The user must place the tool onto a tuning peg and pluck a string to tune and the device will read the signal and adjust the string accordingly.

### Customer

Customer 1: CS506 Instructional Staff. Our customer needs a database built in MySQL and Java.

Customer 2: A casual guitar player who needs a quick and efficient way to tune their guitar

Customer 3: Performer who needs a fast way to change tunings on stage


### Specification



#### Technology Stack


#### Database



#### Class Diagram


#### Flowchart


### Repo Structure
Project_11/
├── .gitignore             # Git ignore (Binary objects, OS files)
├── .gitlab-ci.yml         # CI/CD Pipelines
├── README.md              # Project Specification
├── ROLES.md               # Weekly Assignments (Scrum Master / Product Owner)
├── SKELETON.md            # This structure doc
├── STYLE.md               # Coding Standards & Setup Guide
├── logo.png               # Team Logo
├── docker-compose.prod.yml # Orchestration for REMOTE VM (Spring Boot + MySQL)
│
├── backend/               # REMOTE TIER: Spring Boot Service (Cloud VM)
│   ├── Dockerfile
│   ├── src/
│   │   ├── main/java/com/santana/
│   │   │   ├── model/     # Hibernate Entities (@Entity)
│   │   │   ├── repo/      # Spring Data JPA Repositories
│   │   │   ├── controller/# REST API Endpoints (Sync Ingestion & Data Retrieval)
│   │   │   └── service/   # Logic: Archival & Data Dump
│   │   └── test/          # JUnit 5 Tests
│   └── pom.xml
│
├── embedded/              # EDGE TIER: Raspberry Pi Code
│   │
│   ├── docker-compose.yml # Orchestration for LOCAL Pi (MySQL Only)
│   │
│   ├── core/              # APPLICATION A: C++ Tuner Core (Real-time)
│   │   ├── CMakeLists.txt # Build config for the C++ executable
│   │   ├── src/
│   │   │   ├── main.cpp       # Entry point: Starts Loop & IPC Server
│   │   │   ├── ipc/           # Inter-Process Communication
│   │   │   │   ├── Server.cpp      # Socket listener (ZMQ/TCP)
│   │   │   │   └── CommandHandler.cpp # Parses {"cmd": "tune", "freq": 82.4}
│   │   │   ├── audio/         # Signal Processing
│   │   │   │   ├── PiezoSensor.cpp # SPI/ADC Data Capture
│   │   │   │   └── DspAlgo.cpp     # FFT / Autocorrelation
│   │   │   ├── motor/         # Actuation
│   │   │   │   ├── ServoDriver.cpp # PWM Control (pigpio)
│   │   │   │   └── PidController.cpp
│   │   │   └── physical_ui/   # On-Device Feedback
│   │   │       ├── DisplayDriver.cpp # I2C LCD/OLED updates (Real-time Hz)
│   │   │       └── InputHandler.cpp  # Buttons/Rotary interrupts
│   │
│   ├── manager/           # APPLICATION B: Python Manager (Connectivity)
│   │   ├── main.py        # Entry point: Starts Web & Sync threads
│   │   ├── requirements.txt # Deps: flask, mysql-connector, requests
│   │   ├── web/           # UNIFIED DASHBOARD
│   │   │   ├── app.py          # Flask App (Aggregates Local DB + Cloud API data)
│   │   │   ├── templates/      # Dashboard HTML
│   │   │   └── static/         # CSS/JS
│   │   ├── database/      # Data Layer
│   │   │   ├── db_manager.py   # Connects to Local MySQL Docker (Primary DB)
│   │   │   └── sync_service.py # Background Service: Pushes logs to Cloud
│   │   └── ipc/           # Talk to C++ Core
│   │       └── client.py       # Sends commands to localhost port
│   │
│   └── services/          # Systemd files (tuner-core.service, tuner-manager.service)
│
└── database/              # Shared Data Definitions
    ├── init.sql           # Schema (Applied to BOTH Remote and Local DBs)
    └── seed_data.sql      # Standard Tunings (E Std, Drop D, etc.)

#### Behavior

#### Sequence Diagram


### Standards & Conventions

<!--This is a link to a seperate coding conventions document / style guide-->
[Style Guide & Conventions](STYLE.md)
