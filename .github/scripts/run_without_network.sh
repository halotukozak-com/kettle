#!/usr/bin/env bash
# Runs a command with outbound network access blocked and loopback working.
#
#   run_without_network.sh <command> [args...]
#
# macOS uses sandbox-exec; Linux uses an unprivileged user and network namespace (unshare -rn). Before the command starts,
# a self-check inside the block requires that public hosts are unreachable and that loopback answers; if either does not
# hold, nothing runs. The status of the command is passed through. There is no retry and no fallback to running unblocked.
set -euo pipefail

SELF_CHECK='
import socket
import sys

for host in ("repo1.maven.org", "1.1.1.1"):
    try:
        socket.create_connection((host, 443), timeout=5).close()
    except OSError:
        continue
    print(f"::error::network block is not effective: connected to {host}:443")
    sys.exit(1)
print("network block is effective: no public host is reachable")

server = socket.socket()
server.bind(("127.0.0.1", 0))
server.listen(1)
try:
    socket.create_connection(server.getsockname(), timeout=5).close()
except OSError as error:
    print(f"::error::loopback is not usable inside the block: {error}")
    sys.exit(1)
print("loopback ok")
'

fail() {
  echo "::error::$1" >&2
  exit 1
}

# Entered from inside the block: prepare it, check it, then become the command.
if [ "${1:-}" = "--inside-block" ]; then
  shift
  if [ "$(uname -s)" = Linux ]; then
    ip link set lo up || fail "could not bring up loopback inside the network namespace (ip link set lo up failed)"
  fi
  python3 -I -c "$SELF_CHECK"
  exec "$@"
fi

[ "$#" -gt 0 ] || { echo "usage: $0 <command> [args...]" >&2; exit 2; }

case "$(uname -s)" in
  Darwin)
    command -v sandbox-exec > /dev/null || fail "sandbox-exec is not available on this host"
    profile="$(mktemp)"
    trap 'rm -f "$profile"' EXIT
    cat > "$profile" <<'PROFILE'
(version 1)
(allow default)
(deny network-outbound (remote ip))
(allow network-outbound (remote ip "localhost:*"))
PROFILE
    sandbox-exec -f "$profile" true || fail "sandbox-exec cannot start a sandbox on this host"
    sandbox-exec -f "$profile" "$0" --inside-block "$@"
    ;;
  Linux)
    command -v unshare > /dev/null || fail "unshare is not available on this host"
    command -v ip > /dev/null || fail "ip is not available on this host (needed to bring up loopback in the namespace)"
    unshare -rn true || fail "unshare -rn is not permitted on this host (unprivileged user namespaces are disabled?)"
    unshare -rn "$0" --inside-block "$@"
    ;;
  *)
    fail "no network block is known for $(uname -s)"
    ;;
esac
