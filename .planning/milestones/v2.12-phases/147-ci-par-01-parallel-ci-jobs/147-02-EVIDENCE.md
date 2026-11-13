# 147-02 evidence: showcase job

CI run: 42853684303 sha: 9b21624976b29384a897e01b1e15cdf8f6647591

VERDICT: PASS

## Job conclusions (run 42853684303, conclusion success)

| job | conclusion | wall |
|-----|-----------|------|
| showcase (Scala 3 3.9.0) | success | 155 s |
| test-default (Scala 3 3.9.0) | success | 627 s |
| collect-reports (Scala 3 3.9.0) | success | 11 s |

- `showcase` started at 16:21:38, the same second as `test-default` (16:21:37); no dependency between them. Steps: checkout, JDK 21, Set up Gradle (read-only), Set up scala-cli, Publish plugin modules to the test repo, Build and run feature-showcase; all success. Slowest step: Build and run feature-showcase (80 s). It uploads no artifact.
- `test-default` steps are checkout, JDK 21, Set up Gradle, Stagger Scala legs, Build and test, Upload test reports: no scala-cli or showcase step.
- Artifact `test-reports-scala-3.9.0` exists on the run (plus `reports-test-default-*` and `reports-test-kt19..24-*`); its layout and case lists are checked in 147-01-GATE-EVIDENCE.md.

## Notes

- The showcase job failed in runs 42829971951 and 42832492884 (first runs with the job); the fix is 7991b99e ("publish every module the plugin POMs reference before the scala-cli showcase"). Later failed runs 42835735812 and 42851595400 failed in test-default/test-kt23/test-kt24, not in showcase. Run 42853684303 (head 9b216249) is the first complete green run with the showcase job. (Failure causes of the earlier runs were not re-investigated here.) Only the feature-showcase exists (the arrow-showcase example was removed earlier), so `scala-cli run` appears once.
- The showcase job takes 155 s wall as its own job (about 20 s Gradle set-up, scala-cli set-up, a publish step, 80 s for the showcase step), against 48 to 54 s for the showcase step inside the old single job (where the plugin modules were already built). It costs more runner minutes but no longer extends the critical path (test-default, 627 s).
