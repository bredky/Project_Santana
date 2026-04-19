# Backend

This directory contains the Spring Boot application for the local backend. The backend forwards tune/stop commands to the **Python Core** (a FastAPI tuning service) and polls it for live tuning state. Both services must be running for tuning to work.

## Python Core: First-Time Setup

The tuning logic runs in a separate Python process. The Java backend expects it at `http://localhost:8001` (configured via `core.base-url` in `application.properties`).

### 1. Install Python

- **Linux / Raspberry Pi:** `sudo apt install python3 python3-pip python3-venv`
- **macOS:** `brew install python` or download from [python.org](https://www.python.org/downloads/)
- **Windows:** Install from [python.org](https://www.python.org/downloads/) and ensure `python` and `pip` are on your `PATH`.

Verify:

```bash
python3 --version
pip3 --version
```

### 2. Install Dependencies

From the **project root** (`Project_11/`), create a virtual environment inside `embedded/` and install the core's requirements:

```bash
cd embedded
python3 -m venv .venv
source .venv/bin/activate   # Windows: .venv\Scripts\activate
pip install -r core/requirements.txt
```

Activating the venv makes `pip` and `uvicorn` use that environment. If you install packages globally instead, you can skip the activate step and run `uvicorn` from your normal shell.

`core/requirements.txt` includes: `fastapi`, `uvicorn[standard]`, `numpy`, `scipy`, `sounddevice`, `pydantic`. On a Raspberry Pi with hardware you may also need `pip install -r note_control/requirements.txt` (includes `gpiozero`); on a laptop/Windows without hardware, skip it.

### 3. Run the Python Core

The uvicorn command can be run from  `embedded/` :

```bash
cd Project_11
MOCK_HARDWARE=true uvicorn embedded.core.api:app --reload --port 8001
```

- **`MOCK_HARDWARE=true`** — Simulates tuning without real audio/motor hardware. Use this on any dev machine that isn't the Raspberry Pi. Omit this when running on the Pi with a real microphone and servo.
- **`MOCK_MOTOR=true`** — Uses the real audio/ADC input path but skips servo control. This is the manual-tuner mode: the webpage still shows live Hz and flat/sharp/in-tune status while the user tunes by hand.
- **`--port 8001`** — Must match `core.base-url` in `application.properties`.
- `uvicorn` stays in the foreground while the API is running. If startup succeeds, the terminal will remain busy until you stop it with `Ctrl-C`.

#### Selecting an Audio Device (Raspberry Pi / real hardware)

When running with real hardware (without `MOCK_HARDWARE`), the core uses the system default audio input. To select a specific microphone, set `AUDIO_DEVICE_INDEX`. First, list available devices:

```bash
python3 -c "import sounddevice; print(sounddevice.query_devices())"
```

Find the index of your microphone in the output, then pass it when starting the core:

```bash
AUDIO_DEVICE_INDEX=3 uvicorn embedded.core.api:app --reload --port 8001
```

If you want live pitch detection without the motor attached, combine the audio device selection with `MOCK_MOTOR=true`:

```bash
MOCK_MOTOR=true AUDIO_DEVICE_INDEX=3 uvicorn embedded.core.api:app --reload --port 8001
```

Once uvicorn shows `Uvicorn running on http://127.0.0.1:8001`, you can start the Java backend.

---

## Production Deployment and Optimization

Running `./gradlew bootRun` is great for local development, but it carries overhead. When deploying to a resource-constrained environment (like a Raspberry Pi), it is highly recommended to build an executable JAR and use **Application Class-Data Sharing (AppCDS)** to significantly decrease the startup time and improve efficiency.

Follow these steps to optimize the launch process:

### 1. Build an Executable "Fat" JAR

Instead of running the application via Gradle, compile the application (from `/embedded/backend`) into a single executable JAR file.

```bash
./gradlew bootJar
```

This will create a `.jar` file in the `build/libs/` directory (e.g., `build/libs/localbackend-0.0.1-SNAPSHOT.jar`). You can now copy this JAR over to the target deployment device (or git clone the repo to the target device and run the build command there).

### 2. Create the AppCDS Archive (Training Run)

AppCDS (Application Class-Data Sharing) creates an archive of loaded classes so the JVM doesn't have to parse them on every startup, dramatically improving startup time.

Run the following command to perform a "training run". This will start the application, generate the archive file (`app.jsa`), and then immediately exit:

```bash
java -XX:ArchiveClassesAtExit=app.jsa -Dspring.context.exit-on-refresh=true -jar build/libs/localbackend-0.0.1-SNAPSHOT.jar
```

You should see logs indicating a graceful shutdown immediately after startup. A new file named `app.jsa` will be generated in the current directory.

### 3. Run the Application using the Cached Archive

Now you can run the application normally, instructing the JVM to use the shared archive you just generated. This completely bypasses the Gradle overhead and utilizes the cached classes:

```bash
java -XX:SharedArchiveFile=app.jsa -jar build/libs/localbackend-0.0.1-SNAPSHOT.jar
```

> **Note:** If running on a resource-constrained device like a Raspberry Pi, consider adding JVM flags to limit memory usage and use a more suitable Garbage Collector, such as:
> `java -Xms128m -Xmx256m -XX:+UseSerialGC -XX:SharedArchiveFile=app.jsa -jar build/libs/localbackend-0.0.1-SNAPSHOT.jar`
