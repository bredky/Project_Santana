#!/usr/bin/env bash
set -euo pipefail

# ── Resolve paths ───────────────────────────────────────────────────────────
DEPLOY_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

# ── Source env file ─────────────────────────────────────────────────────────
ENV_FILE="${SANTANA_ENV_FILE:-${DEPLOY_DIR}/santana.env}"
if [[ -f "$ENV_FILE" ]]; then
    set -a; source "$ENV_FILE"; set +a
fi

# ── Configuration (all overridable via santana.env) ─────────────────────────
SSH_HOST="${SSH_HOST:-cs506x11.cs.wisc.edu}"
SSH_USER="${SSH_USER:-mtyagi}"
SSH_PASSWORD="${SSH_PASSWORD:?SSH_PASSWORD must be set in deploy/santana.env}"
SSH_TUNNEL_PORT="${SSH_TUNNEL_PORT:-18080}"
REMOTE_PORT="${REMOTE_PORT:-8080}"
BACKEND_PORT="${BACKEND_PORT:-8081}"

log()  { echo "[register-ip] $*"; }
die()  { echo "[register-ip] FATAL: $*" >&2; exit 1; }

# ── Prerequisites ───────────────────────────────────────────────────────────
command -v expect &>/dev/null || die "'expect' not installed. Run: sudo apt install expect"
command -v ssh    &>/dev/null || die "'ssh' not installed."
command -v curl   &>/dev/null || die "'curl' not installed."

# ── Determine local IP ─────────────────────────────────────────────────────
LOCAL_IP=$(hostname -I | awk '{print $1}')
LOCAL_HOSTNAME=$(hostname)
log "Local IP: ${LOCAL_IP}  Hostname: ${LOCAL_HOSTNAME}"

# ── Open SSH tunnel with password + Duo handling ───────────────────────────
tunnel_already_open=false
if ss -tln 2>/dev/null | grep -q ":${SSH_TUNNEL_PORT} " || \
   netstat -tln 2>/dev/null | grep -q ":${SSH_TUNNEL_PORT} "; then
    log "Port ${SSH_TUNNEL_PORT} already bound — assuming tunnel is already open."
    tunnel_already_open=true
fi

if [[ "$tunnel_already_open" == "false" ]]; then
    log "Opening SSH tunnel to ${SSH_USER}@${SSH_HOST}"
    log "  local :${SSH_TUNNEL_PORT} → remote :${REMOTE_PORT}"
    log "A Duo push will be sent — approve it on your phone."

    export SSH_HOST SSH_USER SSH_PASSWORD SSH_TUNNEL_PORT REMOTE_PORT

    expect <<'EXPECT_EOF'
set timeout 300
set pw_attempts 0

spawn ssh -o StrictHostKeyChecking=accept-new -f -N \
    -L $env(SSH_TUNNEL_PORT):localhost:$env(REMOTE_PORT) \
    $env(SSH_USER)@$env(SSH_HOST)

expect {
    "assword:" {
        incr pw_attempts
        if {$pw_attempts > 1} {
            puts "\[register-ip] FATAL: password rejected by server."
            exit 1
        }
        send -- "$env(SSH_PASSWORD)\r"
        exp_continue
    }
    -re {Passcode or option.*:} {
        send -- "1\r"
        exp_continue
    }
    timeout {
        puts "\[register-ip] FATAL: SSH auth timed out (300 s)."
        exit 1
    }
    eof {}
}

set wait_result [wait]
exit [lindex $wait_result 3]
EXPECT_EOF

    if [[ $? -ne 0 ]]; then
        die "SSH tunnel failed to establish."
    fi
    log "SSH tunnel established."
fi

# ── Wait for the forwarded port to become reachable ─────────────────────────
sleep 2

# ── POST the IP to the remote backend through the tunnel ───────────────────
log "Registering IP with remote backend at localhost:${SSH_TUNNEL_PORT}…"

HTTP_CODE=$(curl -s -o /dev/null -w "%{http_code}" --max-time 15 \
    -X POST "http://localhost:${SSH_TUNNEL_PORT}/api/device/register" \
    -H "Content-Type: application/json" \
    -d "{\"hostname\":\"${LOCAL_HOSTNAME}\",\"ip\":\"${LOCAL_IP}\",\"port\":${BACKEND_PORT}}")

if [[ "$HTTP_CODE" =~ ^2 ]]; then
    log "Registered successfully (HTTP ${HTTP_CODE})."
else
    log "WARNING: registration returned HTTP ${HTTP_CODE}."
fi

# ── Tear down the tunnel ───────────────────────────────────────────────────
log "Closing SSH tunnel…"
pkill -f "ssh.*-L ${SSH_TUNNEL_PORT}:localhost:${REMOTE_PORT}.*${SSH_HOST}" 2>/dev/null || true
log "Done."
