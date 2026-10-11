#!/usr/bin/env bash
# Runs the full three-step ./run.sh and asserts the captured stdout contains the literal proof fragments
# for all four Phase 30-33 engine fixes this example exists to demonstrate (ROADMAP Phase 34 SC3), plus
# Phase 34.1's routing-DSL fix (ROADMAP Phase 34.1 SC3), plus ROADMAP Phase 41's own five v1.5 success
# criteria (SC1-SC5) and a negative gate asserting no known engine-defect symptom reappears. Exits non-zero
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

check "memory|stream"                            # DATAOBJ-01/02: BodyMode.Memory/.Stream (Phase 31)
check "2024-01-01T00:00|2024-01-01T00:00"         # MULTIFILE-01/02: LocalDateTime merge proof (Phase 33)
check "MONDAY"                                    # MULTIFILE-01/02: DayOfWeek factory proof (Phase 33)
check "duplex=false oneShot=false"                # BYTEARRAY-01/02 + ABSTRACT-01/02: RequestBody proof (Phase 32)
check "200 OK"                                    # server smoke check
check "Done --"                                   # Main's own closing line
check "routing DSL proof: EventApi's router class = org.http4k.routing.RoutingHttpHandler" # A1FIX-01/02: real http4k bind/routes DSL dispatch (Phase 34.1)

# ---- ROADMAP Phase 41 success criteria (v1.5 milestone acceptance, EXAMPLE-02) --------------------------
check "Status proof: OK=200"                      # SC1: real Status.OK/.CREATED/.NOT_FOUND (COMPANION-01, Phase 38)
check "POST /events (valid)              -> 201"  # SC2: real Response.create(...) building a 201 (COMPANION-02, Phase 38)
check "vararg routes proof: 4"                    # SC3: real routes(h1,h2,h3,h4) T* dispatch (VARARG-01, Phase 40)
check "clock path proof: 2024-01-01T00:00:00Z"    # SC4: real kotlinx-datetime Clock path (DEFAULTBRIDGE-01, Phase 39)
check "lens proof: query"                         # SC5: real typed Lens API (QUERYFACADE-01, Phase 40.1)
check "path lens proof: path/id"                  # real typed Path lens construction
check "GET  /events/1                    -> 200"  # SC5: real Path lens extraction from a real routed request

# ---- Phase 41 negative gate: none of these may appear in a green run --------------------------------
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
