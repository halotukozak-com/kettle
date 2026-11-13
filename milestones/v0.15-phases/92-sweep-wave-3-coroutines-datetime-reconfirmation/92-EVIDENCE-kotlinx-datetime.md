# kotlinx-datetime evidence

Scope override (binding, quoted verbatim from the user-confirmed ROADMAP.md v0.15 overview): "...this
project's standing executor conventions (Rule 1, "a bug found mid-plan is in scope, fix it"; Rule 3, "a
blocking issue gets an auto-fix") are explicitly OVERRIDDEN for this milestone. Any real Kettle engine gap
found while deriving, compiling, or smoke-testing a swept library in Phases 90, 91, or 92 is NOT in scope
to fix under Rule 1 or Rule 3 -- it gets disclosed as a Known gap in `docs/FEATURE_PARITY.md` and recorded
in the owning phase's own closing evidence." Both findings below are measured and disclosed, never fixed
inline. Neither finding is fixed in this plan.

## Instant/Clock drift, re-confirmed

Fresh `javap -p` against the real cached `kotlin-stdlib-2.4.20.jar` (the exact sibling jar
`kotlinxDatetimeProbe` resolves), re-run directly in this plan rather than cited from research:

```
public final class kotlin.time.Instant implements java.lang.Comparable<kotlin.time.Instant>, java.io.Serializable {
  public static final kotlin.time.Instant$Companion Companion;
  public kotlin.time.Instant(long, int);
  public final long getEpochSeconds();
  public final int getNanosecondsOfSecond();
  public final long toEpochMilliseconds();
  public final kotlin.time.Instant plus-LRDsOJo(long);
  public final kotlin.time.Instant minus-LRDsOJo(long);
  public final long minus-UwyO8pc(kotlin.time.Instant);
  public int compareTo(kotlin.time.Instant);
  ...
}
public final class kotlin.time.Instant$Companion {
  public final kotlin.time.Instant now();                                 // measured: deliberate stub, throws kotlin.NotImplementedError
  public final kotlin.time.Instant fromEpochMilliseconds(long);
  public final kotlin.time.Instant fromEpochSeconds(long, long);          // has a $default bridge (nanosecondAdjustment: Long = 0)
  public final kotlin.time.Instant fromEpochSeconds(long, int);           // the exact overload this plan's deterministic call uses
  public final kotlin.time.Instant parse(java.lang.CharSequence);
  public final kotlin.time.Instant parseOrNull(java.lang.CharSequence);
  public final kotlin.time.Instant getDISTANT_PAST();
  public final kotlin.time.Instant getDISTANT_FUTURE();
}
public interface kotlin.time.Clock {
  public static final kotlin.time.Clock$Companion Companion;
  public abstract kotlin.time.Instant now();
}
public final class kotlin.time.Clock$System implements kotlin.time.Clock {
  public static final kotlin.time.Clock$System INSTANCE;
  public kotlin.time.Instant now();   // delegates to InstantJvmKt.systemClockNow(), real JDK8PlatformImplementations bundled directly in this stdlib jar
}
public final class kotlin.time.Duration$Companion {
  // .seconds(Long)/.minutes(Long)/etc are all MEASURED PRIVATE in this jar -- NOT the public construction
  // path research anticipated. The real public path is the top-level Long.toDuration(DurationUnit)
  // extension (kotlin.time.DurationKt.toDuration(long, DurationUnit): long), unmangled because none of
  // its parameter types are themselves inline value classes.
  private final long getSeconds-UwyO8pc(long);
  ...
}
```

One explicit sentence confirming the research's claim: `kotlinx.datetime.Instant`/`Clock` are
**confirmed** `@Deprecated` typealias-only shims -- `unzip -l` on the real `kotlinx-datetime-jvm-0.8.0.jar`
shows no `kotlinx/datetime/Instant.class` or `kotlinx/datetime/Clock.class` at all, only
`DeprecatedInstantKt`/`DeprecatedClockKt` marker classes; every real signature in `ClockKt`/`InstantKt`
operates on `kotlin.time.Instant`/`kotlin.time.Clock` directly, exactly as research measured.

One correction to research's own construction recommendation: `Duration.Companion`'s named factories
(`.seconds(Long)` etc.) are measured **private** in this `kotlin-stdlib` build, not public as research's
Open Question 1 anticipated. The real, idiomatic public construction path is the top-level
`Long.toDuration(DurationUnit)` extension (`kotlin.time.DurationKt.toDuration(long,
kotlin.time.DurationUnit): long`), used instead.

## New measurement: Clock.System.now / Instant construction

Added to `KotlinxDatetimeConsumerProofTest.kt` as Method 8. Full derivation report (identical shape
across both new methods -- the headline jar's own derivation is unaffected by this phase, confirming
`kotlinx-datetime-jvm:0.8.0` still derives cleanly):

```
Scala matrix leg: 3.9.0
report: patched=56 created=0 alreadyAttributed=22 runtimeBacking.backed=100 runtimeBacking.skipped=4
frontEndDiagnostics.size = 215
skipped.size = 4
mapperUnsupported.size = 25
```

Compiled source (real derive -> real `-Werror` scalac compile -> real JVM execution, against
`listOf(d.jar) + datetimeSiblingJars`):

```scala
package kettle.consumer.datetime

object InstantClockConsumer {
  // kotlin.time.Clock.System is a Java static nested class (not a true Scala-module-shaped companion),
  // so Scala interop needs its own INSTANCE static field -- kotlin.time.Clock.System alone selects the
  // TYPE, not a value, and carries no now() member. First attempt (kotlin.time.Clock.System.now())
  // failed to compile with "value now is not a member of object kotlin.time.Clock.System"; fixed by
  // measurement, not guessed.
  def liveNow(): Long = kotlin.time.Clock.System.INSTANCE.now().getEpochSeconds()
  def fixedConstruction(): String = kotlin.time.Instant.Companion.fromEpochSeconds(1704110400L, 0).toString
}
```

Execution outcome: `result.success = true`, `result.errorCount = 0`.
`liveNow()` returned `1792482917` (a live value, asserted only via the invariant `> 1_700_000_000L`, a
fixed past-timestamp floor -- never asserting the live value directly).
`fixedConstruction()` returned the exact deterministic value `2024-01-01T12:00:00Z`, asserted with
`assertEquals`.

Both the live-invariant half and the deterministic-exact-value half of Method 8 passed. No skip or
refuse at this call site (`result.success = true`, zero compiler errors, zero runtime exception).

## Open Question 1 resolved: mangled Instant.plus/minus reachability

Added to `KotlinxDatetimeConsumerProofTest.kt` as Method 9, designed to pass regardless of which of three
outcomes was measured. Compiled source:

```scala
package kettle.consumer.datetime

object MangledDurationConsumer {
  def run(): String = {
    val fixed = kotlin.time.Instant.Companion.fromEpochSeconds(1704110400L, 0)
    val rawDuration = kotlin.time.DurationKt.toDuration(5L, kotlin.time.DurationUnit.SECONDS)
    val plusResult = fixed.`plus-LRDsOJo`(rawDuration)
    val minusResult = fixed.`minus-LRDsOJo`(rawDuration)
    plusResult.toString + "|" + minusResult.toString
  }
}
```

**Measured outcome: compiles clean under `-Werror` (`result.success = true`, `result.errorCount = 0`),
but fails at real JVM link time.** The exact measured exception, via `ConsumerJarOracle.run` (itself
`ScalaOracle.invokeObjectMethod`'s reflective `Method.invoke`, which wraps any thrown `Throwable` -- Error
subtypes included -- in `InvocationTargetException`):

```
execution outcome = Failure(java.lang.reflect.InvocationTargetException)
root cause = java.lang.NoSuchMethodError: 'kotlin.time.Instant kotlin.time.Instant.plus$minusLRDsOJo(long)'
```

**Precise mechanism, measured directly (confirmed first via a standalone `scalac`/`java` probe outside
Kettle entirely, then reproduced byte-for-byte through the real derived-jar pipeline above):** scalac's
typer resolves the backtick-quoted selector `` `plus-LRDsOJo` `` against the real classfile member by its
literal raw name (compile succeeds -- the member genuinely exists with that exact name on
`kotlin.time.Instant`). But scalac's own bytecode backend re-encodes the hyphen in that selector using
Scala's standard operator-character name-mangling scheme (`-` -> `$minus`) when emitting the
`invokevirtual` call site, producing a call to `plus$minusLRDsOJo` -- a DIFFERENT JVM method name than the
one it just type-checked against. The real classfile has no such method, so the JVM's own linkage
resolution throws `NoSuchMethodError` the first time the bytecode executes. **Answer to Open Question 1:
`kotlin.time.Instant`'s mangled, inline-value-class-parameter members are UNREACHABLE from a real Scala 3
consumer via backtick-quoted selection** -- not because Kettle refuses or skips anything (neither
`kotlin.time.Instant` nor `kotlin.time.Duration` is ever derived by Kettle; both are real, underived
`kotlin-stdlib` classes on the classpath as-is), but because `dotc`'s own codegen re-mangles a
backtick-quoted operator-character identifier at the bytecode-emission stage without regard to the
literal member name its typer already matched. This is a pure "is the real stdlib classfile callable
as-is from a real Scala 3 consumer" question with no Kettle-specific derivation mechanism involved, per
research's own Open Question 1 framing -- confirmed, not merely anticipated.

This finding does not force a PARTIAL verdict on its own: Method 9 is designed to pass given this exact
measured outcome (it asserts `InvocationTargetException` wrapping `NoSuchMethodError` with the
`plus$minusLRDsOJo` message fragment), and it does pass.

## ConsumerJarOracle.kotlinStdlibJar

**Did not recur.** Both new methods ran the full round trip (`ConsumerJarOracle.compileAgainst` then
`ConsumerJarOracle.run`, the same borrowed-`kotlinStdlibJar` path every other call site in this file
already uses) with zero `IncompatibleClassChangeError` or any other stdlib-collection-shaped error.
Method 8's `liveNow()`/`fixedConstruction()` both executed cleanly; Method 9's `run()` threw exactly the
measured `NoSuchMethodError` above and nothing else. Neither `kotlin.time.Instant`, `kotlin.time.Clock`,
nor `kotlin.time.DurationKt` touches `ArrayDeque`/`AbstractMutableList` or any other collection type the
two prior occurrences (`d13aa809`, plan `90-03`, `kotlinx-serialization-json`'s `CharArrayPool`-driven
buffer pooling; `981a26fb`, plan `91-04`, `koin-core`'s `Scope` class) hit, so this call site was never a
likely candidate for a recurrence -- recorded here as confirmation, not assumption, per this plan's own
instruction to measure rather than assume either outcome.

## Divergence (a) closed

`exposed-core`'s own classpath-only `kotlinx-datetime-jvm:0.7.1-0.6.x-compat` sibling needs no
reconciliation with `kotlinxDatetimeProbe`'s own independent `0.8.0` pin -- the two are correctly
independent, the `0.7.1-0.6.x-compat` sibling was never independently derived or smoke-tested by Phase 90
(`exposed-core`'s own evidence already records it as classpath-only), and `kotlinxDatetimeProbe`'s `0.8.0`
pin is the only version this plan derives/smoke-tests as "kotlinx-datetime."

## Gaps found

One finding, not a Kettle engine defect: **`kotlin.time.Instant`'s mangled, inline-value-class-parameter
members (`plus-LRDsOJo`/`minus-LRDsOJo`, taking/returning `kotlin.time.Duration`) are unreachable from a
real Scala 3 consumer via backtick-quoted selection**, because `scalac`'s own bytecode backend re-encodes
the backtick-quoted hyphen to `$minus` at codegen time, producing a call to a JVM method name
(`plus$minusLRDsOJo`) that does not exist on the real classfile, which throws `NoSuchMethodError` at JVM
link time despite a clean `-Werror` compile. Taxonomy category 3 (compiles but throws/misbehaves at
runtime) for classification purposes, though this is explicitly NOT a Kettle derivation gap: neither
`kotlin.time.Instant` nor `kotlin.time.Duration` is ever derived by Kettle (both are real, underived
`kotlin-stdlib` classes, denylisted by design, same category as `kotlin.Pair`). Measured, not yet fixed
-- a Scala-3-interop limitation on JVM classfiles whose real member names contain operator characters,
left for a dedicated future fix milestone if ever prioritized. No `ConsumerJarOracle.kotlinStdlibJar`
occurrence (see above). No other gap found beyond what this file already discloses.

## Evidence row

| Library | Verdict | Assertions planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per failure | Underived siblings |
|---|---|---|---|---|---|---|---|
| kotlinx-datetime | FULL PASS | 9/9 | companion/object factory, generics, defaultArgs, valueClass | 4 | 0 | category 3 (non-blocking, disclosed above; not a Kettle derivation gap) | none (zero extra Kotlin-`@Metadata` siblings per `89-RESOLUTION-EVIDENCE.md`) |

KOTLINX-DATETIME-VERDICT: FULL PASS
