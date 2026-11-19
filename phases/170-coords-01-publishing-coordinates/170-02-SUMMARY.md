# 170-02 Summary: sbt and Mill publication metadata

Status: PARTIAL. sbt done and merged; Mill read-only checked, not run.

## sbt
- Commit cedd94a64, PR #222, merged by the user (04153f422, 2026-11-19T11:07:07Z). Only `kettle-sbt-plugin/build.sbt` changed (+10 lines): description, homepage, scmInfo, developers, licenses (Apache-2.0).
- Scratch check (not committed, per conventions section 4): `sbt makePom` on origin/main gave `poms=1 problems=7`; after the change `poms=1 problems=0`. No credential in the scm entry.
- CI: `test-launchers (Scala 3.9.0)` was still pending at merge; the main run for 04153f422 is the proof.

## Mill
- `build.mill` `pomSettings` already carries Apache-2.0, url, `VersionControl.github("halotukozak-com","kettle")` and developer halotukozak, matching sbt (read only).
- Not run: Homebrew mill 0.12.5 cannot parse the file and `.mill-version` pins 1.0.6, which has to be downloaded; that download was denied. Needs a run with the 1.0.6 launcher before 170-03 claims Mill coverage.
