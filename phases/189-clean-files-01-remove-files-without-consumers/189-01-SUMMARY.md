---
phase: 189-clean-files-01-remove-files-without-consumers
plan: 01
requirements: [CLEAN-01]
completed: 2026-11-15
status: partial
---

# 189-01 Summary: census of files without consumers

## Delivered

A lighter census than the plan describes: throwaway scripts (no committed `tools/unreferenced.py`, no `189-CENSUS.tsv`) over all 4,111 tracked files outside `docs/`, with three checks: name references, whether at least one top-level declaration of each Kotlin or Scala source file is used elsewhere, and whether every fixture folder has a `setup.properties`.

## Findings

- No tracked file qualifies for removal. Fixture roots (`pluginDeriveFixtures`, `consumerFixtures`, `tastyDumpFixtures`, `scalaExecFixtures`) are loaded by directory listing, so every folder counts as referenced. The Arrow baseline, pin and corpus are read by three tests. Build, CI and example files are all wired.
- Only `.github/scripts/release_version.py` and its test have no consumer today. They are release plumbing that the publishing CI will use, so they are kept.
- Not checked: `docs/` (excluded by the phase decision), `gradle/libs.versions.toml`, and files that open pull requests edit at the time of the census.

## Gap against the plan

The committed census tool and table were not produced. If the grep gate of the repo-hygiene phase needs them, rebuild the tool then.
