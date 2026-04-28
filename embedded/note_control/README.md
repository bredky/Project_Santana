# Note Control README

AI-generated helper doc for teammate setup and local testing.

Assume `<repo-root>` means the top-level `Project_11` directory on the local machine.

## What This Folder Contains

`embedded/note_control` contains the lower-level Python tuning logic used by the FastAPI core:

- `string_tuning.py`: tuning session orchestration
- `FreqToNote.py`: maps measured frequency to flat/sharp/in-tune
- `yin_pitch.py`: pitch detection
- `pid.py`: PID controller
- `pwm_motor.py`: servo control wrapper

The FastAPI server in `embedded/core/api.py` imports this package and exposes the `/tune`, `/stop`, and `/status` endpoints that the Java backend calls.

## Recommended Way To Run The Full Tuning Path

Open 3 terminals.

### Terminal 1: local database

From the repo root:

```bash
cd <repo-root>
docker compose -f embedded/docker-compose.yml up -d
```

### Terminal 2: Python FastAPI core

From the repo root:

```bash
cd <repo-root>
python3 -m venv .venv
source .venv/bin/activate
pip install -r embedded/core/requirements.txt
PYTHONPATH=. MOCK_HARDWARE=true uvicorn embedded.core.api:app --host 127.0.0.1 --port 8001
```

Notes:

- Run this from the repo root, not from `~`
- `MOCK_HARDWARE=true` is the safest local-dev mode. It avoids requiring guitar, microphone, or servo hardware.
- `MOCK_MOTOR=true` is different: it disables the servo, but it still uses the live audio path for manual tuning.
- `uvicorn` is a foreground server process, so this terminal should stay occupied until you stop it with `Ctrl-C`.
- Keep this terminal open while testing

FastAPI sanity check:

```bash
curl http://127.0.0.1:8001/status
```

Expected shape:

```json
{"state":"idle","current_hz":null,"target_hz":null,"confidence":null,"string_index":null,"detected_note":null,"tuning_result":null,"hardware_mode":"mock","motor_enabled":false}
```

### Terminal 3: Java backend

```bash
cd <repo-root>/embedded/backend
./gradlew bootRun
```

Keep this terminal open too.

Backend sanity check:

```bash
curl http://127.0.0.1:8081/api/tuning/state
```

If FastAPI is reachable, this should return JSON instead of a connection error.

## End-To-End API Test

Start a tuning session through the Java backend:

```bash
curl -i -X POST http://127.0.0.1:8081/api/tuning/start \
  -H "Content-Type: application/json" \
  -d '{"targetHz":110.0,"stringIndex":1,"presetName":"E Standard","stringLabel":"A"}'
```

Poll the backend state:

```bash
curl http://127.0.0.1:8081/api/tuning/state
```

Poll the FastAPI state directly:

```bash
curl http://127.0.0.1:8001/status
```

Stop tuning:

```bash
curl -X POST http://127.0.0.1:8081/api/tuning/stop \
  -H "Content-Type: application/json" \
  -d '{}'
```

## Browser Test

After the Java backend is running, open:

```text
http://127.0.0.1:8081
```

Pick a preset and string, then click `Tune`.

With `MOCK_HARDWARE=true`, the current frequency should move toward the target and eventually finish without needing the real device.

With `MOCK_MOTOR=true`, the current frequency comes from the live input device and the backend/frontend stay in a listen-only mode until the string is manually brought into tune.

## Running Note-Control-Only Scripts

The unit-test scripts use absolute imports (`from embedded.note_control...`)
and must be invoked as modules from the repo root, matching how CI runs them
in `python-test-job`.

### Frequency-to-note unit tests

```bash
cd <repo-root>
python3 -m embedded.note_control.FreqToNote_test
```

### YIN pitch tests

```bash
cd <repo-root>
python3 -m embedded.note_control.yin_test
```

### Control tests

```bash
cd <repo-root>
python3 -m embedded.note_control.run_control_test
```

### Tuning session tests

```bash
cd <repo-root>
python3 -m pytest embedded/note_control/test_tuning_session.py -v
```

### Live microphone pitch prototype

Requires audio input hardware and `sounddevice`. This prototype lives
outside `embedded/` so it does not affect package coverage. Set
`PYTHONPATH` to the repo root so `embedded.note_control` imports resolve:

```bash
cd <repo-root>
PYTHONPATH=. python3 prototypes/note_control/live_test.py
```

### Legacy interactive tuning prototype

This older proof-of-concept loop is also retained outside `embedded/`:

```bash
cd <repo-root>
PYTHONPATH=. python3 prototypes/note_control/live_note_detection.py
```

### Servo hardware test

Run this only on the target device with the servo actually connected:

```bash
cd <repo-root>
python3 -m embedded.note_control.run_hardware_test
```

## Common Problems

### `Connection refused` from `/api/tuning/state`

The Java backend is up, but FastAPI is not running on port `8001`.

### `curl http://127.0.0.1:8081/...` fails

The Java backend is not running. Restart `./gradlew bootRun`.

### `curl http://127.0.0.1:8001/status` fails

The FastAPI process is not running, or it was started from the wrong directory.

### The virtual environment shows up in `git status`

`.venv/` is now ignored. If it was already staged, unstage it with:

```bash
git restore --staged .venv
```

## Current Known Good Startup Order

1. Start MySQL with Docker
2. Start FastAPI on `127.0.0.1:8001`
3. Start Spring Boot on `127.0.0.1:8081`
4. Test `/status`, then `/api/tuning/state`, then `/api/tuning/start`

For the canonical Pi-side env vars (audio device, servo GPIO pin, PID gains)
see `deploy/santana.env`.
