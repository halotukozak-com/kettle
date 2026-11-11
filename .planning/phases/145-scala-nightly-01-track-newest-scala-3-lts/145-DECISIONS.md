# Phase 145 user decisions (2026-11-11)

1. `3-next` = the newest stable release on Maven Central above the LTS (3.10.1 at decision time), resolved at run time, non-blocking. Nightlies stay manual-only.
2. The newest-3.3.x leg is pinned to 3.3.9 (reproducible; the exclusions ledger is keyed to the measured version). Bumping is manual.
3. tasty-query 1.10.0: decide after the 145-01 CI measurement on 3.3.9 and 3-next; report the measured result to the user before changing the version.
