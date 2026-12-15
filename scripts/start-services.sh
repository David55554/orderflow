#!/usr/bin/env bash
# Builds and starts all four services in the background. Logs go to logs/<service>.log.
# Start Kafka and Postgres first:  docker compose up -d
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p logs
for port in 8081 8082 8083 8084; do
  if lsof -nP -iTCP:$port -sTCP:LISTEN > /dev/null 2>&1; then
    echo "Port $port is already in use. Run scripts/stop-services.sh first."; exit 1
  fi
done
for svc in order inventory payment notification; do
  echo "Building $svc-service..."
  (cd "$svc-service" && ./mvnw -q -DskipTests package)
done
for svc in order inventory payment notification; do
  nohup java -jar "$svc-service/target/$svc-service-0.0.1-SNAPSHOT.jar" > "logs/$svc-service.log" 2>&1 &
  echo $! > "logs/$svc-service.pid"
done
echo "Waiting for the services to come up..."
for port in 8081 8082 8083 8084; do
  for _ in $(seq 1 60); do
    curl -sf "http://localhost:$port/actuator/health" > /dev/null && break
    sleep 1
  done
  curl -sf "http://localhost:$port/actuator/health" > /dev/null && echo "  :$port up" || { echo "  :$port did not start, see logs/"; exit 1; }
done
