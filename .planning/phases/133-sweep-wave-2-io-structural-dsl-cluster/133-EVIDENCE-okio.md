# okio evidence

Library: `com.squareup.okio:okio-jvm:3.18.2` (probe `okioProbe`, system property `kettle.okioJvm.files`)
Headline jar (exact filename match): `okio-jvm-3.18.2.jar`
Test: `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/OkioRealLibraryConsumerProofTest.kt`
Scala leg: 3.9.0, the only leg (`kettleScalaLtsVersion` == `kettleScalaLatestVersion`), so no `-PscalaTestVersion` flag
Measured: 2026-11-09, in a detached worktree at `57ad9676` with only this test file added

## Measured call shapes

`javap -p` was re-run against the cached jar
(`~/.gradle/caches/modules-2/files-2.1/com.squareup.okio/okio-jvm/3.18.2/4cd37b59c55955e8706a9fd09e22a903efb47641/okio-jvm-3.18.2.jar`).
Filtered to the members the probes touch, in this order: `okio.Buffer`, `okio.ByteString`,
`okio.ByteString$Companion`, `okio.Okio__OkioKt`.

```
  public okio.Buffer();
  public final long size();
  public okio.Buffer getBuffer();
  public byte readByte() throws java.io.EOFException;
  public java.lang.String readUtf8();
  public java.lang.String readUtf8(long) throws java.io.EOFException;
  public okio.Buffer writeUtf8(java.lang.String);
  public okio.Buffer writeUtf8(java.lang.String, int, int);
  public okio.Buffer writeUtf8CodePoint(int);
  public okio.Buffer writeByte(int);
  public okio.BufferedSink writeUtf8(java.lang.String);
  public okio.BufferedSink writeUtf8(java.lang.String, int, int);
  public okio.BufferedSink writeUtf8CodePoint(int);
  public okio.BufferedSink writeByte(int);

  public static final okio.ByteString$Companion Companion;
  public static final okio.ByteString EMPTY;
  public java.lang.String utf8();
  public final int size();
  public int getSize$okio();

  public final okio.ByteString of(byte...);
  public final okio.ByteString of(byte[], int, int);
  public final okio.ByteString of(java.nio.ByteBuffer);
  public final okio.ByteString encodeUtf8(java.lang.String);
  public final okio.ByteString decodeHex(java.lang.String);
  public final okio.ByteString decodeHex(java.lang.String, boolean);
  public final okio.ByteString -deprecated_decodeHex(java.lang.String);
  public final okio.ByteString -deprecated_encodeUtf8(java.lang.String);

  public static final okio.BufferedSource buffer(okio.Source);
  public static final okio.BufferedSink buffer(okio.Sink);
  public static final <T extends java.io.Closeable, R> R use(T, kotlin.jvm.functions.Function1<? super T, ? extends R>);
```

The output matches the plan's cited signatures exactly. Measured details the plan did not cite:
- `ByteString.size` compiles to `public final int size()` plus an internal-mangled `public int getSize$okio()`.
  There is no plain `getSize()`. This is the shape behind the `okio/ByteString ... ([size])` runtime-backing
  skip below.
- `Buffer` implements `BufferedSource`, `BufferedSink`, `Cloneable` and `ByteChannel`, so it satisfies
  `use<T : Closeable, R>`.
- `use` is a real compiled static method (not `inline`), so it is not reified.

## Derivation report

Verbatim from the gate test's `--rerun` output (JUnit XML system-out):

```
[OkioRealLibraryConsumerProofTest] Scala matrix leg: 3.9.0
[OkioRealLibraryConsumerProofTest] lib jar: /Users/bartlomiejkozak/.gradle/caches/modules-2/files-2.1/com.squareup.okio/okio-jvm/3.18.2/4cd37b59c55955e8706a9fd09e22a903efb47641/okio-jvm-3.18.2.jar
[OkioRealLibraryConsumerProofTest] siblings: [/Users/bartlomiejkozak/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-stdlib/2.5.0-Beta2/52dead84884dec9e445c353759d08cc2ccf496fd/kotlin-stdlib-2.5.0-Beta2.jar, /Users/bartlomiejkozak/.gradle/caches/modules-2/files-2.1/org.jetbrains/annotations/13.0/919f0dfe192fb4e063e7dacadee7f8bb9a2672a9/annotations-13.0.jar]
[OkioRealLibraryConsumerProofTest] derived jar: /var/folders/09/pbm5hfrs7nv_rrjgm6rt3ws40000gn/T/junit-3302577626114865306/okio-derived.jar
[OkioRealLibraryConsumerProofTest] frontEndDiagnostics (14):
  MetadataDiagnostic(subject=kotlin/Cloneable, reason=unresolved supertype classifier on the classpath, location=Buffer.kt)
  MetadataDiagnostic(subject=kotlin/Comparable, reason=unresolved supertype classifier on the classpath, location=ByteString.kt)
  MetadataDiagnostic(subject=okio/ExperimentalFileSystem, reason=out of scope: ANNOTATION_CLASS/ENUM_ENTRY, location=ExperimentalFileSystem.kt)
  MetadataDiagnostic(subject=okio/ExperimentalFileSystem, reason=unhandled ClassKind ANNOTATION_CLASS, location=ExperimentalFileSystem.kt)
  MetadataDiagnostic(subject=intCount, reason=extension property (has a receiver type) is not representable here, location=Options.kt)
  MetadataDiagnostic(subject=kotlin/Comparable, reason=unresolved supertype classifier on the classpath, location=Path.kt)
  MetadataDiagnostic(subject=SYSTEM, reason=extension property (has a receiver type) is not representable here, location=FileSystem.System.kt)
  MetadataDiagnostic(subject=indexOfLastSlash, reason=extension property (has a receiver type) is not representable here, location=Path.kt)
  MetadataDiagnostic(subject=slash, reason=extension property (has a receiver type) is not representable here, location=Path.kt)
  MetadataDiagnostic(subject=hex, reason=extension property (has a receiver type) is not representable here, location=ZipFiles.kt)
  MetadataDiagnostic(subject=isAndroidGetsocknameError, reason=extension property (has a receiver type) is not representable here, location=-JavaIo.kt)
  MetadataDiagnostic(subject=isSurrogate, reason=extension property (has a receiver type) is not representable here, location=-Utf16.kt)
  MetadataDiagnostic(subject=isHighSurrogate, reason=extension property (has a receiver type) is not representable here, location=-Utf16.kt)
  MetadataDiagnostic(subject=isLowSurrogate, reason=extension property (has a receiver type) is not representable here, location=-Utf16.kt)
[OkioRealLibraryConsumerProofTest] skipped (3):
  kettle: okio/ByteString has none of its expected fields or getter methods ([size]); runtime backing skipped
  kettle: okio/HashingSink has none of its expected fields or getter methods ([hash]); runtime backing skipped
  kettle: okio/HashingSource has none of its expected fields or getter methods ([hash]); runtime backing skipped
[OkioRealLibraryConsumerProofTest] mapperUnsupported (22):
  function okio.Buffer.copyTo: omitting its defaulted parameter would produce the JVM signature copyTo(Lokio/Buffer;J), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at Buffer.kt] [default argument; tracked as FIDELITY-01]
  sealed interface okio.BufferedSink: its subclass okio.RealBufferedSink cannot itself be mapped to Scala 3 (okio.RealBufferedSink is not public); a Scala 3 consumer must never see a sealed hierarchy whose @Child points at a declaration Kettle does not emit, so it is emitted as an ordinary open type instead [at BufferedSink.kt] [sealed hierarchy with an unemittable child; tracked as SEALED-01]
  sealed interface okio.BufferedSource: its subclass okio.RealBufferedSource cannot itself be mapped to Scala 3 (okio.RealBufferedSource is not public); a Scala 3 consumer must never see a sealed hierarchy whose @Child points at a declaration Kettle does not emit, so it is emitted as an ordinary open type instead [at BufferedSource.kt] [sealed hierarchy with an unemittable child; tracked as SEALED-01]
  function okio.Companion.of: its vararg parameter 'data' has a JVM-primitive element type; only reference element types are supported [at ByteString.kt] [unsupported construct; tracked as v1 representability limit]
  function okio.FileSystem.listRecursively: omitting its defaulted parameter would produce the JVM signature listRecursively(Lokio/Path;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at FileSystem.kt] [default argument; tracked as FIDELITY-01]
  function okio.FileSystem.openReadWrite: omitting its defaulted parameter would produce the JVM signature openReadWrite(Lokio/Path;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at FileSystem.kt] [default argument; tracked as FIDELITY-01]
  function okio.FileSystem.sink: omitting its defaulted parameter would produce the JVM signature sink(Lokio/Path;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at FileSystem.kt] [default argument; tracked as FIDELITY-01]
  function okio.FileSystem.appendingSink: omitting its defaulted parameter would produce the JVM signature appendingSink(Lokio/Path;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at FileSystem.kt] [default argument; tracked as FIDELITY-01]
  function okio.FileSystem.createDirectory: omitting its defaulted parameter would produce the JVM signature createDirectory(Lokio/Path;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at FileSystem.kt] [default argument; tracked as FIDELITY-01]
  function okio.FileSystem.createDirectories: omitting its defaulted parameter would produce the JVM signature createDirectories(Lokio/Path;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at FileSystem.kt] [default argument; tracked as FIDELITY-01]
  function okio.FileSystem.delete: omitting its defaulted parameter would produce the JVM signature delete(Lokio/Path;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at FileSystem.kt] [default argument; tracked as FIDELITY-01]
  function okio.FileSystem.deleteRecursively: omitting its defaulted parameter would produce the JVM signature deleteRecursively(Lokio/Path;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at FileSystem.kt] [default argument; tracked as FIDELITY-01]
  function okio.Path.resolve: omitting its defaulted parameter would produce the JVM signature resolve(Ljava/lang/String;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at Path.kt] [default argument; tracked as FIDELITY-01]
  function okio.Path.resolve: omitting its defaulted parameter would produce the JVM signature resolve(Lokio/ByteString;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at Path.kt] [default argument; tracked as FIDELITY-01]
  function okio.Path.resolve: omitting its defaulted parameter would produce the JVM signature resolve(Lokio/Path;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at Path.kt] [default argument; tracked as FIDELITY-01]
  function Unsigned.writeUByte: takes or returns a @JvmInline value class AND returns a type parameter; whether the returned value class is boxed depends on the call site's type argument [at Unsigned.kt] [@JvmInline value class; tracked as FUTURE-05]
  function Unsigned.writeUShort: takes or returns a @JvmInline value class AND returns a type parameter; whether the returned value class is boxed depends on the call site's type argument [at Unsigned.kt] [@JvmInline value class; tracked as FUTURE-05]
  function Unsigned.writeUShortLe: takes or returns a @JvmInline value class AND returns a type parameter; whether the returned value class is boxed depends on the call site's type argument [at Unsigned.kt] [@JvmInline value class; tracked as FUTURE-05]
  function Unsigned.writeUInt: takes or returns a @JvmInline value class AND returns a type parameter; whether the returned value class is boxed depends on the call site's type argument [at Unsigned.kt] [@JvmInline value class; tracked as FUTURE-05]
  function Unsigned.writeUIntLe: takes or returns a @JvmInline value class AND returns a type parameter; whether the returned value class is boxed depends on the call site's type argument [at Unsigned.kt] [@JvmInline value class; tracked as FUTURE-05]
  function Unsigned.writeULong: takes or returns a @JvmInline value class AND returns a type parameter; whether the returned value class is boxed depends on the call site's type argument [at Unsigned.kt] [@JvmInline value class; tracked as FUTURE-05]
  function Unsigned.writeULongLe: takes or returns a @JvmInline value class AND returns a type parameter; whether the returned value class is boxed depends on the call site's type argument [at Unsigned.kt] [@JvmInline value class; tracked as FUTURE-05]
[OkioRealLibraryConsumerProofTest] derived .tasty entries: [okio/-DeprecatedOkio.tasty, okio/-DeprecatedUtf8.tasty, okio/AsyncTimeout.tasty, okio/Buffer.tasty, okio/BufferedSink.tasty, okio/BufferedSource.tasty, okio/ByteString.tasty, okio/CipherSink.tasty, okio/CipherSource.tasty, okio/DeflaterSink$package.tasty, okio/DeflaterSink.tasty, okio/DeprecatedUpgrade$package.tasty, okio/FileHandle.tasty, okio/FileMetadata.tasty, okio/FileSystem.tasty, okio/ForwardingFileSystem.tasty, okio/ForwardingSink.tasty, okio/ForwardingSource.tasty, okio/ForwardingTimeout.tasty, okio/GzipSink$package.tasty, okio/GzipSink.tasty, okio/GzipSource.tasty, okio/HashingSink.tasty, okio/HashingSource.tasty, okio/InflaterSource$package.tasty, okio/InflaterSource.tasty, okio/Okio$package.tasty, okio/Options.tasty, okio/Path.tasty, okio/Pipe.tasty, okio/Sink.tasty, okio/Socket.tasty, okio/Source.tasty, okio/Throttler.tasty, okio/Timeout.tasty, okio/TypedOptions.tasty, okio/Unsigned$package.tasty, okio/Utf8$package.tasty, okio/_JvmPlatform$package.tasty]

OKIO-SKIPPED: 3
  kettle: okio/ByteString has none of its expected fields or getter methods ([size]); runtime backing skipped
  kettle: okio/HashingSink has none of its expected fields or getter methods ([hash]); runtime backing skipped
  kettle: okio/HashingSource has none of its expected fields or getter methods ([hash]); runtime backing skipped
OKIO-UNSUPPORTED: 22
  function okio.Buffer.copyTo: omitting its defaulted parameter would produce the JVM signature copyTo(Lokio/Buffer;J), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at Buffer.kt] [default argument; tracked as FIDELITY-01]
  sealed interface okio.BufferedSink: its subclass okio.RealBufferedSink cannot itself be mapped to Scala 3 (okio.RealBufferedSink is not public); a Scala 3 consumer must never see a sealed hierarchy whose @Child points at a declaration Kettle does not emit, so it is emitted as an ordinary open type instead [at BufferedSink.kt] [sealed hierarchy with an unemittable child; tracked as SEALED-01]
  sealed interface okio.BufferedSource: its subclass okio.RealBufferedSource cannot itself be mapped to Scala 3 (okio.RealBufferedSource is not public); a Scala 3 consumer must never see a sealed hierarchy whose @Child points at a declaration Kettle does not emit, so it is emitted as an ordinary open type instead [at BufferedSource.kt] [sealed hierarchy with an unemittable child; tracked as SEALED-01]
  function okio.Companion.of: its vararg parameter 'data' has a JVM-primitive element type; only reference element types are supported [at ByteString.kt] [unsupported construct; tracked as v1 representability limit]
  function okio.FileSystem.listRecursively: omitting its defaulted parameter would produce the JVM signature listRecursively(Lokio/Path;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at FileSystem.kt] [default argument; tracked as FIDELITY-01]
  function okio.FileSystem.openReadWrite: omitting its defaulted parameter would produce the JVM signature openReadWrite(Lokio/Path;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at FileSystem.kt] [default argument; tracked as FIDELITY-01]
  function okio.FileSystem.sink: omitting its defaulted parameter would produce the JVM signature sink(Lokio/Path;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at FileSystem.kt] [default argument; tracked as FIDELITY-01]
  function okio.FileSystem.appendingSink: omitting its defaulted parameter would produce the JVM signature appendingSink(Lokio/Path;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at FileSystem.kt] [default argument; tracked as FIDELITY-01]
  function okio.FileSystem.createDirectory: omitting its defaulted parameter would produce the JVM signature createDirectory(Lokio/Path;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at FileSystem.kt] [default argument; tracked as FIDELITY-01]
  function okio.FileSystem.createDirectories: omitting its defaulted parameter would produce the JVM signature createDirectories(Lokio/Path;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at FileSystem.kt] [default argument; tracked as FIDELITY-01]
  function okio.FileSystem.delete: omitting its defaulted parameter would produce the JVM signature delete(Lokio/Path;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at FileSystem.kt] [default argument; tracked as FIDELITY-01]
  function okio.FileSystem.deleteRecursively: omitting its defaulted parameter would produce the JVM signature deleteRecursively(Lokio/Path;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at FileSystem.kt] [default argument; tracked as FIDELITY-01]
  function okio.Path.resolve: omitting its defaulted parameter would produce the JVM signature resolve(Ljava/lang/String;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at Path.kt] [default argument; tracked as FIDELITY-01]
  function okio.Path.resolve: omitting its defaulted parameter would produce the JVM signature resolve(Lokio/ByteString;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at Path.kt] [default argument; tracked as FIDELITY-01]
  function okio.Path.resolve: omitting its defaulted parameter would produce the JVM signature resolve(Lokio/Path;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at Path.kt] [default argument; tracked as FIDELITY-01]
  function Unsigned.writeUByte: takes or returns a @JvmInline value class AND returns a type parameter; whether the returned value class is boxed depends on the call site's type argument [at Unsigned.kt] [@JvmInline value class; tracked as FUTURE-05]
  function Unsigned.writeUShort: takes or returns a @JvmInline value class AND returns a type parameter; whether the returned value class is boxed depends on the call site's type argument [at Unsigned.kt] [@JvmInline value class; tracked as FUTURE-05]
  function Unsigned.writeUShortLe: takes or returns a @JvmInline value class AND returns a type parameter; whether the returned value class is boxed depends on the call site's type argument [at Unsigned.kt] [@JvmInline value class; tracked as FUTURE-05]
  function Unsigned.writeUInt: takes or returns a @JvmInline value class AND returns a type parameter; whether the returned value class is boxed depends on the call site's type argument [at Unsigned.kt] [@JvmInline value class; tracked as FUTURE-05]
  function Unsigned.writeUIntLe: takes or returns a @JvmInline value class AND returns a type parameter; whether the returned value class is boxed depends on the call site's type argument [at Unsigned.kt] [@JvmInline value class; tracked as FUTURE-05]
  function Unsigned.writeULong: takes or returns a @JvmInline value class AND returns a type parameter; whether the returned value class is boxed depends on the call site's type argument [at Unsigned.kt] [@JvmInline value class; tracked as FUTURE-05]
  function Unsigned.writeULongLe: takes or returns a @JvmInline value class AND returns a type parameter; whether the returned value class is boxed depends on the call site's type argument [at Unsigned.kt] [@JvmInline value class; tracked as FUTURE-05]
```

Siblings (classpath only, never derived): `kotlin-stdlib-2.5.0-Beta2.jar` (denylisted) and `annotations-13.0.jar`
(plain Java, no `@Metadata`). There are **no underived Kotlin-`@Metadata` siblings**, which matches
`131-ACCEPTANCE-TEMPLATE.md`.

## Call-site gate

`the real jar derives and none of the buffer or byte-string smoke call sites is skipped or refused`: PASSED.

- Derivation: no whole-jar abort. `assemble` returned a report with 14 `frontEndDiagnostics`, 3 `skipped` and
  22 `mapperUnsupported` entries.
- `skipped`: no entry for `okio/Buffer` or `okio/Okio__OkioKt`. One entry does touch a class the probes use:
  `kettle: okio/ByteString has none of its expected fields or getter methods ([size]); runtime backing skipped`.
  The real accessor is `size()`/`getSize$okio()`, not `getSize()`. The probes still read `ByteString.size`
  through the derived jar and get the correct value back (`EncodeProbe` returns `4`; see Smoke results).
  This is recorded as a call-site-adjacent skip that does not break the call. It is not a failed assertion.
- `mapperUnsupported`: none of `okio.Buffer.{<init>,size,writeUtf8,readUtf8,writeByte,readByte}`,
  `okio.Companion.encodeUtf8`, `okio.ByteString.{utf8,size}` or `Okio.use` appears. **One planned call site
  is refused:**
  `function okio.Companion.of: its vararg parameter 'data' has a JVM-primitive element type; only reference element types are supported [at ByteString.kt] [unsupported construct; tracked as v1 representability limit]`.
  The gate pins this as a tripwire (`assertTrue(d.mapperUnsupported.any { declarationName == "okio.Companion.of" && reason contains "...JVM-primitive element type" })`).
- `frontEndDiagnostics`: no `subject` equals any probed member name. All 14 entries are unrelated: extension
  properties, annotation classes, and `kotlin/Cloneable`/`kotlin/Comparable` supertypes that did not resolve.
- Harness note: the template's `declarationNameOf(render())` comparison can never match a
  `mapperUnsupported` entry. `render()` starts with the declaration kind (`function ...`), so it always yields
  `"function"`. This gate compares `UnsupportedFeature.declarationName` directly instead. Without that change,
  the `okio.Companion.of` refusal would have passed the gate silently, as it did on the first measured run.

## Smoke results

Each probe is its own `@Test`. Each one derives into its own `@TempDir`, compiles a Scala 3 source with
`-Werror` against `[derived jar] + siblings`, and runs `run` on a real JVM via `ConsumerJarOracle.run`.
Measured values come from the `OKIO-E2E-<n>` lines of the final `--rerun`.

| # | Probe | Call | Expected | Actual | Result |
|---|---|---|---|---|---|
| 1 | A `BufferProbe` | `new Buffer(); writeUtf8("hello"); b.size` | `5` | `5` | PASS |
| 2 | A `BufferProbe` | `b.readUtf8()` | `hello` | `hello` | PASS |
| 3 | B `ByteProbe` | `writeByte(65); readByte().toInt` | `65` | `65` | PASS |
| 4 | C `VarargProbe` | `ByteString.of(72, 73).utf8()` | `HI` | does not compile: `[E134] None of the overloaded alternatives of method of in object ByteString ... match arguments ((72 : Int), (73 : Int))` | PINNED-GAP |
| 5 | C `VarargProbe` | `ByteString.of(72, 73).size` | `2` | same compile failure | PINNED-GAP |
| 6 | D `EncodeProbe` | `ByteString.encodeUtf8("test").utf8()` | `test` | `test` | PASS |
| 7 | D `EncodeProbe` | `ByteString.encodeUtf8("test").size` | `4` | `4` | PASS |
| 8 | E `UseProbe` | `import okio.use; b3.use(b => { b.writeUtf8("x"); "done" })` | `done` | `done` | PASS |

The plan budgeted 7 assertions, but its own probe list A-E adds up to 8 (A 2 + B 1 + C 2 + D 2 + E 1). The table
lists all 8, so nothing is dropped. Planned/passed is reported as **6/8**. The 2 pinned rows are one tripwire
pair in the test: `assertFalse(result.success)` plus `result.output.contains("None of the overloaded
alternatives of method of in object ByteString")`.

Measured call spellings:
- `Buffer` needs `new Buffer()`.
- Companion members are called directly on the class (`ByteString.encodeUtf8`).
- `Buffer.size`/`ByteString.size` are read without parens.
- The top-level generic extension resolves through `import okio.use` with extension-call syntax. The real
  facade name `Okio__OkioKt` never appears in consumer source.

The derived `ByteString` object's `of` overload set, as scalac printed it, is `(Array[Byte], Int, Int)`, the
extension forms `(self: Array[Byte])(Int, Int)` and `(self: ByteBuffer)()`, and `(ByteBuffer)`. The
`of(vararg data: Byte)` overload is absent entirely.

## Gaps found

- **Taxonomy 2 (derivation skip/refuse at a smoke-test call site).** Call site: `ByteString.Companion.of(vararg data: Byte)`.
  Declaration as Kettle names it: `okio.Companion.of`.
  - Verbatim mapper entry: `function okio.Companion.of: its vararg parameter 'data' has a JVM-primitive element type; only reference element types are supported [at ByteString.kt] [unsupported construct; tracked as v1 representability limit]`.
  - Consumer-side result: `[E134] Type Error ... None of the overloaded alternatives of method of in object ByteString ... match arguments ((72 : Int), (73 : Int))`.
  - Mechanism hypothesis: Kettle derives Kotlin `vararg` as a Scala repeated parameter, which erases to
    `scala.collection.immutable.Seq`. A forwarder then has to unpack that into the real JVM array. For a
    primitive element type, that means unboxing into `byte[]`, which the mapper does not support yet, so it
    drops the overload instead of emitting a broken one.
  - No fix was attempted (Thread A scope override). The refusal already exists in Kettle as a tracked
    representability limit; Okio is its first measured hit on a real published library.
- Non-failing observation, not a gap against any assertion:
  - `kettle: okio/ByteString has none of its expected fields or getter methods ([size]); runtime backing skipped`.
  - The real accessors are `size()` and `getSize$okio()`.
  - Assertions 5 and 7 read `ByteString.size` and row 7 returns the correct `4`, so the call works despite
    the skip.
  - Hand-off note for the closing plan: decide whether this belongs in the Known-gaps list or only in this
    evidence.

## Evidence row

| Library | Verdict | Assertions planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per failure | Underived siblings |
|---|---|---|---|---|---|---|---|
| `okio-jvm:3.18.2` | PARTIAL | 8/6 (plan text said 7; its own A-E list sums to 8) | companion/object factory (`ByteString.Companion.encodeUtf8`, PASS); generics (`use<T : Closeable, R>`, PASS); vararg (`ByteString.Companion.of(vararg Byte)`, PINNED-GAP) | 3 `skipped` + 22 `mapperUnsupported` (+14 `frontEndDiagnostics`) | 1 refuse: `okio.Companion.of` (mapperUnsupported); 1 non-blocking skip touching `okio/ByteString` (`[size]` runtime backing) | `okio.Companion.of`: 2 | none with Kotlin `@Metadata` (`kotlin-stdlib-2.5.0-Beta2.jar` denylisted; `annotations-13.0.jar` plain Java) |

OKIO-VERDICT: PARTIAL
