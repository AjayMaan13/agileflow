#!/usr/bin/env bash
# Waits until the app at <url> is a process started after <since> and reports healthy.
# A redeploy of an identical image still starts a new process, so this works for any commit.
# Usage: scripts/wait-for-deploy.sh <url> <since-epoch-seconds> [timeout-seconds]
set -euo pipefail

url="${1:?usage: wait-for-deploy.sh <url> <since-epoch-seconds> [timeout-seconds]}"
since="${2:?usage: wait-for-deploy.sh <url> <since-epoch-seconds> [timeout-seconds]}"
timeout="${3:-1200}"
url="${url%/}"
deadline=$(( $(date +%s) + timeout ))

while [ "$(date +%s)" -lt "$deadline" ]; do
  started="$(curl -fsS -m 30 "$url/actuator/info" 2>/dev/null | sed -n 's/.*"started":"\([^"]*\)".*/\1/p' || true)"
  if [ -n "$started" ]; then
    started_epoch="$(date -u -d "$started" +%s 2>/dev/null || date -u -j -f '%Y-%m-%dT%H:%M:%SZ' "$started" +%s)"
    if [ "$started_epoch" -ge "$since" ] \
      && curl -fsS -m 30 "$url/actuator/health" 2>/dev/null | grep -q '"status":"UP"'; then
      echo "Live: the new version started at $started and is healthy, $(( $(date +%s) - since )) seconds after the deploy began."
      exit 0
    fi
  fi
  sleep 15
done

echo "Gave up after $timeout seconds: the new version never became healthy at $url" >&2
exit 1
