#!/usr/bin/env bash
# Fetches the Pi's registered IP from the remote backend on cs506x11
# via an SSH tunnel. Run from any client machine with SSH access to the VM.
#
# Usage:  ./get-pi-ip.sh [hostname]
#   hostname defaults to "santana"

set -euo pipefail

VM_USER="mtyagi"
VM_HOST="cs506x11.cs.wisc.edu"
REMOTE_PORT=8080
LOCAL_PORT=18080
DEVICE="${1:-santana}"

TUNNEL_PID=""
cleanup() { [[ -n "$TUNNEL_PID" ]] && kill "$TUNNEL_PID" 2>/dev/null || true; }
trap cleanup EXIT

ssh -N -L "${LOCAL_PORT}:localhost:${REMOTE_PORT}" "${VM_USER}@${VM_HOST}" &
TUNNEL_PID=$!

sleep 1

RESPONSE=$(curl -sf "http://localhost:${LOCAL_PORT}/api/device/ip?hostname=${DEVICE}")
if [ -z "$RESPONSE" ]; then
  echo "Error: no device registered with hostname '${DEVICE}'" >&2
  exit 1
fi

IP=$(echo "$RESPONSE" | grep -o '"ip":"[^"]*"' | cut -d'"' -f4)
PORT=$(echo "$RESPONSE" | grep -o '"port":[0-9]*' | cut -d':' -f2)

echo "${IP}:${PORT}"
