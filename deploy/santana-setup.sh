#!/usr/bin/env bash
set -euo pipefail

DEPLOY_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$DEPLOY_DIR/.." && pwd)"
cd "$PROJECT_ROOT"

log()  { echo "[setup] $*"; }
warn() { echo "[setup] WARNING: $*" >&2; }
die()  { echo "[setup] FATAL: $*" >&2; exit 1; }

SKIP_APT="${SKIP_APT:-false}"
SKIP_APPCDS="${SKIP_APPCDS:-false}"
INSTALL_HW_DEPS="${INSTALL_HW_DEPS:-true}"

# ── 0. Preflight checks ─────────────────────────────────────────────────────

log "Running first-time setup for Santana…"
log "Project root: $PROJECT_ROOT"

if [[ "$SKIP_APT" != "true" ]]; then
    if ! command -v sudo &>/dev/null; then
        die "sudo is required to install system packages. Set SKIP_APT=true to skip."
    fi
fi

# ── 1. System prerequisites ─────────────────────────────────────────────────

if [[ "$SKIP_APT" == "true" ]]; then
    log "Skipping apt packages (SKIP_APT=true)."
else
    log "Installing system packages…"
    sudo apt-get update -qq
    sudo apt-get install -y -qq \
        openjdk-21-jdk \
        python3 python3-pip python3-venv \
        libportaudio2 libsndfile1 libatlas-base-dev \
        curl expect
fi

missing=()
command -v java    &>/dev/null || missing+=("java (JDK 21)")
command -v python3 &>/dev/null || missing+=("python3")
command -v docker  &>/dev/null || missing+=("docker")
command -v curl    &>/dev/null || missing+=("curl")
if (( ${#missing[@]} )); then
    warn "Missing commands: ${missing[*]}"
    warn "Install them before running santana-startup.sh."
    if ! command -v docker &>/dev/null; then
        warn "Docker must be installed manually: https://docs.docker.com/engine/install/debian/"
        warn "Then: sudo usermod -aG docker \$USER && newgrp docker"
    fi
fi

java_version="$(java -version 2>&1 | head -1 || true)"
log "Java: $java_version"
log "Python: $(python3 --version 2>&1 || echo 'not found')"
log "Docker: $(docker compose version 2>&1 || echo 'not found')"

# ── 2. Python virtual environment ───────────────────────────────────────────

VENV_DIR="embedded/.venv"

if [[ -d "$VENV_DIR" ]]; then
    log "Python venv already exists at $VENV_DIR — reinstalling packages."
else
    log "Creating Python venv at $VENV_DIR…"
    python3 -m venv "$VENV_DIR"
fi

# shellcheck disable=SC1091
source "$VENV_DIR/bin/activate"
log "Activated venv."

log "Installing core Python dependencies…"
pip install --upgrade pip -q
pip install -r embedded/core/requirements.txt -q

if [[ "$INSTALL_HW_DEPS" == "true" ]]; then
    log "Installing hardware Python dependencies (note_control)…"
    pip install -r embedded/note_control/requirements.txt -q
else
    log "Skipping hardware deps (INSTALL_HW_DEPS=false)."
fi

deactivate
log "Python venv ready."

# ── 3. Build the backend JAR ────────────────────────────────────────────────

BACKEND_DIR="embedded/backend"
JAR_PATH="$BACKEND_DIR/build/libs/localbackend-0.0.1-SNAPSHOT.jar"

log "Building Spring Boot backend JAR…"
(cd "$BACKEND_DIR" && ./gradlew bootJar --no-daemon -q)

if [[ ! -f "$JAR_PATH" ]]; then
    die "JAR build succeeded but file not found at $JAR_PATH"
fi
log "Backend JAR ready: $JAR_PATH"

# ── 4. AppCDS archive (optional) ────────────────────────────────────────────

APPCDS_PATH="$BACKEND_DIR/app.jsa"

if [[ "$SKIP_APPCDS" == "true" ]]; then
    log "Skipping AppCDS archive (SKIP_APPCDS=true)."
elif [[ -f "$APPCDS_PATH" ]]; then
    log "AppCDS archive already exists at $APPCDS_PATH — skipping."
    log "  Delete it and re-run setup to regenerate."
else
    log "Creating AppCDS archive (training run)…"
    java \
        -XX:ArchiveClassesAtExit="$APPCDS_PATH" \
        -Dspring.context.exit-on-refresh=true \
        -jar "$JAR_PATH" || {
        warn "AppCDS training run failed — the startup script will still work without it."
    }
    if [[ -f "$APPCDS_PATH" ]]; then
        log "AppCDS archive ready: $APPCDS_PATH"
    fi
fi

# ── 5. Environment file ─────────────────────────────────────────────────────

ENV_FILE="deploy/santana.env"

if [[ -f "$ENV_FILE" ]]; then
    log "Environment file already exists at $ENV_FILE — not overwriting."
else
    log "Creating default environment file at $ENV_FILE…"
    cat > "$ENV_FILE" <<'ENVEOF'
# ── Santana environment configuration ──
# Sourced by santana-startup.sh on launch.

# ── Hardware / tuning mode ───────────────────────────────────────────────────
# TUNING_MODE overrides the flags below. Values: "motor", "mock_motor", "mock"
# TUNING_MODE=motor

# Set to true to simulate all hardware (audio + motor). Leave false on the Pi.
MOCK_HARDWARE=false
MOCK_MOTOR=false

# ── Audio & servo ────────────────────────────────────────────────────────────
# List devices: python3 -c "import sounddevice; print(sounddevice.query_devices())"
# AUDIO_DEVICE_INDEX=3

SERVO_GPIO_PIN=24

# ── PID tuning parameters(update hardcoded values to reference this env file) ───────────────────────────────────────────────────
PID_KP=0.01
PID_KI=0.001
PID_KD=0.0

# ── Ports ────────────────────────────────────────────────────────────────────
# Python Core port — must match core.base-url in application.properties
CORE_PORT=8001
# Spring Boot backend port — must match server.port in application.properties
BACKEND_PORT=8081

# ── Database ─────────────────────────────────────────────────────────────────
# Must match embedded/docker-compose.yml and application.properties
DB_USER=santana
DB_PASSWORD=santana

# ── Remote backend ───────────────────────────────────────────────────────
# URL of the remote VM running the cloud backend (used by log sync + IP registration)
REMOTE_BASE_URL=http://128.105.37.145:8080

# ── SSH tunnel (IP registration) ────────────────────────────────────────
# Used by santana-register-ip.sh to open a transient tunnel and POST the Pi's IP.
SSH_HOST=cs506x11.cs.wisc.edu
SSH_USER=mtyagi
SSH_PASSWORD=
SSH_TUNNEL_PORT=18080
REMOTE_PORT=8080

# ── Startup behaviour ───────────────────────────────────────────────────────
DB_WAIT_TIMEOUT=60
CORE_WAIT_TIMEOUT=30
BACKEND_JVM_OPTS="-Xms128m -Xmx256m -XX:+UseSerialGC"
STOP_DB_ON_EXIT=false
ENVEOF
    log "Edit $ENV_FILE with values appropriate for your Pi."
fi

# ── Done ─────────────────────────────────────────────────────────────────────

echo ""
log "════════════════════════════════════════════"
log " Setup complete!"
log "════════════════════════════════════════════"
echo ""
log "Next steps:"
log "  1. Review and edit deploy/santana.env"
log "  2. Run: deploy/santana-startup.sh"
echo ""
