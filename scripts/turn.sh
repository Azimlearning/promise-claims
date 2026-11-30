#!/usr/bin/env bash
# Runs one heavy command at a time across all worktrees: scripts/turn.sh mvn -pl insights test
# mkdir is atomic, so only one caller can hold the lock.
set -u
lock="${TMPDIR:-/tmp}/promise-build-turn"
waited=0
until mkdir "$lock" 2>/dev/null; do
  sleep 3; waited=$((waited + 3))
  if [ "$waited" -ge 1500 ]; then
    echo "turn.sh: waited 25 minutes for $lock (held by: $(cat "$lock/owner" 2>/dev/null)). Remove it if that process is gone." >&2
    exit 75
  fi
done
echo "pid $$: $*" > "$lock/owner"
trap 'rm -f "$lock/owner"; rmdir "$lock"' EXIT
trap 'exit 130' INT TERM
"$@"
