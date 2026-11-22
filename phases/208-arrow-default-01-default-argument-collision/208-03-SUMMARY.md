# 208-03 Summary: Branch B, no code change

Status: complete as Branch B (per the `208-03 branch: B` verdict in 208-01-MEASUREMENT.md). No production code, no fixtures, no pull request. 208-02 is merged (PR #262, 3ddb23f0d).

## Result
The 3 remaining `[default argument]` refusals are the `fixedRate` pair in arrow-fx-coroutines: a `Long` overload and a value-class-mangled `Duration` overload whose synthesized siblings have identical Scala parameter types. The measurement (208-01, section 3) showed on scalac 3.3.9, 3.9.0 and 3.10.1 that `@targetName` changes only the JVM name and leaves overload resolution ambiguous, so neither a unique JVM name nor a corrected overload key can make the pair derive.

## Proposed intended negative
- Shape: two Kotlin overloads differing only by `Long` versus `kotlin.time.Duration` in the first parameter, each with a defaulted second parameter.
- Reason: Duration erases to Long in Scala parameter types, so the call is ambiguous in Scala whatever the JVM names are.
- Evidence: 208-01-MEASUREMENT.md section 3 (the E051 ambiguous-overload output on all three Scala legs).
- Decision entry: `fixedrate-duration-overload-negative` on the dashboard, default "accept as an intended negative". The roadmap criterion for these rows waits for that answer.

## Side finding
The second declared overload (Duration, mangled name) has no forwarder in the derived facade and an identical Scala signature in the TASTY today, so the Duration overload is unreachable from Scala. An alternative that was not measured is to give Duration its own Scala type, which would be a model change; it is the second option of the decision.

## Not done
No code, no re-measurement; this plan restates the 208-01 verdict.
