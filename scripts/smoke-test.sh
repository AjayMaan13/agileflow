#!/usr/bin/env bash
# Starts the image with a throwaway PostgreSQL and checks that it really works.
# Usage: scripts/smoke-test.sh <image>
set -euo pipefail

image="${1:?usage: scripts/smoke-test.sh <image>}"
name="agileflow-smoke-$$"

cleanup() {
  status=$?
  if [ "$status" -ne 0 ]; then
    echo "--- app logs ---"
    docker logs "$name-app" 2>&1 | tail -40 || true
  fi
  docker rm -f "$name-app" "$name-db" >/dev/null 2>&1 || true
  docker network rm "$name" >/dev/null 2>&1 || true
}
trap cleanup EXIT

fail() { echo "FAIL: $*" >&2; exit 1; }
pass() { echo "ok:   $*"; }

docker network create "$name" >/dev/null
docker run -d --name "$name-db" --network "$name" \
  -e POSTGRES_DB=agileflow -e POSTGRES_USER=agileflow -e POSTGRES_PASSWORD=smoke \
  postgres:17-alpine >/dev/null
for _ in $(seq 1 30); do
  docker exec "$name-db" pg_isready -U agileflow -d agileflow >/dev/null 2>&1 && break
  sleep 1
done

# 512 MB is the smallest size most hosts offer, so test with that.
docker run -d --name "$name-app" --network "$name" --memory=512m -p 127.0.0.1::8080 \
  -e DB_HOST="$name-db" -e DB_PASSWORD=smoke "$image" >/dev/null
port="$(docker port "$name-app" 8080/tcp | head -1 | sed 's/.*://')"
base="http://127.0.0.1:$port"

for _ in $(seq 1 60); do
  curl -fsS "$base/actuator/health" 2>/dev/null | grep -q '"status":"UP"' && break
  sleep 2
done
curl -fsS "$base/actuator/health" | grep -q '"status":"UP"' || fail "health check never reported UP"
pass "health is UP (database connected)"

curl -fsS "$base/actuator/health/liveness" | grep -q '"status":"UP"' || fail "liveness is not UP"
pass "liveness probe"

info="$(curl -fsS "$base/actuator/info")"
started="$(echo "$info" | sed -n 's/.*"started":"\([^"]*\)".*/\1/p')"
built="$(echo "$info" | sed -n 's/.*"time":"\([^"]*\)".*/\1/p')"
[ -n "$started" ] || fail "/actuator/info has no start time"
[ -n "$built" ] || fail "/actuator/info has no build time"
pass "start time and build time are published ($started, built $built)"

curl -fsS "$base/" | grep -q '<app-root' || fail "the web app is not served at /"
pass "web app served at /"

curl -fsS "$base/boards/1" | grep -q '<app-root' || fail "page routes do not fall back to the web app"
pass "page routes fall back to the web app"

code="$(curl -s -o /dev/null -w '%{http_code}' "$base/api/boards")"
[ "$code" = "401" ] || fail "/api/boards answered $code without a token, expected 401"
pass "the API refuses requests without a token"

code="$(curl -s -o /dev/null -w '%{http_code}' "$base/actuator/env")"
[ "$code" = "404" ] || fail "/actuator/env answered $code, expected it to be hidden"
pass "other actuator endpoints are hidden"

email="smoke-$RANDOM@example.com"
token="$(curl -fsS -X POST "$base/api/auth/register" -H 'Content-Type: application/json' \
  -d "{\"email\":\"$email\",\"name\":\"Smoke\",\"password\":\"smoke-password-1\"}" \
  | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')"
[ -n "$token" ] || fail "registration returned no token"
code="$(curl -s -o /dev/null -w '%{http_code}' -X POST "$base/api/boards" \
  -H "Authorization: Bearer $token" -H 'Content-Type: application/json' -d '{"name":"Smoke test"}')"
[ "$code" = "201" ] || fail "creating a board answered $code, expected 201"
pass "register, sign in and create a board against the real database"

memory="$(docker stats --no-stream --format '{{.MemUsage}}' "$name-app")"
pass "memory use after the checks: $memory"
echo "All smoke tests passed."
