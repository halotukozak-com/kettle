# Phase 155 summary: repository moved to halotukozak-com

- **Transfer:** `halotukozak/kettle` -> `halotukozak-com/kettle` on 2026-11-13, run on the user's explicit go
  ("zgadzam sie na ten transfer") after the pre-flight in `155-01-PREFLIGHT.md`. Rollback was written first.
- **Survived the transfer:** runners `ubuntu-1..3` (repo level, self-hosted ARM64 Linux), repository variable
  `MAVEN_MIRROR_URL=http://127.0.0.1:8081/`, `origin` now `https://github.com/halotukozak-com/kettle.git`
  (remotes are shared by all worktrees).
- **Verification:** push CI run 43432803042 (commit 3040b017) on the new owner finished `success`, 24/24 jobs, including
  `test-gradle-plugin`, `showcase`, `lint`, `build` on Scala 3.3.9, 3.9.0 and 3.10.1 (the `next` leg).
- **Docs:** `docs/CI.md` notes the `.planning/**` paths-ignore rule and where runners and the mirror variable live.
- **Open, not blocking:** Renovate app access on the new owner and the Dependency Dashboard (#4) are for the user to
  confirm in the GitHub UI; org-level 2FA and repository settings parity are Phase 158.
