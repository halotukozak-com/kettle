#!/usr/bin/env bash
#
# blanket-gate.sh -- runs the milestone-end blanket gate as one `./gradlew check --rerun-tasks` per
# Scala leg, both legs concurrently, each in its own ephemeral git worktree with its own
# GRADLE_USER_HOME. HAND-RUN ONLY: this is not a Gradle task and is not wired into CI (both were
# considered and rejected -- see 44-CONTEXT.md's own "Orchestration / automation level" decision).
# Invoke it directly: ./scripts/blanket-gate.sh
#
# What it replaces: today's gate is 8 literal `./gradlew` commands per leg, run strictly
# sequentially, copy-pasted out of a plan document by hand (16 commands total across both legs).
# The module task names below are copied verbatim from that ritual; the Scala version is shown as a
# placeholder because this script (by design, see the pre-flight checks) never hardcodes a version
# literal -- it reads both from gradle.properties at runtime.
#   ./gradlew :kettle-model:test --rerun-tasks -PscalaTestVersion=<leg-version>
#   ./gradlew :kettle-metadata-frontend:check --rerun-tasks -PscalaTestVersion=<leg-version>
#   ./gradlew :kettle-mapper:test --rerun-tasks -PscalaTestVersion=<leg-version>
#   ./gradlew :kettle-tasty-emitter:test --rerun-tasks -PscalaTestVersion=<leg-version>
#   ./gradlew :kettle-compiler-plugin:test --rerun-tasks -PscalaTestVersion=<leg-version>
#   ./gradlew :kettle-consumer:check --rerun-tasks -PscalaTestVersion=<leg-version>
#   ./gradlew :kettle-testkit:test --rerun-tasks -PscalaTestVersion=<leg-version>
#   ./gradlew check --rerun-tasks -PscalaTestVersion=<leg-version>
# ...run once per leg (lts, latest) = 16 commands total. `evidence/44-01-check-coverage-diff.txt`
# is the real, measured proof that a single root `check` per leg is a strict superset of all eight
# (0 tasks missing, task graph byte-identical across both legs) -- this script runs exactly that one
# command per leg instead.
#
# Evidence-dir regeneration hazard: every `:kettle-testkit:test` run rewrites historical
# `.planning/phases/*/evidence/*.txt` files via Gradle properties wired to
# `rootProject.layout.projectDirectory` (first logged Phase 37-03; it fired repeatedly during the
# most recent hand-run blanket gate and had to be manually reverted with git each time). Because
# every leg here builds inside its own ephemeral worktree, those rewrites land in a throwaway
# checkout and never reach the main one. This script performs NO manual revert of the main repo's
# working tree, by design -- ephemeral worktrees retire the whole class of cleanup discipline.
#
# Deliberate divergence from CI: .github/workflows/ci.yml runs the two Scala legs as a
# `fail-fast: false` matrix (both legs always run to completion, even if one fails). This script
# does the opposite: a leg that fails cancels the other leg early. That is intentional for a local,
# fast-turnaround tool -- optimizing for quick feedback over a complete two-leg picture on a failing
# run -- not an inconsistency with CI to reconcile.
#
# Environment variables (all optional):
#   KETTLE_GATE_TASKS           default "check"        Gradle task(s) for both legs
#   KETTLE_GATE_TASKS_LTS       default $KETTLE_GATE_TASKS   per-leg task override, lts leg
#   KETTLE_GATE_TASKS_LATEST    default $KETTLE_GATE_TASKS   per-leg task override, latest leg
#   KETTLE_GATE_GRADLE_ARGS     default "--rerun-tasks" extra Gradle args appended to both legs
#   KETTLE_GATE_MAX_WORKERS     default ncpu/2 (>=1)    --max-workers per leg
#   KETTLE_GATE_KEEP_WORKTREES  default "0"             "1" keeps BOTH worktrees regardless of verdict
#   KETTLE_GATE_ALLOW_DIRTY     default "0"             "1" skips the clean-working-tree pre-flight refusal
#   KETTLE_GATE_PURGE_HOMES     default "0"             "1" deletes both gradle-home-* dirs before starting
#   KETTLE_GATE_POLL_SECONDS    default "5"             poll interval of the supervise loop
#
# .gate-worktrees/gradle-home-lts and .gate-worktrees/gradle-home-latest are PERSISTED across runs
# on purpose: a fresh GRADLE_USER_HOME re-downloads the Gradle distribution and the whole dependency
# cache (roughly 2 GB each after a full gate). Set KETTLE_GATE_PURGE_HOMES=1 to wipe them and start
# from a cold cache.

set -uo pipefail
# Deliberately NOT `-e`: this script manages leg failures itself, and `-e` would abort before the
# summary block ever prints. `-m` puts each backgrounded leg in its own process group, so the whole
# group (Gradle client + any children) can be signalled at once via `kill -TERM -"$pid"` -- killing
# only the client process is not enough, the Gradle daemon deliberately detaches from it.
set -m

# --- configuration -----------------------------------------------------------------------------
# `${VAR+set}` (not `${VAR:-default}`) so an explicitly-empty override (e.g.
# KETTLE_GATE_GRADLE_ARGS="" to drop --rerun-tasks for a cheap smoke run) is honoured -- `:-`
# cannot distinguish "unset" from "set to empty string" and would silently replace it with the
# default.

if [ -z "${KETTLE_GATE_TASKS+set}" ]; then KETTLE_GATE_TASKS="check"; fi
if [ -z "${KETTLE_GATE_TASKS_LTS+set}" ]; then KETTLE_GATE_TASKS_LTS="$KETTLE_GATE_TASKS"; fi
if [ -z "${KETTLE_GATE_TASKS_LATEST+set}" ]; then KETTLE_GATE_TASKS_LATEST="$KETTLE_GATE_TASKS"; fi
if [ -z "${KETTLE_GATE_GRADLE_ARGS+set}" ]; then KETTLE_GATE_GRADLE_ARGS="--rerun-tasks"; fi
if [ -z "${KETTLE_GATE_KEEP_WORKTREES+set}" ]; then KETTLE_GATE_KEEP_WORKTREES="0"; fi
if [ -z "${KETTLE_GATE_ALLOW_DIRTY+set}" ]; then KETTLE_GATE_ALLOW_DIRTY="0"; fi
if [ -z "${KETTLE_GATE_PURGE_HOMES+set}" ]; then KETTLE_GATE_PURGE_HOMES="0"; fi
if [ -z "${KETTLE_GATE_POLL_SECONDS+set}" ]; then KETTLE_GATE_POLL_SECONDS="5"; fi

# getconf _NPROCESSORS_ONLN works on both macOS and Linux; `nproc` does not exist on macOS.
NCPU="$(getconf _NPROCESSORS_ONLN 2>/dev/null || echo 2)"
DEFAULT_MAX_WORKERS=$((NCPU / 2))
if [ "$DEFAULT_MAX_WORKERS" -lt 1 ]; then
  DEFAULT_MAX_WORKERS=1
fi
if [ -z "${KETTLE_GATE_MAX_WORKERS+set}" ]; then KETTLE_GATE_MAX_WORKERS="$DEFAULT_MAX_WORKERS"; fi

# --- pre-flight ----------------------------------------------------------------------------------

if ! REPO_ROOT="$(git rev-parse --show-toplevel 2>/dev/null)"; then
  echo "blanket-gate.sh: not inside a git repository" >&2
  exit 1
fi

GATE_ROOT="$REPO_ROOT/.gate-worktrees"
case "$PWD/" in
  "$GATE_ROOT"/*)
    echo "blanket-gate.sh: refusing to run from inside $GATE_ROOT (a gate-managed worktree) -- cd back to $REPO_ROOT and re-run" >&2
    exit 1
    ;;
esac

GRADLE_PROPERTIES="$REPO_ROOT/gradle.properties"
if [ ! -f "$GRADLE_PROPERTIES" ]; then
  echo "blanket-gate.sh: gradle.properties not found at $REPO_ROOT" >&2
  exit 2
fi
LTS_VERSION="$(grep -E '^kettleScalaLtsVersion=' "$GRADLE_PROPERTIES" | cut -d= -f2)"
LATEST_VERSION="$(grep -E '^kettleScalaLatestVersion=' "$GRADLE_PROPERTIES" | cut -d= -f2)"
if [ -z "$LTS_VERSION" ] || [ -z "$LATEST_VERSION" ]; then
  echo "kettleScalaLtsVersion / kettleScalaLatestVersion missing from gradle.properties" >&2
  exit 2
fi

if [ "$KETTLE_GATE_ALLOW_DIRTY" != "1" ]; then
  DIRTY="$(git status --porcelain)"
  if [ -n "$DIRTY" ]; then
    echo "blanket-gate.sh: working tree is not clean:" >&2
    echo "$DIRTY" >&2
    echo "worktrees are created from HEAD, so uncommitted changes would be silently NOT tested; commit/stash first or re-run with KETTLE_GATE_ALLOW_DIRTY=1" >&2
    exit 3
  fi
fi

cd "$REPO_ROOT" || exit 1
HEAD_SHA="$(git rev-parse HEAD)"

WT_DIR_LTS="$GATE_ROOT/lts"
WT_DIR_LATEST="$GATE_ROOT/latest"
GUH_LTS="$GATE_ROOT/gradle-home-lts"
GUH_LATEST="$GATE_ROOT/gradle-home-latest"
LOG_DIR="$GATE_ROOT/logs"

mkdir -p "$LOG_DIR"
if [ "$KETTLE_GATE_PURGE_HOMES" = "1" ]; then
  rm -rf "$GUH_LTS" "$GUH_LATEST"
fi
# Clear any leftover per-run state so a stale .status from a previous run can't be mistaken for
# this run's completion signal by the supervise loop below.
rm -f "$LOG_DIR/lts.start" "$LOG_DIR/lts.end" "$LOG_DIR/lts.status" "$LOG_DIR/lts.log"
rm -f "$LOG_DIR/latest.start" "$LOG_DIR/latest.end" "$LOG_DIR/latest.status" "$LOG_DIR/latest.log"

GATE_START_ISO="$(date -u +%Y-%m-%dT%H:%M:%SZ)"
echo "blanket-gate.sh starting"
echo "  repo root       : $REPO_ROOT"
echo "  HEAD sha        : $HEAD_SHA"
echo "  leg lts         : scala=$LTS_VERSION tasks=$KETTLE_GATE_TASKS_LTS"
echo "  leg latest      : scala=$LATEST_VERSION tasks=$KETTLE_GATE_TASKS_LATEST"
echo "  gradle args     : $KETTLE_GATE_GRADLE_ARGS"
echo "  max workers/leg : $KETTLE_GATE_MAX_WORKERS"
echo "  start (UTC)     : $GATE_START_ISO"

# --- functions -------------------------------------------------------------------------------

# Idempotent against a worktree a previous failing run deliberately kept for inspection.
setup_worktree() {
  wt_dir="$1"
  guh="$2"
  git worktree remove --force "$wt_dir" 2>/dev/null || true
  rm -rf "$wt_dir"
  # Must run AFTER the rm -rf above, so a stale registration left by a manually-deleted directory
  # is cleaned before `worktree add` re-creates the path.
  git worktree prune
  git worktree add --detach "$wt_dir" "$HEAD_SHA"
  mkdir -p "$guh"
}

# Runs one leg to completion (or until killed). Meant to be backgrounded by the caller.
run_leg() {
  leg="$1"
  wt_dir="$2"
  guh="$3"
  scala_version="$4"
  tasks="$5"

  {
    date +%s
    date -u +%Y-%m-%dT%H:%M:%SZ
  } > "$LOG_DIR/$leg.start"

  (
    cd "$wt_dir" || exit 1
    # $tasks and $KETTLE_GATE_GRADLE_ARGS are intentionally unquoted so a multi-token override
    # splits into separate Gradle arguments.
    # shellcheck disable=SC2086
    GRADLE_USER_HOME="$guh" ./gradlew $tasks $KETTLE_GATE_GRADLE_ARGS \
      -PscalaTestVersion="$scala_version" --max-workers="$KETTLE_GATE_MAX_WORKERS"
  ) > "$LOG_DIR/$leg.log" 2>&1
  exit_code=$?

  {
    date +%s
    date -u +%Y-%m-%dT%H:%M:%SZ
  } > "$LOG_DIR/$leg.end"

  # Written LAST -- the supervise loop uses this file's existence as the completion signal.
  echo "$exit_code" > "$LOG_DIR/$leg.status"
}

# Cancels a still-running leg because the OTHER leg already failed. `kill -TERM -"$pid"` targets
# the whole process group (negative PID), not just the gradlew client, which is required because
# the Gradle daemon deliberately detaches from its launching client's process group.
cancel_leg() {
  leg="$1"
  pid="$2"
  wt_dir="$3"
  guh="$4"
  failing_leg="$5"

  echo "[blanket-gate] CANCELLED: the $failing_leg leg failed first; this leg was cancelled early by scripts/blanket-gate.sh (deliberate divergence from CI's fail-fast:false)." >> "$LOG_DIR/$leg.log"

  kill -TERM -"$pid" 2>/dev/null || true
  # Stops only this leg's daemons -- GRADLE_USER_HOME isolation means `--stop` here cannot touch
  # the other (surviving/failed) leg's daemons.
  (cd "$wt_dir" && GRADLE_USER_HOME="$guh" ./gradlew --stop >/dev/null 2>&1) || true
  sleep 10
  if kill -0 -"$pid" 2>/dev/null; then
    kill -KILL -"$pid" 2>/dev/null || true
  fi

  # run_leg never reached its own .end write once killed; record cancellation completion time so
  # duration/wall-clock arithmetic below still has an end timestamp for this leg.
  if [ ! -f "$LOG_DIR/$leg.end" ]; then
    {
      date +%s
      date -u +%Y-%m-%dT%H:%M:%SZ
    } > "$LOG_DIR/$leg.end"
  fi
}

read_line() {
  sed -n "${2}p" "$1" 2>/dev/null
}

format_duration() {
  secs="$1"
  case "$secs" in
    ''|*[!0-9]*) secs=0 ;;
  esac
  printf '%02d:%02d:%02d' $((secs / 3600)) $(((secs % 3600) / 60)) $((secs % 60))
}

# --- worktree setup + launch ---------------------------------------------------------------------

setup_worktree "$WT_DIR_LTS" "$GUH_LTS"
setup_worktree "$WT_DIR_LATEST" "$GUH_LATEST"

run_leg lts "$WT_DIR_LTS" "$GUH_LTS" "$LTS_VERSION" "$KETTLE_GATE_TASKS_LTS" &
PID_LTS=$!
run_leg latest "$WT_DIR_LATEST" "$GUH_LATEST" "$LATEST_VERSION" "$KETTLE_GATE_TASKS_LATEST" &
PID_LATEST=$!

# --- supervise loop (bash 3.2 has no single-job wait-for-any builtin, so poll instead) ------------

CANCELLED_LTS=0
CANCELLED_LATEST=0

while :; do
  lts_done=0
  latest_done=0
  [ -f "$LOG_DIR/lts.status" ] && lts_done=1
  [ -f "$LOG_DIR/latest.status" ] && latest_done=1

  if [ "$lts_done" = "1" ] && [ "$latest_done" = "1" ]; then
    break
  fi

  if [ "$lts_done" = "1" ] && [ "$latest_done" = "0" ]; then
    lts_status="$(cat "$LOG_DIR/lts.status")"
    if [ "$lts_status" != "0" ]; then
      CANCELLED_LATEST=1
      cancel_leg latest "$PID_LATEST" "$WT_DIR_LATEST" "$GUH_LATEST" lts
      break
    fi
  elif [ "$latest_done" = "1" ] && [ "$lts_done" = "0" ]; then
    latest_status="$(cat "$LOG_DIR/latest.status")"
    if [ "$latest_status" != "0" ]; then
      CANCELLED_LTS=1
      cancel_leg lts "$PID_LTS" "$WT_DIR_LTS" "$GUH_LTS" latest
      break
    fi
  fi

  sleep "$KETTLE_GATE_POLL_SECONDS"
done

# No orphaned job left behind, whichever path above was taken.
wait "$PID_LTS" 2>/dev/null || true
wait "$PID_LATEST" 2>/dev/null || true

# --- verdicts --------------------------------------------------------------------------------

if [ "$CANCELLED_LTS" = "1" ]; then
  VERDICT_LTS="CANCELLED"
elif [ "$(cat "$LOG_DIR/lts.status" 2>/dev/null)" = "0" ]; then
  VERDICT_LTS="PASS"
else
  VERDICT_LTS="FAIL"
fi

if [ "$CANCELLED_LATEST" = "1" ]; then
  VERDICT_LATEST="CANCELLED"
elif [ "$(cat "$LOG_DIR/latest.status" 2>/dev/null)" = "0" ]; then
  VERDICT_LATEST="PASS"
else
  VERDICT_LATEST="FAIL"
fi

# --- teardown ----------------------------------------------------------------------------------
# A leg that genuinely failed on its own keeps its worktree for inspection. A cancelled leg's
# worktree is removed -- it was cancelled, not failed, so there's nothing failure-specific to keep.
# gradle-home-* directories and $LOG_DIR are never touched here.

KEPT_LTS=0
KEPT_LATEST=0

if [ "$KETTLE_GATE_KEEP_WORKTREES" = "1" ]; then
  KEPT_LTS=1
  KEPT_LATEST=1
else
  if [ "$VERDICT_LTS" = "FAIL" ]; then
    KEPT_LTS=1
  else
    git worktree remove --force "$WT_DIR_LTS" 2>/dev/null || { rm -rf "$WT_DIR_LTS"; git worktree prune; }
  fi
  if [ "$VERDICT_LATEST" = "FAIL" ]; then
    KEPT_LATEST=1
  else
    git worktree remove --force "$WT_DIR_LATEST" 2>/dev/null || { rm -rf "$WT_DIR_LATEST"; git worktree prune; }
  fi
fi

# --- summary -----------------------------------------------------------------------------------

LTS_START_EPOCH="$(read_line "$LOG_DIR/lts.start" 1)"
LTS_START_ISO="$(read_line "$LOG_DIR/lts.start" 2)"
LTS_END_EPOCH="$(read_line "$LOG_DIR/lts.end" 1)"
LTS_END_ISO="$(read_line "$LOG_DIR/lts.end" 2)"
LATEST_START_EPOCH="$(read_line "$LOG_DIR/latest.start" 1)"
LATEST_START_ISO="$(read_line "$LOG_DIR/latest.start" 2)"
LATEST_END_EPOCH="$(read_line "$LOG_DIR/latest.end" 1)"
LATEST_END_ISO="$(read_line "$LOG_DIR/latest.end" 2)"

LTS_DURATION="$(format_duration "$((LTS_END_EPOCH - LTS_START_EPOCH))")"
LATEST_DURATION="$(format_duration "$((LATEST_END_EPOCH - LATEST_START_EPOCH))")"

MIN_START_EPOCH="$LTS_START_EPOCH"
if [ "$LATEST_START_EPOCH" -lt "$MIN_START_EPOCH" ]; then
  MIN_START_EPOCH="$LATEST_START_EPOCH"
fi
MAX_END_EPOCH="$LTS_END_EPOCH"
if [ "$LATEST_END_EPOCH" -gt "$MAX_END_EPOCH" ]; then
  MAX_END_EPOCH="$LATEST_END_EPOCH"
fi
WALL_CLOCK="$(format_duration "$((MAX_END_EPOCH - MIN_START_EPOCH))")"

if [ "$KETTLE_GATE_TASKS_LTS" = "$KETTLE_GATE_TASKS_LATEST" ]; then
  TASKS_DISPLAY="$KETTLE_GATE_TASKS_LTS"
else
  TASKS_DISPLAY="lts=$KETTLE_GATE_TASKS_LTS latest=$KETTLE_GATE_TASKS_LATEST"
fi

OVERALL="FAIL"
if [ "$VERDICT_LTS" = "PASS" ] && [ "$VERDICT_LATEST" = "PASS" ]; then
  OVERALL="PASS"
fi

{
  echo "==================== BLANKET GATE SUMMARY ===================="
  echo "head=$HEAD_SHA"
  echo "args=$TASKS_DISPLAY $KETTLE_GATE_GRADLE_ARGS --max-workers=$KETTLE_GATE_MAX_WORKERS"
  echo "leg=lts     scala=$LTS_VERSION     verdict=$VERDICT_LTS duration=$LTS_DURATION start=$LTS_START_ISO end=$LTS_END_ISO"
  echo "  log=$LOG_DIR/lts.log"
  if [ "$KEPT_LTS" = "1" ]; then
    echo "  worktree-kept=$WT_DIR_LTS"
  fi
  echo "leg=latest  scala=$LATEST_VERSION  verdict=$VERDICT_LATEST duration=$LATEST_DURATION start=$LATEST_START_ISO end=$LATEST_END_ISO"
  echo "  log=$LOG_DIR/latest.log"
  if [ "$KEPT_LATEST" = "1" ]; then
    echo "  worktree-kept=$WT_DIR_LATEST"
  fi
  echo "wall-clock-both-legs=$WALL_CLOCK"
  echo "OVERALL: $OVERALL"
  echo "=============================================================="
} | tee "$LOG_DIR/summary.txt"

if [ "$OVERALL" = "PASS" ]; then
  exit 0
fi
exit 1
