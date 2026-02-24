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
        
        RemoteAPI["Spring Boot API<br/>(Java 17)"]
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
├── .gitignore               # Git ignore (target/, __pycache__, venv/, etc.)
├── .gitlab-ci.yml           # CI/CD Pipelines
├── README.md                # Project Specification
├── docker-compose.prod.yml  # REMOTE VM Orchestration (Spring Boot + MySQL)
│
├── backend/                 # REMOTE TIER: Cloud API (The Archive)
│   ├── Dockerfile
│   ├── pom.xml              # Maven Dependencies (Spring Web, Data JPA, MySQL)
│   └── src/
│       └── main/java/com/santana/remote/
│           ├── controller/  # REST Endpoints (e.g., /api/logs/sync)
│           ├── model/       # JPA Entities (Preset, DeviceLog)
│           └── repository/  # Database access interfaces
│
├── embedded/                # EDGE TIER: Raspberry Pi 5 Code
│   │
│   ├── docker-compose.yml   # LOCAL Pi Orchestration (MySQL Container Only)
│   │
│   ├── manager/             # APPLICATION B: Local UI & Sync (Java Spring Boot)
│   │   ├── pom.xml          # Maven Dependencies (Thymeleaf, Spring Web, Data JPA)
│   │   └── src/
│   │       └── main/
│   │           ├── resources/
│   │           │   ├── application.properties # Local DB Connection
│   │           │   ├── static/                # CSS/JS assets
│   │           │   └── templates/             # index.html (Thymeleaf)
│   │           └── java/com/santana/local/
│   │               ├── controller/  # Serves the Web Dashboard
│   │               ├── service/     # SyncTask (@Scheduled) & RestClient
│   │               ├── model/       # JPA Entities (Mirrors backend)
│   │               └── repository/  # Local DB access
│   │
│   └── core/                # APPLICATION A: Hardware Control (Python 3)
│       ├── requirements.txt # Deps: fastapi, uvicorn, pyaudio, adafruit-circuitpython-motor
│       ├── src/
│       │   ├── api.py       # Internal REST API (Listens for commands from Java Manager)
│       │   ├── audio.py     # Reads PyAudio USB ADC stream (RMS volume/FFT)
│       │   └── motor.py     # Adafruit continuous servo control logic
│       └── tests/           # Hardware mock tests
│
└── database/                # SHARED: Database Definitions
    ├── init.sql             # Table schemas (Used by BOTH Remote and Local Docker)
    └── seed_data.sql        # Standard Tunings (E Standard, Drop D)

```
#### Behavior

#### Sequence Diagram


### Standards & Conventions

<!--This is a link to a seperate coding conventions document / style guide-->
[Style Guide & Conventions](STYLE.md)
