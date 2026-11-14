# User decisions 2026-11-14 (planning of v0.25-v0.31)

- Licence: Apache-2.0 (the user's own PR #62 supersedes the earlier MIT answer; LICENSE plus NOTICE). Licence headers: none. Security contact: GitHub private vulnerability reporting.
- Publishing namespace: `com.halotukozak` (same as alpaca, Sonatype Central).
- Site: Astro Starlight; built in CI now, deployed to GitHub Pages only after v1.0.0; URL `kettle.halotukozak.com` (`SITE_URL=https://kettle.halotukozak.com`, `SITE_BASE=/`). `docs/contributing/` stays off the public site.
- Jobs with secrets (publishing, dry run) run on GitHub-hosted runners; self-hosted runners are removed before the repository goes public.
- v0.28 also publishes the sbt and Mill plugins (when their launchers are available on the hosted runner).
- v0.30: `explicitApi()` and `internal` by default before v1.0.0 (API diff reviewed in 204-03).
- v0.25: "never" pins become documented intended negatives; upstream-blocked pins (scala/scala3#27176) get a separate counter; only small single-place mapper gaps get a phase now, the rest waits for a later milestone; Deep tests: both the pickler fix and a reduced depth with a growth-rate assertion; the `Weird name` case is rejected early with a diagnostic.
- v0.26/v0.27: file-size (500) and function-size (40) numbers are goals, not a CI gate; v0.27 stays after v0.24; remote branches and tags are deleted only from a list the user approves; backlog 999.5 absorbed by Phase 191.
