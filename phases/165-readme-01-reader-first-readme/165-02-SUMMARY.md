# 165-02 summary

- Ran `examples/feature-showcase/run.sh` from a clean detached worktree of origin/main e9af640e2 (JDK 21.0.11, scala-cli 1.16.0).
- Attempt 1 FAILED at step 2/3: run.sh published 5 modules, the Gradle plugin needs 9 (kettle-util, kettle-consumer, kettle-metadata-frontend, kettle-consumer-support missing; Gradle tried Maven Central, HTTP 429, artifact absent anyway). Real defect, not environment. Log: EXAMPLE-RUN-attempt1.txt.
- Fixed run.sh to the CI's nine modules (separate commit on `docs/readme-facts`), re-ran in the clean worktree: success, 48.66 s total (warm Gradle cache, about 70 s estimated cold). "5-minute" may be claimed.
- Program output block (61 lines) is a verbatim slice of EXAMPLE-RUN.txt (verified by substring check). It contains two nondeterministic identity hash codes (`Box@...`).
- Deviation: zsh `time` prints no `real` line, so the plan's `grep "^real"` check does not apply; used the `total` figure. `== 3/3` marker present, no BUILD FAILED in the successful log.
- Deviation: this plan edited a repository file (run.sh) to fix the defect. Clean worktree removed afterwards.
