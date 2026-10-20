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
