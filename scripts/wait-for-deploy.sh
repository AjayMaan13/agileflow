#!/usr/bin/env bash
# Waits until the app at <url> is running a build made after <since> and reports healthy.
# Usage: scripts/wait-for-deploy.sh <url> <since-epoch-seconds> [timeout-seconds]
set -euo pipefail

url="${1:?usage: wait-for-deploy.sh <url> <since-epoch-seconds> [timeout-seconds]}"
since="${2:?usage: wait-for-deploy.sh <url> <since-epoch-seconds> [timeout-seconds]}"
timeout="${3:-1200}"
url="${url%/}"
deadline=$(( $(date +%s) + timeout ))

while [ "$(date +%s)" -lt "$deadline" ]; do
  built="$(curl -fsS -m 30 "$url/actuator/info" 2>/dev/null | sed -n 's/.*"time":"\([^"]*\)".*/\1/p' || true)"
  if [ -n "$built" ]; then
    built_epoch="$(date -u -d "$built" +%s 2>/dev/null || date -u -j -f '%Y-%m-%dT%H:%M:%SZ' "$built" +%s)"
    if [ "$built_epoch" -ge "$since" ] \
      && curl -fsS -m 30 "$url/actuator/health" 2>/dev/null | grep -q '"status":"UP"'; then
      echo "Live: build from $built is healthy, $(( $(date +%s) - since )) seconds after the deploy started."
      exit 0
    fi
  fi
  sleep 15
done

echo "Gave up after $timeout seconds: the new version never became healthy at $url" >&2
exit 1
