#!/usr/bin/env bash
# Runs the full three-step ./run.sh and asserts the captured stdout contains the literal proof fragments
# for all four Phase 30-33 engine fixes this example exists to demonstrate (ROADMAP Phase 34 SC3), plus
# Phase 34.1's routing-DSL fix (ROADMAP Phase 34.1 SC3). Exits non-zero (naming the missing fragment) if
# any is absent.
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

if [ "$fail" -ne 0 ]; then
  echo "verify.sh: one or more expected fragments missing -- see above" >&2
  exit 1
fi
echo "verify.sh: all expected fragments present"
