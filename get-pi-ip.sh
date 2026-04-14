#!/usr/bin/env bash
# Fetches the Pi's registered IP from the remote backend on cs506x11
# via an SSH tunnel. Run from any client machine with SSH access to the VM.
#
# Usage:  ./get-pi-ip.sh [hostname]
#   hostname defaults to "santana-pi"

set -euo pipefail

VM_USER="mtyagi"
VM_HOST="cs506x11.cs.wisc.edu"
REMOTE_PORT=8080
LOCAL_PORT=18080
DEVICE="${1:-santana-pi}"

cleanup() { kill "$TUNNEL_PID" 2>/dev/null || true; }
trap cleanup EXIT

ssh -f -N -L "${LOCAL_PORT}:localhost:${REMOTE_PORT}" "${VM_USER}@${VM_HOST}"
TUNNEL_PID=$!

sleep 1

RESPONSE=$(curl -sf "http://localhost:${LOCAL_PORT}/api/device/ip?hostname=${DEVICE}")
if [ -z "$RESPONSE" ]; then
  echo "Error: no device registered with hostname '${DEVICE}'" >&2
  exit 1
fi

IP=$(echo "$RESPONSE" | python3 -c "import sys,json; print(json.load(sys.stdin)['ip'])")
PORT=$(echo "$RESPONSE" | python3 -c "import sys,json; print(json.load(sys.stdin)['port'])")

echo "${IP}:${PORT}"
