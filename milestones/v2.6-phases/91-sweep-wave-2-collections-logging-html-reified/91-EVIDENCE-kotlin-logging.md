# kotlin-logging evidence

Library: `io.github.oshai:kotlin-logging-jvm:8.0.4`. Probe: `kotlinLoggingProbe` /
`kettle.kotlinLoggingJvm.files`. Headline jar: `kotlin-logging-jvm-8.0.4.jar`.

## Re-confirmed reified-absence measurement

The ROADMAP's own "reified-inline-function boundary probe" framing for this library is re-measured
directly against the real, cached `kotlin-logging-jvm-8.0.4.jar`
(`~/.gradle/caches/modules-2/files-2.1/io.github.oshai/kotlin-logging-jvm/8.0.4/`), not merely cited from
`91-RESEARCH.md`. Every public class and every top-level `*Kt` facade in the jar was decompiled with
`javap -p` and grepped for any `<T>`/reified-shaped signature.

**Explicit finding: zero `inline fun <reified T>` declarations (and zero reified signatures of any kind)
anywhere in this jar's public API.**

`KotlinLogging` -- the headline companion/module-facade entry point:

```
public final class io.github.oshai.kotlinlogging.KotlinLogging {
  public static final io.github.oshai.kotlinlogging.KotlinLogging INSTANCE;
  private io.github.oshai.kotlinlogging.KotlinLogging();
  public final io.github.oshai.kotlinlogging.KLogger logger(kotlin.jvm.functions.Function0<kotlin.Unit>);
  public final io.github.oshai.kotlinlogging.KLogger logger(java.lang.String);
  static {};
}
```

`KLogger` -- the only generic members anywhere on the interface are ordinary, non-reified `<T>`/
`<T extends Throwable>` generics (`exit`, `throwing`, `catching`); every logging/level-check member is
plain and non-generic:

```
public interface io.github.oshai.kotlinlogging.KLogger {
  public abstract java.lang.String getName();
  public abstract boolean isTraceEnabled(io.github.oshai.kotlinlogging.Marker);
  public abstract boolean isDebugEnabled(io.github.oshai.kotlinlogging.Marker);
  public abstract boolean isInfoEnabled(io.github.oshai.kotlinlogging.Marker);
  public abstract boolean isWarnEnabled(io.github.oshai.kotlinlogging.Marker);
  public abstract boolean isErrorEnabled(io.github.oshai.kotlinlogging.Marker);
  ...
  public abstract void entry(java.lang.Object...);
  public abstract void exit();
  public abstract <T> T exit(T);
  public abstract <T extends java.lang.Throwable> T throwing(T);
  public abstract <T extends java.lang.Throwable> void catching(T);
}
```

`KLogging`/`KLoggable`/`NamedKLogging`/`KLoggerFactory`/`DirectLoggerFactory` -- all plain, non-generic:

```
public interface io.github.oshai.kotlinlogging.KLoggable {
  public abstract io.github.oshai.kotlinlogging.KLogger getLogger();
  public abstract io.github.oshai.kotlinlogging.KLogger logger();
  public abstract io.github.oshai.kotlinlogging.KLogger logger(java.lang.String);
}
public interface io.github.oshai.kotlinlogging.KLoggerFactory {
  public abstract io.github.oshai.kotlinlogging.KLogger logger(java.lang.String);
}
public final class io.github.oshai.kotlinlogging.DirectLoggerFactory implements io.github.oshai.kotlinlogging.KLoggerFactory {
  public static final io.github.oshai.kotlinlogging.DirectLoggerFactory INSTANCE;
  public io.github.oshai.kotlinlogging.KLogger logger(java.lang.String);
}
```

Every top-level `*Kt` facade in the jar -- `DefaultAppenderKt`, `KotlinLoggingConfigurationKt`,
`KotlinLoggingMDCKt`, `slf4j/Slf4jExtensionsKt`, `logback/LogbackExtensionsKt`,
`internal/KLoggerNameResolver` -- carries only ordinary, non-reified generics (`withLoggingContext<T>`) or
no generics at all:

```
public final class io.github.oshai.kotlinlogging.KotlinLoggingMDCKt {
  public static final <T> T withLoggingContext(kotlin.Pair<java.lang.String, java.lang.String>, boolean, kotlin.jvm.functions.Function0<? extends T>);
  public static final <T> T withLoggingContext(kotlin.Pair<java.lang.String, java.lang.String>[], boolean, kotlin.jvm.functions.Function0<? extends T>);
  public static final <T> T withLoggingContext(java.util.Map<java.lang.String, java.lang.String>, boolean, kotlin.jvm.functions.Function0<? extends T>);
}
public final class io.github.oshai.kotlinlogging.internal.KLoggerNameResolver {
  public static final io.github.oshai.kotlinlogging.internal.KLoggerNameResolver INSTANCE;
  public final java.lang.String name$kotlin_logging(kotlin.jvm.functions.Function0<kotlin.Unit>);
  public final java.lang.String name$kotlin_logging(kotlin.reflect.KClass<?>);
  private final java.lang.String toCleanClassName(java.lang.String);
}
```

`KLoggerNameResolver.name$kotlin_logging(Function0<Unit>)` -- the name-resolution mechanism behind
`KotlinLogging.logger {}` -- resolves the caller's name by inspecting the **lambda's own compiled class
name** (`func.javaClass`, stripped via `toCleanClassName`), confirmed by its own existing, plain,
non-reified signature. There is no reified call site anywhere in this library's public API as of 8.0.4,
confirming `91-RESEARCH.md`'s own finding by direct re-measurement rather than citation alone. This library
lands a genuine smoke-test PASS/PARTIAL on ordinary, non-reified grounds -- see "Smoke results" below.

## Derivation report

Verbatim from a fresh (`--rerun`) real run of
`the real jar derives and none of the logger-factory smoke call sites is skipped or refused`, against the
real, unmodified `kotlin-logging-jvm-8.0.4.jar` through the production `DerivedJarAssembler`:

```
[KotlinLoggingRealLibraryConsumerProofTest] Scala matrix leg: 3.9.0
[KotlinLoggingRealLibraryConsumerProofTest] lib jar: kotlin-logging-jvm-8.0.4.jar (via Gradle module cache)
[KotlinLoggingRealLibraryConsumerProofTest] siblings: [kotlin-stdlib-2.4.20.jar, annotations-13.0.jar]
[KotlinLoggingRealLibraryConsumerProofTest] derived jar: <tmp>/kotlin-logging-derived.jar
[KotlinLoggingRealLibraryConsumerProofTest] frontEndDiagnostics (52):
```

All 52 `frontEndDiagnostics` entries are `unresolved classifier on the classpath` /
`unresolved supertype classifier on the classpath` / `MemberKind.DELEGATION function, not a declared
member` entries against `org/slf4j/*`, `ch/qos/logback/classic/*`, and `module-info` -- every one of them
is the library's own bundled, out-of-scope SLF4J/Logback bridge package (confirmed zero SLF4J/Logback/JUL
transitive on this probe's resolved classpath per `89-RESOLUTION-EVIDENCE.md`), or the non-Kotlin
`module-info.class`. None touches the headline `KotlinLogging`/`KLogger`/`DirectLoggerFactory` surface.

```
[KotlinLoggingRealLibraryConsumerProofTest] skipped (2):
  kettle: expected io/github/oshai/kotlinlogging/internal/KLoggerHiddenExtensionsKt.throwingWithCompilerData$default(...), but that host declares no such member (the real $default method genuinely does not exist -- most likely an abstract member); skipped
  kettle: expected io/github/oshai/kotlinlogging/internal/KLoggerHiddenExtensionsKt.catchingWithCompilerData$default(...), but that host declares no such member (the real $default method genuinely does not exist -- most likely an abstract member); skipped
[KotlinLoggingRealLibraryConsumerProofTest] mapperUnsupported (4):
  function KotlinLoggingMDC.withLoggingContext: its vararg parameter 'pair' is not the last parameter; Scala 3 requires a repeated parameter to be last in its clause [unsupported construct; tracked as v1 representability limit]
  function KotlinLoggingAsyncMDC.withLoggingContextAsync: is a suspend function AND has a default-valued parameter [suspend function with a default-valued parameter; tracked as SUSPEND-02]
  function KotlinLoggingAsyncMDC.withLoggingContextAsync: its vararg parameter 'pair' is not the last parameter [unsupported construct; tracked as v1 representability limit]
  function KotlinLoggingAsyncMDC.withLoggingContextAsync: is a suspend function AND has a default-valued parameter [suspend function with a default-valued parameter; tracked as SUSPEND-02]
[KotlinLoggingRealLibraryConsumerProofTest] derived .tasty entries: [io/github/oshai/kotlinlogging/Appender.tasty, io/github/oshai/kotlinlogging/ConsoleOutputAppender.tasty, io/github/oshai/kotlinlogging/DefaultAppender$package.tasty, io/github/oshai/kotlinlogging/DefaultMessageFormatter.tasty, io/github/oshai/kotlinlogging/DelegatingKLogger.tasty, io/github/oshai/kotlinlogging/DirectLoggerFactory.tasty, io/github/oshai/kotlinlogging/Formatter.tasty, io/github/oshai/kotlinlogging/FormattingAppender.tasty, io/github/oshai/kotlinlogging/KLoggable.tasty, io/github/oshai/kotlinlogging/KLogger.tasty, io/github/oshai/kotlinlogging/KLoggerFactory.tasty, io/github/oshai/kotlinlogging/KLogging.tasty, io/github/oshai/kotlinlogging/KLoggingEvent.tasty, io/github/oshai/kotlinlogging/KLoggingEventBuilder.tasty, io/github/oshai/kotlinlogging/KMarkerFactory.tasty, io/github/oshai/kotlinlogging/KotlinLogging.tasty, io/github/oshai/kotlinlogging/KotlinLoggingConfiguration.tasty, io/github/oshai/kotlinlogging/KotlinLoggingMDC$package.tasty, io/github/oshai/kotlinlogging/Level.tasty, io/github/oshai/kotlinlogging/Levels.tasty, io/github/oshai/kotlinlogging/Marker.tasty, io/github/oshai/kotlinlogging/NamedKLogging.tasty, io/github/oshai/kotlinlogging/internal/KLoggerHiddenExtensions$package.tasty, io/github/oshai/kotlinlogging/internal/KLoggingClock$package.tasty, io/github/oshai/kotlinlogging/logback/LogbackExtensions$package.tasty, io/github/oshai/kotlinlogging/logback/internal/LogbackLoggerFactory.tasty, io/github/oshai/kotlinlogging/slf4j/Slf4jExtensions$package.tasty, io/github/oshai/kotlinlogging/slf4j/internal/Slf4jLogger.tasty]
```

Library-wide skip count: 2. Library-wide `mapperUnsupported` count: 4. Neither entry touches any
smoke-test call site (confirmed by the call-site gate below); per `89-ACCEPTANCE-TEMPLATE.md` §5, a
non-empty library-wide skip list is not itself a failure.

`KotlinLogging.tasty` and `DirectLoggerFactory.tasty` are present among the derived entries, confirming the
headline companion/object entry point and the no-backend fallback both derived cleanly.

## Call-site gate

`the real jar derives and none of the logger-factory smoke call sites is skipped or refused` asserts none
of `logger`, `getName`, `isInfoEnabled` (every member the smoke probes below call) appears in `d.skipped`,
rendered `d.mapperUnsupported`, or `d.frontEndDiagnostics` -- the last one scoped by its own declaration
OWNER/location, excluding the out-of-scope SLF4J/Logback/JUL bridge files (Slf4jMarker's own delegated
`getName`, forwarding to `org.slf4j.Marker`, shares the bare term `getName` with `KLogger.getName`
without being the same declaration; its `location` field, `Slf4jMarker.kt`, disambiguates it). PASSED.

## Smoke results

Both representative objects go through the real `KotlinLogging` object -- a real Kotlin `object`
(confirmed `public static final KotlinLogging INSTANCE`), satisfying the floor's companion/module-facade
entry-point item. Category exercised: `companion/object factory`. Each probe's `|`-joined Scala return
value is split into one labelled `assertEquals` per segment, 6 total, under the scaling-rule cap of 10.

A real, independent, Kettle-free measurement (plain `javac`/`java` against the same two cached jars, zero
Scala/Kettle involvement) first found that calling `KotlinLogging.logger(...)` crashes with
`java.lang.NoClassDefFoundError: org/slf4j/LoggerFactory`: this probe's resolved classpath carries zero
SLF4J/Logback/JUL provider (confirmed in `89-RESOLUTION-EVIDENCE.md`), but the library's own internal
`KotlinLoggingConfiguration.detectLogger()` auto-detection logic unconditionally selects
`Slf4jLoggerFactory` whenever no override is set, rather than verifying the real `org.slf4j.Logger` class
is actually present -- a genuine real-library behavior, independent of Kettle, not a Kettle derivation
issue. Both probes below force the library's own documented `kotlin-logging-to-direct` JVM system
property (confirmed via `javap -c` on `KotlinLoggingConfiguration.detectLogger()`) before calling
`KotlinLogging.logger(...)`, routing through the no-backend `DirectLoggerFactory` fallback that
`89-RESEARCH.md`/this plan's own scope note calls the correct in-scope surface -- confirmed via the same
independent plain-Java measurement before being trusted in a value assertion.

| Probe | Expected | Actual | Result (PASS / PINNED-GAP) |
|---|---|---|---|
| NamedProbe segment 1 (`log.name`) | `kettle.wave2.named` | `kettle.wave2.named` | PASS |
| NamedProbe segment 2 (`!log.name.isBlank`) | `true` | `true` | PASS |
| NamedProbe segment 3 (`log.isInfoEnabled(null)`) | `true` (measured via independent plain-Java probe against the real jar, no-backend direct path) | `true` | PASS |
| LambdaProbe segment 1 (`log2.name`) | `kettle.consumer.kotlinlogging.LambdaProbe` (the lambda's own enclosing compiled Scala object, measured, not predicted) | `kettle.consumer.kotlinlogging.LambdaProbe` | PASS |
| LambdaProbe segment 2 (`log2.name != log1.name`) | `true` | `true` | PASS |
| LambdaProbe segment 3 (`!log2.name.isBlank`) | `true` | `true` | PASS |

6/6 planned assertions pass. `KOTLIN-LOGGING-E2E-NAMED: kettle.wave2.named|true|true`.
`KOTLIN-LOGGING-E2E-LAMBDA: kettle.consumer.kotlinlogging.LambdaProbe|true|true`.

## Gaps found

- **Found incidentally while building the two probes above, not one of this plan's own planned call
  sites.** `io.github.oshai.kotlinlogging.KotlinLoggingConfiguration` is a real Kotlin `object` exposing a
  mutable `var loggerFactory: KLoggerFactory`. Reading it (`KotlinLoggingConfiguration.loggerFactory`)
  compiles and runs cleanly against the real derived jar. ASSIGNING it
  (`KotlinLoggingConfiguration.loggerFactory = DirectLoggerFactory`) from a real Scala 3 consumer crashes
  `scalac` itself with an internal compiler assertion --
  `java.lang.AssertionError: assertion failed: setter loggerFactory_= entered in object
  KotlinLoggingConfiguration at undeclared phase getters`, wrapped in a
  `java.lang.reflect.InvocationTargetException` -- escaping straight out of compilation, never surfacing as
  a plain `-Werror` diagnostic. Pinned as `SetterGapProbe` (`assertThrows` on the exact exception class and
  the exact measured message fragment), per this milestone's scope override: disclosed, not fixed. Neither
  smoke probe above needs this setter at all -- both use the library's own `kotlin-logging-to-direct`
  system property instead, so this gap does not block either planned assertion.

## Evidence row

| Library | Verdict | Assertions planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per failure | Underived siblings |
|---|---|---|---|---|---|---|---|
| kotlin-logging-jvm 8.0.4 | PARTIAL | 6/6 | companion/object factory | 2 | 0 | n/a (no failure at any planned call site) | `kotlin-stdlib-2.4.20.jar`, `annotations-13.0.jar` |

The one incidentally-found gap (a `scalac` internal-compiler-assertion crash assigning
`KotlinLoggingConfiguration.loggerFactory`, taxonomy 3 -- "compiles but throws/misbehaves," here at
compile time rather than runtime) is outside this plan's own 6 planned assertions and does not touch
either smoke probe's own call site; it is recorded here, pinned as `SetterGapProbe`, and disclosed to
`docs/FEATURE_PARITY.md` by the closing plan rather than fixed inline.

KOTLIN-LOGGING-VERDICT: PARTIAL
