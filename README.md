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

### System Architecture Diagram

```mermaid
graph TD
    %% -- ACTORS --
    UserPhone(("User (Laptop/Phone)"))
    Guitar(("Electric Guitar"))

    %% -- REMOTE CLOUD TIER --
    subgraph Cloud_VM ["Remote Linux VM (The Archive)"]
        style Cloud_VM fill:#e1f5fe,stroke:#01579b,stroke-width:2px, color:#000
        
        RemoteAPI["Spring Boot API<br/>(Java 21)"]
        RemoteDB[("Remote MySQL<br/>(Docker)")]
        
        RemoteAPI -- JDBC --> RemoteDB
    end

    %% -- EDGE TIER --
    subgraph Raspberry_Pi ["Raspberry Pi 5 (The Device)"]
        style Raspberry_Pi fill:#f3e5f5,stroke:#4a148c,stroke-width:2px,color:#000

        %% -- LOCAL DOCKER --
        subgraph Local_Docker ["Docker Engine"]
            style Local_Docker fill:#ffffff,stroke:#666,stroke-dasharray: 5 5, color:#000
            LocalDB[("Local MySQL")]
        end

        %% -- JAVA MANAGER PROCESS --
        subgraph Java_Manager ["Application B: Manager (Java Spring Boot)"]
            style Java_Manager fill:#fff3e0,stroke:#e65100,stroke-width:2px,color:#000
            
            LocalWeb["Web Dashboard<br/>(Thymeleaf / Controllers)"]
            SyncTask["Sync Service<br/>(@Scheduled Task)"]
            RestClient["REST Client<br/>(RestTemplate / WebClient)"]

            LocalWeb -- Reads/Writes --> LocalDB
            LocalWeb -- Triggers --> SyncTask
            LocalWeb -- Commands --> RestClient
        end

        %% -- PYTHON CORE PROCESS --
        subgraph Python_Core ["Application A: Core (Python 3)"]
            style Python_Core fill:#e8f5e9,stroke:#1b5e20,stroke-width:2px,color:#000
            
            PythonAPI["Internal REST API Server<br/>(FastAPI)"]
            
            subgraph Motor_Logic ["Motor Control Logic (Closed Loop)"]
                style Motor_Logic fill:#c8e6c9,stroke:#2e7d32,stroke-width:1px,stroke-dasharray: 5 5,color:#000
                
                TargetFreq("Target Freq (Hz)")
                ErrorCalc{"Calculate Error"}
                PID["PID Controller<br/>(P/I/D Adjustments)"]
                MotorThrottle["Set Motor Throttle<br/>(Adafruit)"]
                DSP["Read & Detect Pitch<br/>(PyAudio / NumPy)"]
                StopMotor["Stop Motor<br/>(In Tune)"]
                
                TargetFreq --> ErrorCalc
                ErrorCalc -- "Error > Tolerance" --> PID
                PID --> MotorThrottle
                MotorThrottle -. "Changes Pitch" .-> DSP
                DSP -- "Current Hz" --> ErrorCalc
                ErrorCalc -- "Error ≈ 0" --> StopMotor
            end

            PythonAPI -- "Start Tuning<br/>{'command': 'TUNE'}" --> TargetFreq
        end

        %% -- HARDWARE PERIPHERALS --
        subgraph Peripherals ["Hardware"]
            style Peripherals fill:#f5f5f5,stroke:#666,color:#000
            USB_ADC["USB Guitar Cable<br/>(Built-in ADC)"]
            PCA9685["Driver<br/>(I2C to PWM)"]
            Servo["Continuous Rotation Servo"]
            ExtPower["5V/3A DC Wall Adapter"]
        end
        
        DSP -- "Reads Audio Stream" --> USB_ADC
        MotorThrottle -- "I2C Commands" --> PCA9685
        PCA9685 -- "PWM Control" --> Servo
        ExtPower -- "High Current Power" --> PCA9685
    end

    %% -- INTERACTIONS --
    
    %% 1. User Web Flow
    UserPhone -- "1. HTTP GET/POST<br/>(Dashboard)" --> LocalWeb
    
    %% 2. Sync Flow
    SyncTask -- "2. HTTP POST (JSON)<br/>(Backup Logs)" --> RemoteAPI

    %% 3. Internal REST Communication
    RestClient -- "3. Local HTTP POST" --> PythonAPI

    %% 4. Physical Interaction
    Guitar -- "1/4 inch Audio Cable" --> USB_ADC
    Servo -- "Physically Turns Peg" --> Guitar
```



### Repo Structure

```bash
Project_11/
├── .gitignore
├── README.md                        # Project specification (this file)
├── ROLES.md
├── SKELETON.md
├── STYLE.md
│
├── database/                        # Shared database definitions
│   ├── init.sql                     # Local MySQL schema
│   └── init.remote.sql              # Remote MySQL schema
│
├── DOCUMENTATION/
│   ├── code_review_guide.md
│   ├── gl-code-quality-report.md
│   ├── supplementary_reference.md
│   └── Sprint Planning/
│       ├── SPRINT2_PLAN.md
│       └── SPRINT2_PLAN2.md
│
├── RESEARCH/                        # Hardware & signal processing research
│   ├── motor-report.md
│   ├── motor-library-report.md
│   ├── signal-processing-report.md
│   └── ...
│
└── embedded/                        # Edge tier: Raspberry Pi 5
    ├── .env
    ├── docker-compose.yml           # Local MySQL container
    ├── docker-compose.remote.yml    # Remote MySQL container
    │
    ├── core/                        # Python Core: FastAPI tuning service
    │   ├── __init__.py
    │   ├── api.py                   # FastAPI endpoints (/tune, /stop, /status)
    │   ├── tuner.py                 # TunerService wrapper around TuningSession
    │   ├── api.md                   # Quick curl reference
    │   └── requirements.txt
    │
    ├── note_control/                # Pitch detection & motor control (Python)
    │   ├── __init__.py
    │   ├── yin_pitch.py             # YIN pitch detection algorithm
    │   ├── FreqToNote.py            # Frequency → note/tuning-status mapper
    │   ├── string_tuning.py         # TuningSession orchestration
    │   ├── pid.py                   # PID controller
    │   ├── pwm_motor.py             # Servo motor driver
    │   ├── test_yin.py
    │   ├── TestFreqToNote.py
    │   └── requirements.txt
    │
    ├── backend/                     # Local backend: Java Spring Boot (port 8081)
    │   ├── README.md                # Setup guide (Python Core + JAR build)
    │   ├── build.gradle
    │   ├── gradlew / gradlew.bat
    │   └── src/
    │       ├── main/
    │       │   ├── java/com/santana/localbackend/
    │       │   │   ├── LocalBackendApplication.java
    │       │   │   ├── controller/  # TuningController, PresetController, LogController
    │       │   │   ├── model/       # TuningState, Preset, SkeletonLog
    │       │   │   ├── repository/  # JPA repositories
    │       │   │   └── service/     # TuningService, PresetService, LogSyncScheduler
    │       │   └── resources/
    │       │       ├── application.properties
    │       │       └── static/
    │       │           └── index.html   # Frontend dashboard
    │       └── test/
    │           ├── java/com/santana/localbackend/
    │           │   ├── TuningServiceTest.java
    │           │   ├── TuningControllerTest.java
    │           │   └── ...
    │           └── resources/
    │               └── application-test.properties
    │
    └── remote-backend/              # Remote backend: Spring Boot (cloud VM)
        ├── build.gradle
        ├── gradlew / gradlew.bat
        └── src/
            └── main/java/com/santana/remotebackend/logs/
                ├── DeviceLog.java
                ├── DeviceLogController.java
                ├── DeviceLogRepository.java
                └── DeviceLogSyncRequest.java
```

**Documentation**

- **[Backend (local Java + Python Core setup)](embedded/backend/README.md)** — Run the Spring Boot backend, Python Core first-time setup, JAR build, and audio device selection.

### Deployment / Running on Raspberry Pi

**Prerequisites:** JDK 21, Python 3 + venv, [Docker + Docker Compose](https://docs.docker.com/engine/install/debian/), and OS audio libraries (`libportaudio2`, `libsndfile1`, `libatlas-base-dev`). Docker must be installed manually; the setup script handles the rest.

All deployment scripts live in the `deploy/` directory.

#### First-Time Setup

```bash
chmod +x deploy/santana-setup.sh deploy/santana-startup.sh
deploy/santana-setup.sh
```

This installs system packages, creates the Python venv, builds the backend JAR with an AppCDS archive, and generates a default `deploy/santana.env`. Review that env file and adjust hardware flags, audio device index, and PID parameters for your Pi.

Set `SKIP_APT=true` to skip package installation, or `INSTALL_HW_DEPS=false` to skip `gpiozero` and other hardware-only Python packages.

#### Running the Stack Manually

```bash
deploy/santana-startup.sh
```

Starts MySQL, the Python tuning core, and the Spring Boot backend in sequence — with health checks between each step. Press `Ctrl+C` to shut everything down cleanly.

#### IP Registration (SSH Tunnel + Duo)

The Pi registers its IP with the remote backend so you can discover the dashboard address. Instead of a persistent VPN, the `santana-register-ip.sh` script opens a short-lived SSH tunnel to `cs506x11.cs.wisc.edu`, POSTs the IP, and tears down the tunnel.

**Prerequisites:** `expect` must be installed (`sudo apt install expect`).

**Configuration:** Set the following in `deploy/santana.env`:

| Variable | Default | Purpose |
|---|---|---|
| `SSH_HOST` | `cs506x11.cs.wisc.edu` | SSH jump host |
| `SSH_USER` | `mtyagi` | NetID username |
| `SSH_PASSWORD` | *(required)* | NetID password |
| `SSH_TUNNEL_PORT` | `18080` | Local port for the forwarded tunnel |
| `REMOTE_PORT` | `8080` | Port of the remote backend on the SSH host |

**Auth flow:** The script sends your password, auto-selects Duo option **1**, and waits for you to approve the push on your phone. Once approved, the IP is posted and the tunnel closes.

#### Auto-Start on Boot (systemd)

To have the database and app start automatically when the Pi boots:

```bash
# Copy unit files to systemd
sudo cp deploy/santana-db.service deploy/santana.service \
       deploy/santana-register-ip.service \
       /etc/systemd/system/

# Reload, enable, and start
sudo systemctl daemon-reload
sudo systemctl enable santana-db.service santana.service
sudo systemctl start santana.service
```

The `santana-register-ip.service` is intentionally **not** enabled at boot — run it manually after boot so you can approve the Duo push:

```bash
sudo systemctl start santana-register-ip.service
```

**Note:** The unit files assume the project is at `/home/pi/Project_11`. Edit the paths in the `.service` files if your install location differs.

Check status and logs:

```bash
sudo systemctl status santana.service
journalctl -u santana.service -f
journalctl -u santana-register-ip.service
```

To disable auto-start: `sudo systemctl disable santana-db.service santana.service`

#### Finding the Pi's IP

After running the IP registration script (and approving the Duo push), query the remote backend from a machine that can reach it:

```bash
curl http://<remote-vm>:8080/api/device/ip
```

This returns the Pi's hostname, IP, and dashboard port. Access the dashboard at `http://<ip>:<port>`.

#### Behavior

#### Sequence Diagram

### Standards & Conventions



[Style Guide & Conventions](STYLE.md)# Project-Santana
