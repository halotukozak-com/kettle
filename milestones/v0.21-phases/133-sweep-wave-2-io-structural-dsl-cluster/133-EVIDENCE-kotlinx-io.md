# kotlinx-io-core evidence

Candidate: `org.jetbrains.kotlinx:kotlinx-io-core-jvm:0.9.2` (COMMUNITY2-09). Probe: `kotlinxIoCoreProbe` /
`kettle.kotlinxIoCoreJvm.files`. Headline jar selected by exact filename `kotlinx-io-core-jvm-0.9.2.jar`.

## Measured call shapes

Re-measured directly (`javap -p`) against
`~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlinx/kotlinx-io-core-jvm/0.9.2/7a87a38ad07c476237379ed0cfa6c70ee102f1a6/kotlinx-io-core-jvm-0.9.2.jar`,
confirming the plan's cited signatures exactly:

```
=== kotlinx.io.Buffer ===
public final class kotlinx.io.Buffer implements kotlinx.io.Source,kotlinx.io.Sink {
  public kotlinx.io.Buffer();
  public final long getSize();
  public boolean exhausted();
  public byte readByte();
  public final byte get(long);
  public final kotlinx.io.Buffer copy();
  public void writeByte(byte);
  ...
}

=== kotlinx.io.Utf8Kt ===
public final class kotlinx.io.Utf8Kt {
  public static final void writeString(kotlinx.io.Sink, java.lang.String, int, int);
  public static void writeString$default(kotlinx.io.Sink, java.lang.String, int, int, int, java.lang.Object);
  public static final void writeString(kotlinx.io.Sink, java.lang.CharSequence, int, int);
  public static final java.lang.String readString(kotlinx.io.Source);
  public static final java.lang.String readString(kotlinx.io.Buffer);
  public static final java.lang.String readString(kotlinx.io.Source, long);
  public static final java.lang.String readLineStrict(kotlinx.io.Source, long);
  public static java.lang.String readLineStrict$default(kotlinx.io.Source, long, int, java.lang.Object);
  ...
}

=== kotlinx.io.CoreKt ===
public final class kotlinx.io.CoreKt {
  public static final kotlinx.io.Source buffered(kotlinx.io.RawSource);
  public static final kotlinx.io.Sink buffered(kotlinx.io.RawSink);
  public static final kotlinx.io.RawSink discardingSink();
}
```

`Buffer.get(long)` is confirmed as the real genuine `operator fun get` indexed-access operator overload per
the plan's own research citation. No `inline fun <reified T>` found on `Buffer`/`Utf8Kt`/`CoreKt`.

Kettle's own operator alias table (`KotlinToScala3Mapper.OPERATOR_ALIAS_MAP`) maps a Kotlin `operator fun
get` to the Scala 3 fixed indexed-access name `apply` — the real exercised call site is Scala apply-sugar
(`buf(i)`), not a literal `.get(i)` call. Kotlin property getters (`getSize()`) map to the plain Scala
property name (`.size`), confirmed by the project's existing convention
(`KotlinxSerializationJsonRealLibraryConsumerProofTest`'s own `obj.size` call against `JsonObject.getSize`).

## Derivation report

Verbatim `system-out` from the Task 1 gate test (`./gradlew :kettle-testkit:test --tests
"*KotlinxIoCoreRealLibraryConsumerProofTest*" --rerun`, run in an isolated detached worktree):

```
[KotlinxIoCoreRealLibraryConsumerProofTest] Scala matrix leg: 3.9.0
[KotlinxIoCoreRealLibraryConsumerProofTest] lib jar: .../kotlinx-io-core-jvm-0.9.2.jar
[KotlinxIoCoreRealLibraryConsumerProofTest] siblings: [kotlinx-io-bytestring-jvm-0.9.2.jar, kotlin-stdlib-2.5.0-Beta2.jar, annotations-13.0.jar]
[KotlinxIoCoreRealLibraryConsumerProofTest] derived jar: .../kotlinx-io-derived.jar
[KotlinxIoCoreRealLibraryConsumerProofTest] frontEndDiagnostics (9):
  MetadataDiagnostic(subject=META-INF/versions/9/module-info, reason=no @kotlin.Metadata -- stripped, obfuscated or not Kotlin, location=<unknown>)
  MetadataDiagnostic(subject=kotlinx/io/DelicateIoApi, reason=out of scope: ANNOTATION_CLASS/ENUM_ENTRY, location=Annotations.kt)
  MetadataDiagnostic(subject=kotlinx/io/DelicateIoApi, reason=unhandled ClassKind ANNOTATION_CLASS, location=Annotations.kt)
  MetadataDiagnostic(subject=kotlinx/io/InternalIoApi, reason=out of scope: ANNOTATION_CLASS/ENUM_ENTRY, location=Annotations.kt)
  MetadataDiagnostic(subject=kotlinx/io/InternalIoApi, reason=unhandled ClassKind ANNOTATION_CLASS, location=Annotations.kt)
  MetadataDiagnostic(subject=kotlinx/io/UnsafeIoApi, reason=out of scope: ANNOTATION_CLASS/ENUM_ENTRY, location=Annotations.kt)
  MetadataDiagnostic(subject=kotlinx/io/UnsafeIoApi, reason=unhandled ClassKind ANNOTATION_CLASS, location=Annotations.kt)
  MetadataDiagnostic(subject=kotlinx/io/files/AnimalSnifferIgnore, reason=out of scope: ANNOTATION_CLASS/ENUM_ENTRY, location=FileSystemJvm.kt)
  MetadataDiagnostic(subject=kotlinx/io/files/AnimalSnifferIgnore, reason=unhandled ClassKind ANNOTATION_CLASS, location=FileSystemJvm.kt)
[KotlinxIoCoreRealLibraryConsumerProofTest] skipped (0):
[KotlinxIoCoreRealLibraryConsumerProofTest] mapperUnsupported (3):
  sealed interface kotlinx.io.Sink: its subclass kotlinx.io.RealSink cannot itself be mapped to Scala 3 (kotlinx.io.RealSink is not public); a Scala 3 consumer must never see a sealed hierarchy whose @Child points at a declaration Kettle does not emit, so it is emitted as an ordinary open type instead [at Sink.kt] [sealed hierarchy with an unemittable child; tracked as SEALED-01]
  sealed interface kotlinx.io.Source: its subclass kotlinx.io.RealSource cannot itself be mapped to Scala 3 (kotlinx.io.RealSource is not public); a Scala 3 consumer must never see a sealed hierarchy whose @Child points at a declaration Kettle does not emit, so it is emitted as an ordinary open type instead [at Source.kt] [sealed hierarchy with an unemittable child; tracked as SEALED-01]
  sealed interface kotlinx.io.files.FileSystem: its subclass kotlinx.io.files.SystemFileSystemImpl cannot itself be mapped to Scala 3 (kotlinx.io.files.SystemFileSystemImpl is not public); a Scala 3 consumer must never see a sealed hierarchy whose @Child points at a declaration Kettle does not emit, so it is emitted as an ordinary open type instead [at FileSystem.kt] [sealed hierarchy with an unemittable child; tracked as SEALED-01]
[KotlinxIoCoreRealLibraryConsumerProofTest] derived .tasty entries: [kotlinx/io/Buffer.tasty, kotlinx/io/Buffers$package.tasty, kotlinx/io/BuffersJvm$package.tasty, kotlinx/io/ByteStrings$package.tasty, kotlinx/io/Core$package.tasty, kotlinx/io/JvmCore$package.tasty, kotlinx/io/RawSink.tasty, kotlinx/io/RawSource.tasty, kotlinx/io/Segment.tasty, kotlinx/io/Sink.tasty, kotlinx/io/Sinks$package.tasty, kotlinx/io/SinksJvm$package.tasty, kotlinx/io/Source.tasty, kotlinx/io/Sources$package.tasty, kotlinx/io/SourcesJvm$package.tasty, kotlinx/io/Utf8$package.tasty, kotlinx/io/_JvmPlatform$package.tasty, kotlinx/io/files/FileMetadata.tasty, kotlinx/io/files/FileSystem.tasty, kotlinx/io/files/FileSystemJvm$package.tasty, kotlinx/io/files/Path.tasty, kotlinx/io/files/Paths$package.tasty, kotlinx/io/files/PathsJvm$package.tasty, kotlinx/io/unsafe/BufferIterationContext.tasty, kotlinx/io/unsafe/SegmentReadContext.tasty, kotlinx/io/unsafe/SegmentWriteContext.tasty, kotlinx/io/unsafe/UnsafeBufferOperations$package.tasty, kotlinx/io/unsafe/UnsafeBufferOperations.tasty, kotlinx/io/unsafe/UnsafeBufferOperationsJvm$package.tasty]

KOTLINX-IO-SKIPPED: 0
KOTLINX-IO-UNSUPPORTED: 3
  (same 3 sealed-hierarchy entries as above)
```

Siblings resolved: `kotlinx-io-bytestring-jvm-0.9.2.jar` (underived, classpath-only, never reached by this
probe's own headline call sites), `kotlin-stdlib-2.5.0-Beta2.jar` (denylisted), `annotations-13.0.jar`
(plain, non-metadata) — matches the plan's prediction exactly.

## Call-site gate

`skipped` is empty library-wide. The 3 `mapperUnsupported` entries are all the general sealed-hierarchy
limit (SEALED-01: a sealed `Source`/`Sink`/`FileSystem` interface whose own real subclass is non-public,
emitted as an ordinary open type instead of a sealed trait) — none of them name `Buffer`, `Utf8Kt`, or any
of this probe's own smoke call sites (`Buffer.<init>`, `Buffer.writeByte`, `Buffer.readByte`, `Buffer.get`,
`Buffer.exhausted`, `Buffer.getSize`, `Utf8Kt.writeString`, `Utf8Kt.readString`). The gate test
(`the real jar derives and none of the I-O-primitive smoke call sites is skipped or refused`) asserts this
explicitly and PASSED. Not a defect in this probe's own scope — `Source`/`Sink`/`FileSystem` are never
targeted as sealed constructs by this plan, only as plain interface types `Buffer` implements.

## Smoke results

Measured on a `--rerun` of all 4 test methods (isolated detached worktree, Scala 3.9.0 single leg). JUnit XML
`TEST-dev.kettle.testkit.consumer.KotlinxIoCoreRealLibraryConsumerProofTest.xml`: `tests="4"`, `failures="0"`,
`errors="0"`, timestamp `2026-11-09T10:47:20.167Z`. Every probe compiled under `-Werror` with empty compiler
output. Printed values: `KOTLINX-IO-E2E-1: 65|true`, `KOTLINX-IO-E2E-2: 10|2`, `KOTLINX-IO-E2E-3: hi`.

| Probe | Expected | Actual | Result (PASS / PINNED-GAP) |
|---|---|---|---|
| A.1 `ByteProbe`: `buf.readByte()` after `buf.writeByte(65)` | `65` | `65` | PASS |
| A.2 `ByteProbe`: `buf.exhausted()` after consuming that byte | `true` | `true` | PASS |
| B.1 `IndexProbe`: `buf2(0)` (real `operator fun get`, Scala apply-sugar over the `apply` alias) | `10` | `10` | PASS |
| B.2 `IndexProbe`: `buf2.size` after the peek (not consumed) | `2` | `2` | PASS |
| C.1 `Utf8Probe`: `buf3.readString()` after `buf3.writeString("hi", 0, 2)` (imported extension methods) | `hi` | `hi` | PASS |

The measured spellings were apply-sugar `buf2(0)` for the indexed-access operator, plus Scala 3 dot-syntax
over the imported `kotlinx.io.writeString`/`kotlinx.io.readString` extension methods. `writeString` is
called with all explicit arguments, so it does not rely on the `writeString$default` bridge.

Assertion count: there are 5 assertions, which is above the floor's base of 4. The fifth assertion (B.2,
the peek-does-not-consume size check) is not backed by any confirmed scaling-rule category. kotlinx-io's
headline API exposes none of the locked 9 categories at these call sites. The indexed-access operator it
exercises is a real construct but falls outside that set.

## Evidence row

| Library | Verdict | Assertions planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per failure | Underived siblings |
|---|---|---|---|---|---|---|---|
| `kotlinx-io-core-jvm:0.9.2` | FULL PASS | 5/5 | none of the locked 9-item set; additionally exercised: real indexed-access `operator fun get` (`Buffer`), top-level extension-function facade (`Utf8Kt`) | 0 (`skipped`); 3 `mapperUnsupported` (SEALED-01 on `Sink`/`Source`/`FileSystem`, not at any call site) | 0 | n/a | `kotlinx-io-bytestring-jvm-0.9.2.jar` (plus denylisted `kotlin-stdlib-2.5.0-Beta2.jar` and plain, non-metadata `annotations-13.0.jar`) |

KOTLINX-IO-VERDICT: FULL PASS
