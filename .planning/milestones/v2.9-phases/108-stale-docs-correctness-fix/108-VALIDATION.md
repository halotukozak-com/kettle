---
phase: 108
slug: stale-docs-correctness-fix
status: draft
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-03
---

# Phase 108 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | None (docs-only change) — verification is shell/grep, mirroring `.github/workflows/ci.yml`'s own gate scripts |
| **Config file** | N/A |
| **Quick run command** | `grep -c '2\.4\.20' docs/COMPATIBILITY.md docs/version-configuration.md` (expect `0 0`) |
| **Full suite command** | The two CI gate scripts from `.github/workflows/ci.yml` ("no hardcoded version literal outside gradle.properties" and "compatibility table lists every tested version"), run locally against the working tree |
| **Estimated runtime** | ~1 second |

---

## Sampling Rate

- **After every task commit:** Run the quick grep count (`expect 0 0`)
- **After every plan wave:** Run the full CI-gate-reproduction loop locally
- **Before `/gsd:verify-work`:** Both CI gate scripts green locally — no Gradle build required, since this
  phase makes no code change and a full `./gradlew build` is unrelated noise for a docs-only change
- **Max feedback latency:** 5 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 108-01-01 | 01 | 1 | KTMATRIX-08 | smoke (grep) | `grep -c '2\.4\.20' docs/COMPATIBILITY.md` (expect `0`) and `grep -qF '| \`2.5.0-Beta2\` | current line' docs/COMPATIBILITY.md` | ✅ | ⬜ pending |
| 108-01-02 | 01 | 1 | KTMATRIX-08 | smoke (grep) | `grep -c '2\.4\.20' docs/version-configuration.md` (expect `0`); `grep -n 'kettleKotlinGradlePluginStdlib\|kettleKotlinMatrix' build.gradle.kts docs/version-configuration.md` -- labels still match real `printResolvedVersions` output (NOT renamed) | ✅ | ⬜ pending |
| 108-01-03 | 01 | 1 | KTMATRIX-08 | smoke (shell, reproduces ci.yml) | `grep -rn '2\.4\.20' docs/ README.md` (only README's `-PkotlinVersion=2.4.20` override example remains) + both ci.yml grep gates run locally | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing infrastructure covers all phase requirements — no new test file, fixture, or framework install is
needed since this phase touches no code, only two Markdown files.

---

## Manual-Only Verifications

All phase behaviors have automated verification (grep-based, mirroring CI's own gate scripts).

---

## Validation Sign-Off

- [x] All tasks have automated verify (grep-based) or Wave 0 dependencies (none needed)
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (none missing)
- [x] No watch-mode flags
- [x] Feedback latency < 5s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-03
