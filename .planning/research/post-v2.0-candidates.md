# Post-v2.0 Milestone Candidates

Forward-looking notes captured after v2.0 shipped. Next milestone not yet chosen.

## Ktor Multiplatform `expect`/`actual` top-level collision (found 2026-10-02)

Spike: derived the real `io.ktor:ktor-client-core-jvm:3.1.3` jar through the unmodified
`dev.kettle.consumer.ConsumerMain`, looking for a real-world `suspend fun` example library to pair with
`kettle-coroutines-runtime`'s new `suspend[T,R]` bridge (see `SuspendFlowBridgeTest`).

**Derivation itself succeeded cleanly**: `patched=107 created=0 backed=174 skipped=10`, all 10 skips already
in a known, disclosed shape (9× a suspend function's missing `$default` overload bridge, 1× a boxed-`Long`
getter return-type mismatch). No crash, no silent drop.

**Using the derived jar from Scala fails immediately on the first import**:

```
Toplevel definition HttpClient is defined in
  io/ktor/client/HttpClient$package.tasty
and also in
  io/ktor/client/HttpClientJvm$package.tasty
One of these files should be removed from the classpath.
```

Root cause: Ktor is a Kotlin Multiplatform library. `HttpClient(...)`'s top-level factory function exists as
`expect fun HttpClient(...)` (common source, `HttpClient.kt`) and `actual fun HttpClient(...)` (JVM source,
`HttpClientJvm.kt`) — two separate compilation units inside the same `ktor-client-core-jvm` jar. Kettle
derives each unit's top-level facade independently, so both end up declaring a top-level `HttpClient` member
in the same Scala package. Kotlin scopes these by file-level `XxxKt`-style facade classes and never sees a
collision; Scala merges top-level package members across files and refuses the duplicate outright (dotc:
"Toplevel definition ... is defined in X and also in Y").

Not investigated further this session (out of scope for an examples-only task) — a real fix would need the
mapper/emitter to either recognize `expect`/`actual` pairs and emit only the `actual` member, or otherwise
suppress one side. Multiplatform JVM artifacts (Ktor being the textbook case) are likely to hit this again;
not yet known how common `expect`/`actual` top-level (as opposed to class-member) declarations are across
other real-world libraries.

**Decision**: left as a documented gap, not pursued. The suspend-interop example instead uses a plain JVM
(non-multiplatform) library/fixture, since this blocks Ktor specifically, not suspend-fn derivation in
general.
