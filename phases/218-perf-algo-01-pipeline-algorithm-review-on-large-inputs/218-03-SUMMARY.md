# 218-03 summary

Status: partial (PERF-03 stays open until 218-04).

Batch jars per process was measured and rejected by the gate (0.708 s saved on 3 cold jars against the 0.82 s gate; see 218-03-MEASUREMENTS.md and the entry in 218-03-ACCEPTED.md). The owner confirmed the rejection on 2026-11-19 (dashboard decision batch-jars-gate-override = reject). No PR was opened, nothing was pushed. Local commits e89053008 and e214c4017 in an agent worktree hold the working implementation if the decision is ever reopened. Parallel extract/map was dropped by the owner earlier (see 218-03-ACCEPTED.md). Gradle stays per-artifact; nothing was measured for it.
