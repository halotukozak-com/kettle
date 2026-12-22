#!/usr/bin/env bash
# Both libraries are built from Ktor's repository, with the same edits.
exec "$(dirname "$0")/../ktor-server-content-negotiation/prepare.sh" "$@"
