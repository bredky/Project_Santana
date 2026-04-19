#!/usr/bin/env bash
set -euo pipefail

# ── Resolve project root (parent of deploy/) ────────────────────────────────
DEPLOY_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$DEPLOY_DIR/.." && pwd)"
cd "$PROJECT_ROOT"

# ── Source optional env file ─────────────────────────────────────────────────
ENV_FILE="${SANTANA_ENV_FILE:-deploy/santana.env}"
if [[ -f "$ENV_FILE" ]]; then
    set -a
    # shellcheck disable=SC1090
    source "$ENV_FILE"
    set +a
    echo "[startup] Loaded environment from $ENV_FILE"
fi

# ── Configurable defaults ────────────────────────────────────────────────────
CORE_PORT="${CORE_PORT:-8001}"
BACKEND_PORT="${BACKEND_PORT:-8081}"
AUDIO_DEVICE_INDEX="${AUDIO_DEVICE_INDEX:-0}"
SERVO_GPIO_PIN="${SERVO_GPIO_PIN:-24}"
DB_PASSWORD="${DB_PASSWORD:-santana}"
DB_WAIT_TIMEOUT="${DB_WAIT_TIMEOUT:-60}"
CORE_WAIT_TIMEOUT="${CORE_WAIT_TIMEOUT:-30}"
BACKEND_JAR="${BACKEND_JAR:-embedded/backend/build/libs/localbackend-0.0.1-SNAPSHOT.jar}"
APPCDS_ARCHIVE="${APPCDS_ARCHIVE:-embedded/backend/app.jsa}"
BACKEND_JVM_OPTS="${BACKEND_JVM_OPTS:--Xms128m -Xmx256m -XX:+UseSerialGC}"
STOP_DB_ON_EXIT="${STOP_DB_ON_EXIT:-false}"

UVICORN_PID=""
BACKEND_PID=""
CLEANING_UP=false

# ── Helpers ──────────────────────────────────────────────────────────────────
log()  { echo "[startup] $*"; }
warn() { echo "[startup] WARNING: $*" >&2; }
die()  { echo "[startup] FATAL: $*" >&2; exit 1; }

port_in_use() {
    # Returns 0 if something is listening on the given TCP port.
    ss -tlnp 2>/dev/null | grep -q ":${1} " \
        || netstat -tlnp 2>/dev/null | grep -q ":${1} "
}

cleanup() {
    if [[ "$CLEANING_UP" == "true" ]]; then return; fi
    CLEANING_UP=true
    local exit_code=$?
    log "Shutting down…"

    if [[ -n "$BACKEND_PID" ]] && kill -0 "$BACKEND_PID" 2>/dev/null; then
        log "Stopping Spring Boot backend (PID $BACKEND_PID)…"
        kill -TERM "$BACKEND_PID" 2>/dev/null || true
        wait "$BACKEND_PID" 2>/dev/null || true
    fi

    if [[ -n "$UVICORN_PID" ]] && kill -0 "$UVICORN_PID" 2>/dev/null; then
        log "Stopping Python Core (PID $UVICORN_PID)…"
        kill -TERM "$UVICORN_PID" 2>/dev/null || true
        wait "$UVICORN_PID" 2>/dev/null || true
    fi

    if [[ "$STOP_DB_ON_EXIT" == "true" ]]; then
        log "Stopping MySQL container…"
        docker compose -f embedded/docker-compose.yml down || true
    fi

    log "Shutdown complete (exit $exit_code)."
    exit "$exit_code"
}

trap cleanup SIGTERM SIGINT EXIT

# ── 1. MySQL container ──────────────────────────────────────────────────────
log "Starting MySQL container…"
if docker ps --format '{{.Names}}' | grep -q '^santana-local-db$'; then
    log "MySQL container already running — skipping."
else
    docker compose -f embedded/docker-compose.yml up -d
    log "MySQL container started."
fi

log "Waiting for MySQL to accept connections (timeout: ${DB_WAIT_TIMEOUT}s)…"
elapsed=0
until docker exec santana-local-db mysqladmin ping -h localhost -u root -p"$DB_PASSWORD" --silent 2>/dev/null; do
    if (( elapsed >= DB_WAIT_TIMEOUT )); then
        die "MySQL did not become ready within ${DB_WAIT_TIMEOUT}s."
    fi
    sleep 2
    elapsed=$((elapsed + 2))
done
log "MySQL is ready (${elapsed}s)."

# ── 2. Python Core (uvicorn) ────────────────────────────────────────────────
if port_in_use "$CORE_PORT"; then
    warn "Port $CORE_PORT already in use — assuming Python Core is running."
else
    VENV_DIR="embedded/.venv"
    if [[ ! -d "$VENV_DIR" ]]; then
        die "Python venv not found at $VENV_DIR. Run:  cd embedded && python3 -m venv .venv && source .venv/bin/activate && pip install -r core/requirements.txt"
    fi

    # shellcheck disable=SC1091
    source "$VENV_DIR/bin/activate"
    log "Activated venv at $VENV_DIR."

    log "Starting Python Core on port $CORE_PORT…"
    PYTHONPATH="${PYTHONPATH:-.}" AUDIO_DEVICE_INDEX="$AUDIO_DEVICE_INDEX" SERVO_GPIO_PIN="$SERVO_GPIO_PIN" \
        uvicorn embedded.core.api:app --host 0.0.0.0 --port "$CORE_PORT" &
    UVICORN_PID=$!
    log "Python Core started (PID $UVICORN_PID)."
fi

log "Waiting for Python Core health check (timeout: ${CORE_WAIT_TIMEOUT}s)…"
elapsed=0
until curl -sf "http://localhost:${CORE_PORT}/status" > /dev/null 2>&1; do
    if (( elapsed >= CORE_WAIT_TIMEOUT )); then
        die "Python Core did not become healthy within ${CORE_WAIT_TIMEOUT}s."
    fi
    if [[ -n "$UVICORN_PID" ]] && ! kill -0 "$UVICORN_PID" 2>/dev/null; then
        die "Python Core process exited unexpectedly."
    fi
    sleep 1
    elapsed=$((elapsed + 1))
done
log "Python Core is healthy (${elapsed}s)."

# ── 3. Spring Boot backend ──────────────────────────────────────────────────
if port_in_use "$BACKEND_PORT"; then
    warn "Port $BACKEND_PORT already in use — assuming backend is running."
    log "Nothing new to start. Waiting for existing services…"
    wait 2>/dev/null || true
else
    if [[ ! -f "$BACKEND_JAR" ]]; then
        die "Backend JAR not found at $BACKEND_JAR. Build it first:  cd embedded/backend && ./gradlew bootJar"
    fi

    JVM_ARGS="$BACKEND_JVM_OPTS"
    if [[ -f "$APPCDS_ARCHIVE" ]]; then
        JVM_ARGS="$JVM_ARGS -XX:SharedArchiveFile=$APPCDS_ARCHIVE"
        log "Using AppCDS archive: $APPCDS_ARCHIVE"
    fi

    log "Starting Spring Boot backend…"
    # word-splitting on JVM_ARGS is intentional
    # shellcheck disable=SC2086
    java $JVM_ARGS -jar "$BACKEND_JAR" &
    BACKEND_PID=$!
    log "Spring Boot backend started (PID $BACKEND_PID)."

    wait "$BACKEND_PID" || true
    BACKEND_PID=""
    log "Spring Boot backend exited."
fi
