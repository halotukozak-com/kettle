#!/usr/bin/env bash
# Runs the full three-step ./run.sh and asserts the captured stdout contains the literal proof fragments
# for the engine fixes this example exists to demonstrate (data object, multi-file merge, ByteArray overloads,
# routing DSL, Status/Response companions, vararg routes, Clock default bridge, Lens API)
# and a negative gate asserting no known engine-defect symptom reappears. Exits non-zero
# (naming the missing/forbidden fragment) if any check fails. Run against the non-default Scala 3 matrix
# leg via SCALA_VERSION=3.9.0 ./verify.sh (inherited by ./run.sh, which honours it via sbt's `++`).
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

OUT="$(mktemp)"
trap 'rm -f "$OUT"' EXIT
./run.sh 2>&1 | tee "$OUT"

fail=0
check() {
  if ! grep -qF "$1" "$OUT"; then
    echo "MISSING expected fragment: $1" >&2
    fail=1
  fi
}

check "memory|stream"                            # BodyMode.Memory/.Stream
check "2024-01-01T00:00|2024-01-01T00:00"         # LocalDateTime merge proof
check "MONDAY"                                    # DayOfWeek factory proof
check "duplex=false oneShot=false"                # RequestBody proof
check "200 OK"                                    # server smoke check
check "Done --"                                   # Main's own closing line
check "routing DSL proof: EventApi's router class = org.http4k.routing.RoutingHttpHandler" # real http4k bind/routes DSL dispatch

# ---- Companion, vararg, default-bridge and Lens proofs ------------------------------------------------
check "Status proof: OK=200"                      # real Status.OK/.CREATED/.NOT_FOUND
check "POST /events (valid)              -> 201"  # real Response.create(...) building a 201
check "vararg routes proof: 4"                    # real routes(h1,h2,h3,h4) T* dispatch
check "clock path proof: 2024-01-01T00:00:00Z"    # real kotlinx-datetime Clock path
check "lens proof: query"                         # real typed Lens API
check "path lens proof: path/id"                  # real typed Path lens construction
check "GET  /events/1                    -> 200"  # real Path lens extraction from a real routed request

# ---- Negative gate: none of these may appear in a green run --------------------------------
refute() {
  if grep -qF "$1" "$OUT"; then
    echo "FORBIDDEN fragment present: $1" >&2
    fail=1
  fi
}
refute "NoSuchMethodError"
refute "IncompatibleClassChangeError"
refute "VerifyError"
refute "LensFailure"

if [ "$fail" -ne 0 ]; then
  echo "verify.sh: one or more expected fragments missing -- see above" >&2
  exit 1
fi
echo "verify.sh: all expected fragments present"
