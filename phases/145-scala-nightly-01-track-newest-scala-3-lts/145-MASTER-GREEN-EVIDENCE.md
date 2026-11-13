# 145: master CI proof for the three Scala legs

Run 43416897582 on `origin/master` at 65f19100 (2026-11-13), conclusion `success`, 22 of 22 jobs green, read with
`gh run view 43416897582 --json jobs`. Master at that commit equals 8d64f0a7 in content (65f19100 reverts the
ktlint 2.0.0-ALPHA-4 attempt), so no 148-04/148-06/145-05 commit was part of this run.

| Job | 3.3.9 | 3.9.0 | 3.10.1 (next) |
|-----|-------|-------|---------------|
| resolve Scala 3 matrix | success (one job) | | |
| lint | not run | success | not run |
| build | not run | success | not run |
| test-kt19, 20, 21, 22, 23, 24 | not run | success (all six) | not run |
| test-plugin | success | success | success |
| test-rest | success | success | success |
| test-gradle-plugin | success | success | success |
| showcase | success | success | success |
| collect-reports | success | success | success |

## Against the phase success criteria

1. Push legs run on the three versions from `gradle.properties`: proven (all three legs ran test-plugin, test-rest,
   test-gradle-plugin, showcase, collect-reports). The `continue-on-error` behaviour of `next` was not exercised,
   because the leg is green.
2. `lint`, `build` and the six `test-kt` jobs run once, on the LTS leg: proven (only 3.9.0 entries above).
3. Zero failures on the blocking legs: proven for this run. The unchanged 3.9.0 test counts rest on 145-03's gate
   evidence, not on this run.
4. A recorded real `workflow_dispatch` run of `scala-nightly.yml`: NOT proven. The workflow is committed locally
   (145-05) but not on `origin/master`, so no dispatch run exists yet.
5. Docs describe exactly these legs: not checked by CI; covered by 145-04.

`next` stays `continue-on-error` (`kettleScalaNonBlockingLegs=next`). One green run is not enough to make it
blocking; the user decides after more runs.
