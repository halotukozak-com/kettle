# 225-01b measurement: Q7 (plugin-mode typeOf) and Q8 (serializer fixture route)

Worktree `.claude/worktrees/typeof-q7`, branch `measure/typeof-plugin-q7` cut from origin/main 89a371a63. Leg 3.10.1 only (Q7 is a front-end question; the leg does not change the IR scan). Gradle one invocation at a time, `--offline` for Q8. Evidence copied to `225-01-probe/` (`probe-src/`, `dumps/`, `q7-scratch/`, `q8-routeA/`). Logs: `dumps/q7-fixtures-3.10.1.log` (run 1, consumer calls the functions), `dumps/q7-fixtures-run2-3.10.1.log` + `dumps/q7-scan.log` (run 2, println probe), `dumps/q8-route-A.log`.

## Method (Q7)

Three scratch fixture folders x two modes (plugin, `-jar` twin), each with shapes (a), (b), (c) from the plan. A temporary println in `ReifiedMarkerScan.kt` (diff kept as `q7-scratch/ReifiedMarkerScan-println.diff`, reverted) logged what `hostHoldsReifiedMarker` / `reifiedMarkersAreSimple` return and which reified callee the scan saw.

Run 1: Scala consumer calls `a[User]()`, `b[User]()`, `c[User](null)`. Result in BOTH modes: `Not found: a / a2 / a3 / b / c`. So on unfixed main neither plugin mode nor jar mode emits any of these functions to Scala today.
Run 2: consumer only calls a control `ok()` so the derivation completes; `emitChecks=no-kettle-warnings` on the plugin twins is deliberately violated to capture warnings. The three jar twins passed (derivation ran, functions simply absent). The plugin twins failed only on that check, with these warnings (the located refusal, all `[reified type parameter]`):
`function Shape.a / a2 / a3 / typeOfOrNull / b / b2 / c: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape [at Shape.kt:N] [reified type parameter]`.

Scan output (`q7-scan.log`):
- a, a2, a3: one call to `kotlin.reflect.typeOf` (reified callee, `body == null`); `hostHoldsReifiedMarker=true`, `reifiedMarkersAreSimple=false`.
- typeOfOrNull: same as a3, `true` / `false`.
- b: call to `kettle.sample.typeOfOrNull`, callee `body != null` (same module); `true` / `false`.
- c: `function-expression (lambda) seen` then call to `typeOf`; `true` / `false`.
- b2 (extra control, `arrayOfNulls<T>`): `true` / `false`.
- ok (non-reified): `null` / `false`.

So the scan already finds the marker presence correctly; it refuses because `unclassifiable` is set by any reified callee. It does not tell kinds apart.

## Q7 verdicts

- Q7 (a) direct `typeOf<T>()`, `typeOf<List<T>>()`, `try { typeOf<T>() } catch`: SUPPORTED-BY-IR-EXTENSION. The IR call target is identifiable (`kotlin.reflect.typeOf`, logged as fqName `kotlin.reflect.typeOf`); the scan would need a `typeOf`-aware branch that records kind 6 instead of setting `unclassifiable`. Nested `List<T>` is not distinguished from plain in the log (the scan only sees the call); the nesting shape is read from the call's type argument, not measured here.
- Q7 (b) delegation to another inline reified function: SUPPORTED-BY-IR-EXTENSION only when the callee is in the same module (the log shows `body != null` for `typeOfOrNull`, so the scan could recurse); JAR-MODE-ONLY when the callee comes from a jar (ktor `typeInfo<T>()`): `body == null` for jar callees, as for `typeOf` itself, so IR cannot tell what it inlines. Not measured: a real jar callee through the plugin (no fixture for it). The jar-mode twin does NOT see (b) today either (run 1: `Not found: b`); the expectation in the plan ("the metadata front end reads inlined bytecode, so it sees it") holds for marker presence but the function is still refused for kind 6 not being in `SIMPLE_MARKER_KINDS`. It is the jar-mode extension (plans 04/06) that makes it visible.
- Q7 (c) `crossinline` suspend lambda: JAR-MODE-ONLY. `visitFunctionExpression` sets `unclassifiable`; the markers live in a lambda class kotlinc regenerates, which IR does not contain. Jar twin: absent today (`Not found: c`), the compiled lambda class is what the 225-05 clone would work on.

Not verified: plugin mode with a real jar callee (the ktor shape); nested `typeOf<List<T>>` classification beyond the `typeOf` call target; other Kotlin lines (only the default line of the repo build ran).

## Q8 verdicts

- Q8 ROUTE A PASS (`dumps/q8-route-A.log`, probe `q8-routeA/Q8.kt`, run from a scratch `q8Probe` source set in `kettle-testkit` via `./gradlew :kettle-testkit:runQ8Probe --offline`, cached jars only: ktor-server-core 3.6.1, test-host 3.6.1, ktor-server-resources 3.6.0, ktor-resources 3.6.0, kotlinx-serialization-core/json 1.11.0). Log lines:
  - `serializer(KType) resolved: kettle.q8.Todos same=true` (`Reflection.typeOf(Todos::class.java)` finds the companion `serializer()`)
  - `json: {"id":"7","q":"x"}`, `roundtrip: 7/x`
  - `request: 200 OK id=7 q=hello`: a real `testApplication` GET `/todos/7?q=hello` resolved `get<Todos>` through the hand-written serializer (path segment `id`, query `q`).
  Condition found: the hand-written descriptor must carry the annotation (`annotations = listOf(Resource("/todos/{id}"))`) because `ResourcesFormat` reads the path from the descriptor; the plugin-generated serializer does that automatically. Without the plugin the fixture author writes it by hand.
- Q8 ROUTE B NOT-RUN (A passed). Earlier finding stands: no kotlin-serialization plugin jar in the Gradle cache (only `~/.m2`).
- Q8 ROUTE C NOT-RUN (A passed).
- Chosen route: A. Q8 GO for the resources lane.

Not verified: the serializer reached through the actual arrow `RoutingResourcesKt` clone chain with a hand-written serializer (the spike proved the chain with a plugin-generated one; route A proves the resource format side only); the macro-built KType (the KType here is `Reflection.typeOf(Class)`, the same shape).

## Consequences for the code plans

- 225-06 plugin mode: the scan needs a `typeOf` branch (shape a) that reports marker kind 6 and keeps the rest `unclassifiable`; same-module delegation (b) may follow by recursing into callee bodies; jar-callee delegation and any lambda/class (c) stay refused in plugin mode with the located reason. Plugin-mode twins of 225-07/08 for lambda shapes pin the located refusal with a known-gap reason; the `-jar` twin carries the proof.
- Neither mode exposes these functions today, so every red fixture is "Not found" in Scala plus the located warning in plugin mode; the jar twin is NOT a passing parity control here.
- 225-08 Task 1: fixture class uses route A: `@Resource` class with companion `serializer()`, descriptor annotated with `Resource`, one path segment and one query parameter; real `testApplication` request. No new CI network dependency, no plugin jar token.
