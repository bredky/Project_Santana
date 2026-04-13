#!/usr/bin/env bash
set -euo pipefail

VPN_PORTAL="${VPN_PORTAL:-uwmadison.vpn.wisc.edu}"
VPN_TIMEOUT="${VPN_TIMEOUT:-60}"

log()  { echo "[vpn] $*"; }
warn() { echo "[vpn] WARNING: $*" >&2; }
die()  { echo "[vpn] FATAL: $*" >&2; exit 1; }

cleanup() {
    log "Disconnecting VPN…"
    globalprotect disconnect 2>/dev/null || true
    log "VPN disconnected."
}

trap cleanup SIGTERM SIGINT

if ! command -v globalprotect &>/dev/null; then
    die "globalprotect CLI not found. Install GlobalProtect first."
fi

status="$(globalprotect show --status 2>/dev/null | grep -oE 'Connected|Disconnected' || echo 'Unknown')"

if [[ "$status" == "Connected" ]]; then
    log "VPN already connected — skipping connect."
else
    log "Connecting to $VPN_PORTAL…"
    globalprotect connect --portal "$VPN_PORTAL" 2>&1 || {
        warn "VPN connect command failed — credentials may have expired."
        warn "Run manually: globalprotect connect --portal $VPN_PORTAL"
        exit 1
    }

    log "Waiting for VPN tunnel (timeout: ${VPN_TIMEOUT}s)…"
    elapsed=0
    while true; do
        status="$(globalprotect show --status 2>/dev/null | grep -oE 'Connected|Disconnected' || echo 'Unknown')"
        if [[ "$status" == "Connected" ]]; then
            break
        fi
        if (( elapsed >= VPN_TIMEOUT )); then
            die "VPN did not connect within ${VPN_TIMEOUT}s."
        fi
        sleep 2
        elapsed=$((elapsed + 2))
    done
    log "VPN connected (${elapsed}s)."
fi

log "VPN tunnel active. Holding open…"
sleep infinity &
wait $!
