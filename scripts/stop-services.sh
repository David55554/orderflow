#!/usr/bin/env bash
# Stops the services started by start-services.sh and waits until they have exited.
cd "$(dirname "$0")/.."
for f in logs/*.pid; do
  [ -f "$f" ] || continue
  pid=$(cat "$f")
  if kill "$pid" 2>/dev/null; then
    for _ in $(seq 1 30); do kill -0 "$pid" 2>/dev/null || break; sleep 1; done
    echo "stopped $(basename "$f" .pid)"
  fi
  rm -f "$f"
done
