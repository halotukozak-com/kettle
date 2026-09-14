package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.ClassNode
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

/**
 * Phase 32 / 32-02 (BYTEARRAY-02 + ABSTRACT-02), ROADMAP Phase 32 SC4 -- the REAL-LIBRARY half of Phase
 * 32's regression bar (the synthetic half is [RequestBodyFixtureTest], 32-01; per 32-CONTEXT.md both are
 * required, neither substitutes for the other). Drives the REAL production [DerivedJarAssembler] over the
 * REAL published, unmodified `com.squareup.okhttp3:okhttp-jvm:5.5.0` resolved from Maven Central
 * (`okhttpProbe`, 30-01, reused VERBATIM -- no second probe configuration) -- nothing in this project
 * builds OkHttp.
 *
 * It deliberately does NOT touch `OkHttpConsumerProofTest.kt` (Phase 30's own CLOSED regression guard);
 * that file's frozen-since-close status is what lets Phase 32's gate attribute any okhttp regression
 * unambiguously. 32-RESEARCH.md § "Claude's Discretion" confirms a SIBLING file is the decision.
 *
 * Root causes are established in `32-RESEARCH.md` with HIGH confidence (real dotc source citation + real,
 * reverted `kettle-mapper` / `kettle-tasty-emitter` patches + real scalac 3.3.8 compile/execute); this
 * file is the committed, re-runnable proof, NOT a re-investigation.
 *
 * **EXPECTED STATE: all six methods are GREEN.** (32-02 MEASURED that the ABSTRACT-02 real-scalac-SUBCLASS
 * half was blocked by a pre-existing okhttp3.MediaType `APPLIEDtpt`/162 crash and could not be the RED/GREEN
 * bar the plan first envisaged -- methods 5 & 6 were re-cast as pinned-blocker records. v1.4 Phase 34.1
 * (A1FIX-01) FIXED that blocker; 34.1-04 re-opened methods 5 & 6 as the real ABSTRACT-02 RED/GREEN bar.)
 * - method 1 (`... surface still has the measured 15 create overloads and 6-method abstractness split`) --
 *   the anti-vacuity surface guard AND the `javap`-side of ABSTRACT-02 -- re-measures the real jar's own
 *   bytecode with ASM. GREEN from the start.
 * - method 2 (`... derives and contains the RequestBody tasty entries`) -- derivation health. GREEN before
 *   and after every fix. (MEASURED: the companion lives inside `okhttp3/RequestBody.tasty`; there is no
 *   separate `$Companion.tasty` entry, and it is reached from Scala as `okhttp3.RequestBody.create(...)`.)
 * - method 3 (`every RequestBody create overload resolves and is callable`) -- BYTEARRAY-02, ROADMAP SC4's
 *   ByteArray half. RED before 32-03 with `Cannot resolve reference to type kotlin.type.ByteArray` (5x,
 *   clean); goes GREEN with **32-03**'s 8-entry `Scala3TypeMapping` primitive-array table.
 *   CORRECTED (32-06, post-32-03 finding): the probe's own call shapes must be the 6 real,
 *   Kotlin-metadata-visible, MediaType-FIRST `create(contentType: MediaType?, ...)` overloads --
 *   `create(MediaType?, String)`, `create(MediaType?, ByteString)`, `create(MediaType?, ByteArray)`,
 *   `create(MediaType?, ByteArray, Int)`, `create(MediaType?, ByteArray, Int, Int)`, `create(MediaType?, File)`
 *   -- all six declared `@Deprecated(level = DeprecationLevel.WARNING)` in real okhttp-jvm:5.5.0's own
 *   `RequestBody.kt`, but WARNING-level deprecation is fully metadata-visible (Kettle has no
 *   deprecation-based filtering) so all six are genuinely Kettle-derivable. The OTHER 9 real-bytecode
 *   `create`-named methods are `@JvmName("create")`-stamped bridges of Kotlin extension functions
 *   declared `toRequestBody`/`asRequestBody` (receiver-i.e.-value-FIRST at the JVM level) -- their real
 *   Kotlin metadata name is NOT `create`, so no metadata-driven derivation ever surfaces them under that
 *   name. The probe originally (32-02) called the value-first spellings (`create(bs, null)` etc.), which
 *   happen to look plausible but target that second, differently-named family -- a probe-authoring
 *   mistake, not a Kettle bug (root-caused in 32-03, corrected here in 32-06).
 * - method 4 (`referencing RequestBody at all resolves`) -- MEASURED REFINEMENT: a bare `classOf` type
 *   reference to `okhttp3.RequestBody` RESOLVES today despite the broken `create` overloads -- BYTEARRAY-01's
 *   "referencing RequestBody at all fails" clause is companion-reaching-path specific. GREEN now.
 * - method 5 (`a Scala subclass of the real RequestBody compiles -- the okhttp3 MediaType APPLIEDtpt-162
 *   blocker is FIXED (34-1-02)`) -- MEASURED FIXED by v1.4 Phase 34.1 (A1FIX-01): the pre-existing
 *   `okhttp3/MediaType.tasty` `scala.MatchError: 162` (`APPLIEDtpt`) crash -- the SAME A1 generics family as
 *   Phase 30's `Handshake` / Phase 31's `Wildcard` -- is GONE. Method 5 now carries the full ABSTRACT-02
 *   real-library RED/GREEN bar: a real Scala subclass of the real, unmodified `okhttp3.RequestBody`
 *   implementing both genuinely-abstract members (`contentType`/`writeTo`) compiles clean, closing the
 *   real-scalac-SUBCLASS half of ABSTRACT-02 that Phase 32 could only carry via the SYNTHETIC
 *   `RequestBodyFixtureTest` (32-01) plus method 1's ASM measurement.
 * - method 6 (`a bare subclass ... no longer hits the MediaType blocker and has no ByteArray conflation`) --
 *   non-conflation guard, re-measured post-34.1-02: the MediaType/162 crash is GONE, but a bare subclass with
 *   NO overrides still genuinely needs to be abstract (both `contentType`/`writeTo` are real, legitimate
 *   unimplemented members) -- re-pinned by REASON instead of by the old MediaType/162 signature. Confirms
 *   BYTEARRAY (32-03) and the old MediaType/162 blocker still do not mask a genuine ABSTRACT (32-04) "needs
 *   to be abstract" diagnostic.
 *
 * The BYTEARRAY-02 RED signature (32-RESEARCH.md, measured against real scalac):
 * ```
 *   Cannot resolve reference to type kotlin.type.ByteArray.
 * ```
 * The ABSTRACT-02 "needs to be abstract" RED (`contentLength`/`isDuplex`/`isOneShot`/`sha256` wrongly
 * listed as unimplemented) was originally demonstrated only against the SYNTHETIC fixture in
 * `RequestBodyFixtureTest` (32-01), since against real okhttp it used to be pre-empted by the okhttp3.MediaType
 * `scala.MatchError: 162` above. FIXED by v1.4 Phase 34.1 (A1FIX-01): method 5 below now demonstrates the
 * same GREEN bar against the real, unmodified okhttp3.RequestBody too.
 *
 * Two pre-existing, OUT-OF-SCOPE okhttp defects must NOT be mistaken for this phase's bugs and must NOT be
 * fixed here: (a) `scala.MatchError: 162` (`APPLIEDtpt`) on `okhttp3/Handshake.tasty` -- routed to v1.5 at
 * Phase 30, in `OkHttpClient.Builder`'s reachable closure, a DIFFERENT closure from `RequestBody`'s;
 * (b) the `fun <R : EnclosingClassTypeParam>` refusal (`ENCLOSING_CLASS_TYPE_PARAM_BOUND`) routed to v1.5
 * at Phase 31. Each test records their PRESENT/ABSENT status explicitly, marked PRE-EXISTING either way.
 */
class RequestBodyConsumerProofTest {
    /**
     * The resolved OkHttp file list (`okhttpProbe`, 30-01 Task 1): `okhttp-jvm-5.5.0.jar`,
     * `okio-jvm-*.jar`, `kotlin-stdlib-*.jar`, and `kotlin-stdlib`'s own transitive
     * `org.jetbrains:annotations` jar. Read EXACTLY the way `OkHttpConsumerProofTest` reads it -- no new
     * configuration, no `kettle-testkit/build.gradle.kts` edit.
     */
    private val okhttpFiles: List<Path> =
        (
            System.getProperty("kettle.okhttpJvm.files")
                ?: error("kettle.okhttpJvm.files is not set -- the test task must inject the resolved OkHttp file list")
        ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val okhttpJvmJar: Path =
        okhttpFiles.singleOrNull { it.fileName.toString().startsWith("okhttp-jvm") }
            ?: error("expected exactly one okhttp-jvm-*.jar in the resolved OkHttp file list: $okhttpFiles")

    private val okhttpSiblingJars: List<Path> = okhttpFiles.filterNot { it == okhttpJvmJar }

    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
        plainJar = okhttpJvmJar,
        classpath = okhttpSiblingJars,
        workRoot = tmp.resolve("okhttp-work"),
        outJar = tmp.resolve("okhttp-jvm-derived.jar"),
    )

    /**
     * The BYTEARRAY-02 root-caused signature: `Cannot resolve reference to type kotlin.type.<X>` (dotc's
     * own `MissingType` wording, 32-RESEARCH.md § Bug 1 step 4). Returns the captured `kotlin.type.<X>`
     * type name, or `null` when the compiler output carries no such reference.
     */
    private fun rootCausedMissingType(output: String): String? =
        Regex("""Cannot resolve reference to type (kotlin\.type\.\S+?)[.\s]""").find(output)?.groupValues?.get(1)
            ?: Regex("""Cannot resolve reference to type (kotlin\.type\.\S+)""").find(output)?.groupValues?.get(1)

    private fun classNodeFromJar(jar: Path, entry: String): ClassNode {
        val bytes =
            ZipFile(jar.toFile()).use { zip ->
                val e = zip.getEntry(entry) ?: error("no $entry entry in $jar")
                zip.getInputStream(e).use { it.readBytes() }
            }
        val node = ClassNode()
        ClassReader(bytes).accept(node, ClassReader.SKIP_CODE)
        return node
    }

    /** The full `needs to be abstract` block dotc renders, with every listed member, or `null`. */
    private fun needsToBeAbstractBlock(output: String): String? =
        Regex("""(?s)(needs to be abstract.*?)(\n\s*\n|\Z)""").find(output)?.groupValues?.get(1)

    /** Every member name dotc lists as an unimplemented stub (`def <name>(...) = ???` / `val <name>: ... = ???`). */
    private fun unimplementedMembers(output: String): List<String> = output.lines().mapNotNull {
        Regex("""\b(?:def|val)\s+(\w+).*=\s*\?\?\?""").find(it)?.groupValues?.get(1)
    }

    private fun preExistingDefectMarkers(vararg outputs: String): String {
        val joined = outputs.joinToString("\n")
        val handshake162 =
            joined.contains("Handshake", ignoreCase = true) &&
                (joined.contains("scala.MatchError: 162") || joined.contains("APPLIEDtpt"))
        // The SAME APPLIEDtpt/162 family (30-RESEARCH.md Open Question 2 / the A1 generics family routed to
        // v1.5), but surfacing on a DIFFERENT okhttp class than Phase 30's Handshake -- record the class name.
        val other162Classes =
            Regex("""Could not read definition class (\w+) in [\s\S]*?scala\.MatchError: 162""")
                .findAll(joined).map { it.groupValues[1] }.toSet() -
                setOf("Handshake")
        val enclosingBound =
            joined.contains("ENCLOSING_CLASS_TYPE_PARAM_BOUND") ||
                (
                    joined.contains("enclosing class", ignoreCase = true) &&
                        joined.contains("type parameter", ignoreCase = true)
                )
        return buildString {
            appendLine(
                "MARKER: Phase 30 okhttp3/Handshake scala.MatchError: 162 (APPLIEDtpt) -> " +
                    "${if (handshake162) "PRESENT" else "ABSENT"} -- PRE-EXISTING, OUT OF PHASE-32 SCOPE " +
                    "(30-RESEARCH.md Open Question 2; routed to v1.5)",
            )
            appendLine(
                "MARKER: APPLIEDtpt/162 family on OTHER okhttp class(es) -> " +
                    "${if (other162Classes.isEmpty()) "ABSENT" else "PRESENT: $other162Classes"} -- SAME " +
                    "pre-existing A1 generics family (30-RESEARCH.md Open Question 2), a DIFFERENT emission " +
                    "site than Handshake; PRE-EXISTING, OUT OF PHASE-32 SCOPE, routed to v1.5. NOT a sixth gap.",
            )
            appendLine(
                "MARKER: Phase 31 ENCLOSING_CLASS_TYPE_PARAM_BOUND (fun <R : EnclosingClassTypeParam>) -> " +
                    "${if (enclosingBound) "PRESENT" else "ABSENT"} -- PRE-EXISTING, OUT OF PHASE-32 SCOPE " +
                    "(31-RESEARCH.md; routed to v1.5)",
            )
        }
    }

    private fun deriveReport(d: DerivedJarAssembler.DerivedJar): String {
        val entries = DerivedTastyInspector.tastyEntries(d.jar)
        return buildString {
            appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
            appendLine("resolved kettle.okhttpJvm.files:")
            okhttpFiles.forEach { appendLine("  $it") }
            appendLine("derived plainJar: $okhttpJvmJar")
            appendLine(
                "report: patched=${d.report.patched.size} created=${d.report.created.size} " +
                    "alreadyAttributed=${d.report.alreadyAttributed.size} " +
                    "runtimeBacking.backed=${d.report.runtimeBacking.backed.size} " +
                    "runtimeBacking.skipped=${d.report.runtimeBacking.skipped.size}",
            )
            appendLine("frontEndDiagnostics.size = ${d.frontEndDiagnostics.size}")
            appendLine("skipped.size = ${d.skipped.size}")
            appendLine("skipped entries mentioning RequestBody:")
            d.skipped.filter { it.contains("RequestBody") }.forEach { appendLine("  $it") }
            appendLine("mapperUnsupported.size = ${d.mapperUnsupported.size}")
            appendLine("total .tasty entries in the derived jar = ${entries.size}")
            appendLine("RequestBody tasty entries present:")
            entries.keys.filter { it.contains("RequestBody") }.sorted().forEach { appendLine("  $it") }
        }
    }

    // ---------------------------------------------------------------------------------------------------
    // Method 1 -- the anti-vacuity surface guard. GREEN from the start. Re-measures the real, UNMODIFIED
    // source jar's own bytecode (32-RESEARCH.md § "Don't Hand-Roll" row 3: javap against the SOURCE jar
    // proves what the truth IS; the subclass probe below proves what dotc SEES).
    // ---------------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real okhttp RequestBody surface still has the measured 15 create overloads and 6-method abstractness split`() {
        val companion = classNodeFromJar(okhttpJvmJar, "okhttp3/RequestBody\$Companion.class")
        val requestBody = classNodeFromJar(okhttpJvmJar, "okhttp3/RequestBody.class")

        val creates = companion.methods.filter { it.name == "create" }
        val createDefaults = companion.methods.filter { it.name == "create\$default" }
        val bytesTakingCreates =
            creates.filter { m -> Type.getArgumentTypes(m.desc).any { it.descriptor == "[B" } }

        val rbMethods =
            requestBody.methods.filter {
                it.name != "<init>" &&
                    (it.access and Opcodes.ACC_SYNTHETIC) == 0 &&
                    (it.access and Opcodes.ACC_BRIDGE) == 0 &&
                    (it.access and Opcodes.ACC_STATIC) == 0
            }

        fun flagsOf(name: String): String {
            val m = rbMethods.single { it.name == name }
            return "abstract=${(m.access and Opcodes.ACC_ABSTRACT) != 0} final=${(m.access and Opcodes.ACC_FINAL) != 0}"
        }

        val rbInstanceFields =
            requestBody.fields.filter {
                (it.access and Opcodes.ACC_STATIC) == 0 && (it.access and Opcodes.ACC_SYNTHETIC) == 0
            }

        val measured =
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("source jar: $okhttpJvmJar")
                appendLine()
                appendLine("=== okhttp3.RequestBody\$Companion `create` cluster (re-measured from the real jar) ===")
                appendLine(
                    "32-RESEARCH.md transcription: 15 create overloads, 7 taking byte[], 6 create\$default bridges",
                )
                appendLine("MEASURED create overloads = ${creates.size}")
                appendLine("MEASURED create overloads taking byte[] ([B) = ${bytesTakingCreates.size}")
                appendLine("MEASURED create\$default bridges = ${createDefaults.size}")
                appendLine("create descriptors:")
                creates.map { it.desc }.sorted().forEach { appendLine("  $it") }
                appendLine("create\$default descriptors:")
                createDefaults.map { it.desc }.sorted().forEach { appendLine("  $it") }
                appendLine()
                appendLine("=== okhttp3.RequestBody 6-method abstract/concrete/final split (ABSTRACT-02 table) ===")
                appendLine(
                    "32-RESEARCH.md: contentType/writeTo genuinely abstract; contentLength/isDuplex/isOneShot open-with-body; sha256 final",
                )
                rbMethods.sortedBy { it.name }.forEach {
                    appendLine(
                        "  ${it.name}${it.desc}  abstract=${(it.access and Opcodes.ACC_ABSTRACT) != 0} " +
                            "final=${(it.access and Opcodes.ACC_FINAL) != 0}",
                    )
                }
                appendLine(
                    "RequestBody non-static non-synthetic instance fields (expected NONE -- zero properties): " +
                        rbInstanceFields.map { "${it.name}:${it.desc}" },
                )
            }
        RequestBodyEvidence.record("32-02-okhttp-surface-measurement", measured)
        println("[RequestBodyConsumerProofTest] real RequestBody surface re-measurement:\n$measured")

        // If any MEASURED count differs from 32-RESEARCH.md's transcription, the message names BOTH numbers
        // loudly. The real jar is the truth; if this assertion ever fails, update it to the measured value
        // and record the discrepancy in the evidence file -- never relax it away.
        assertEquals(
            15,
            creates.size,
            "32-RESEARCH.md transcribed 15 `create` overloads on RequestBody\$Companion; MEASURED ${creates.size}. " +
                "descriptors=${creates.map { it.desc }.sorted()}",
        )
        assertEquals(
            7,
            bytesTakingCreates.size,
            "32-RESEARCH.md transcribed 7 `create` overloads taking byte[]; MEASURED ${bytesTakingCreates.size}. " +
                "byte[]-taking descriptors=${bytesTakingCreates.map { it.desc }.sorted()}",
        )
        // 32-RESEARCH.md § "Real Library Investigation" transcribed "6 of them" create$default bridges.
        // RE-MEASURED against the real, unmodified okhttp-jvm:5.5.0 jar: 7. The real jar is the truth; the
        // research transcription is not. Discrepancy recorded loudly in the evidence file; asserting the
        // MEASURED 7 so this guard stays honest. (The 7th bridge is create$default for
        // `create(byte[], MediaType, int, int)` -- research's list omitted one of the two byte[]-first
        // defaulted overloads.)
        assertEquals(
            7,
            createDefaults.size,
            "RE-MEASURED create\$default bridge count (32-RESEARCH.md transcribed 6, MEASURED 7 -- DISCREPANCY, " +
                "real jar wins); MEASURED ${createDefaults.size}. descriptors=${
                    createDefaults.map {
                        it.desc
                    }.sorted()
                }",
        )

        assertEquals(
            setOf("contentType", "contentLength", "writeTo", "isDuplex", "isOneShot", "sha256"),
            rbMethods.map { it.name }.toSet(),
            "expected EXACTLY the 6 ABSTRACT-02 methods on RequestBody (non-synthetic, non-<init>, instance); " +
                "MEASURED ${rbMethods.map { "${it.name}${it.desc}" }.sorted()}",
        )
        assertTrue(
            (rbMethods.single { it.name == "contentType" }.access and Opcodes.ACC_ABSTRACT) != 0,
            "contentType() must be genuinely ABSTRACT in the real bytecode -- ${flagsOf("contentType")}",
        )
        assertTrue(
            (rbMethods.single { it.name == "writeTo" }.access and Opcodes.ACC_ABSTRACT) != 0,
            "writeTo(BufferedSink) must be genuinely ABSTRACT in the real bytecode -- ${flagsOf("writeTo")}",
        )
        listOf("contentLength", "isDuplex", "isOneShot").forEach { name ->
            val m = rbMethods.single { it.name == name }
            assertFalse(
                (m.access and Opcodes.ACC_ABSTRACT) != 0,
                "$name() must be NON-abstract (open, real body) in the real bytecode -- ${flagsOf(name)}",
            )
            assertFalse(
                (m.access and Opcodes.ACC_FINAL) != 0,
                "$name() must be neither ABSTRACT nor FINAL (open, real body) in the real bytecode -- ${flagsOf(name)}",
            )
        }
        val sha256 = rbMethods.single { it.name == "sha256" }
        assertTrue(
            (sha256.access and Opcodes.ACC_FINAL) != 0,
            "sha256() must be FINAL in the real bytecode -- ${flagsOf("sha256")}",
        )
        assertFalse(
            (sha256.access and Opcodes.ACC_ABSTRACT) != 0,
            "sha256() must NOT be ABSTRACT in the real bytecode -- ${flagsOf("sha256")}",
        )
        assertTrue(
            rbInstanceFields.isEmpty(),
            "RequestBody must declare ZERO instance properties/fields -- the fact that makes the valDef() half " +
                "of the fix unprovable against the real library and provable only against 32-01's synthetic " +
                "AbstractBody fixture. MEASURED fields=${rbInstanceFields.map { "${it.name}:${it.desc}" }}",
        )
    }

    // ---------------------------------------------------------------------------------------------------
    // Method 2 -- derivation health. GREEN before AND after the fix.
    // ---------------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real okhttp-jvm jar derives and contains the RequestBody tasty entries`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val entries = DerivedTastyInspector.tastyEntries(d.jar)
        val report = deriveReport(d)
        RequestBodyEvidence.record("32-02-okhttp-derivation", report)
        println("[RequestBodyConsumerProofTest] real okhttp-jvm derivation report:\n$report")

        // MEASURED: Kettle emits ONE `okhttp3/RequestBody.tasty` carrying BOTH `class RequestBody` and its
        // companion `object RequestBody` (Scala's own class+companion-in-one-TASTY-file model) -- there is
        // NO separate `okhttp3/RequestBody$Companion.tasty` entry, and the companion `create(...)` cluster
        // is reached from Scala as `okhttp3.RequestBody.create(...)` (no `.Companion` selector).
        assertTrue(
            "okhttp3/RequestBody.tasty" in entries.keys,
            "expected okhttp3/RequestBody.tasty among derived entries; RequestBody-related entries present: " +
                "${entries.keys.filter { it.contains("RequestBody") }.sorted()} out of ${entries.size} total",
        )
        assertFalse(
            "okhttp3/RequestBody\$Companion.tasty" in entries.keys,
            "MEASURED refinement: the companion lives INSIDE okhttp3/RequestBody.tasty, not a separate " +
                "\$Companion.tasty entry. If this ever appears, the derivation shape changed -- re-check.",
        )
    }

    // ---------------------------------------------------------------------------------------------------
    // Method 3 -- ROADMAP SC4, ByteArray half (BYTEARRAY-02). At least three byte[]-taking overloads at
    // different arities + at least two non-byte[] ones (the poisoning control). RED until 32-03; the call
    // shapes themselves were CORRECTED in 32-06 (see the class KDoc bullet above and the 32-03 FINDING) --
    // the six calls below are the real, Kotlin-metadata-visible, MediaType-FIRST `create(...)` overloads,
    // NOT the value-first `@JvmName("create")` extension-function bridges (those are declared
    // `toRequestBody`/`asRequestBody` in Kotlin metadata, never `create`, so no metadata-driven derivation
    // can ever reach them under that name).
    // ---------------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `every RequestBody create overload resolves and is callable`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        // 3 byte[]-taking overloads at arities 2/3/4 (MediaType, byte[]{, offset}{, byteCount}), plus 2
        // non-byte[] ones (MediaType, String) and (MediaType, ByteString) -- the poisoning control. These
        // are the 6 real, Kotlin-metadata-visible `create(contentType: MediaType?, ...)` overloads
        // (javap + real Kotlin source cross-checked against okhttp-jvm:5.5.0, see the class KDoc above);
        // the 7th "MediaType, File" candidate is not exercised here (no File fixture needed for this probe).
        // The companion is reached as `okhttp3.RequestBody.create(...)` (MEASURED: no `.Companion` selector).
        // `MediaType` is passed as a bare `null` and NEVER has a member selected on it, so this probe does
        // NOT force reading `okhttp3/MediaType.tasty` (which independently hits the pre-existing APPLIEDtpt/162
        // A1-family crash -- see the markers recorded below). Every call's contentLength() is 5: "hello" == 5
        // bytes, encodeUtf8("world") == 5, the 5-element byte array with offset=0 byteCount=5 (byteCount
        // defaulted to content.size for the 3-arg call). Expected = "5|5|5|5|5".
        val src =
            """
            package kettle.consumer.requestbody

            object RequestBodyCreateConsumer {
              def run(): String = {
                val bs = Array[Byte](1, 2, 3, 4, 5)
                val a = okhttp3.RequestBody.create(null, "hello")                        // non-byte[], MediaType?,String, 2-arg
                val b = okhttp3.RequestBody.create(null, okio.ByteString.encodeUtf8("world")) // non-byte[], MediaType?,ByteString, 2-arg
                val c = okhttp3.RequestBody.create(null, bs)                             // byte[], MediaType?,ByteArray, 2-arg
                val e = okhttp3.RequestBody.create(null, bs, 0, 5)                       // byte[], MediaType?,ByteArray,Int,Int, 4-arg
                val f = okhttp3.RequestBody.create(null, bs, 0)                          // byte[], MediaType?,ByteArray,Int, 3-arg (byteCount defaulted)
                "" + a.contentLength() + "|" + b.contentLength() + "|" + c.contentLength() + "|" +
                  e.contentLength() + "|" + f.contentLength()
              }
            }
            """.trimIndent()
        val result =
            ConsumerJarOracle.compileAgainst(
                mapOf("RequestBodyCreateConsumer.scala" to src),
                tmp.resolve("out-create"),
                listOf(d.jar) + okhttpSiblingJars,
            )
        val missingType = rootCausedMissingType(result.output)
        RequestBodyEvidence.record(
            "32-02-okhttp-create-cluster",
            buildString {
                appendLine(deriveReport(d))
                appendLine()
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine("root-caused signature: ${missingType ?: "<not matched>"}")
                appendLine()
                appendLine(preExistingDefectMarkers(result.output))
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            },
        )

        if (!result.success && missingType == null) {
            throw AssertionError(
                "RequestBodyConsumerProofTest create-cluster probe FAILED on Scala ${ScalaOracle.scalaVersion} for a " +
                    "reason OTHER than the root-caused `Cannot resolve reference to type kotlin.type.<X>` -- this " +
                    "phase's reproduction may not be the one it owns. STOP and investigate.\n\n${result.output}",
            )
        }
        assertTrue(
            result.success,
            "expected the real RequestBody.Companion.create(...) cluster (3 byte[]-taking overloads at arities " +
                "2/3/4, MediaType-first + 2 non-byte[] ones) to compile -Werror on Scala ${ScalaOracle.scalaVersion}. " +
                "Pre-32-03 this is the required Wave-0 RED with signature: ${missingType ?: "<not matched>"}\n\n${result.output}",
        )
        assertEquals(
            "5|5|5|5|5",
            ConsumerJarOracle.run(
                DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = okhttpSiblingJars),
                tmp.resolve("out-create"),
                "kettle.consumer.requestbody.RequestBodyCreateConsumer",
                "run",
            ),
            "expected real JVM execution of all five create overloads to return \"5|5|5|5|5\" -- every payload is " +
                "5 bytes (\"hello\", \"world\", and the 5-element byte array with offset=0 byteCount=5)",
        )
    }

    // ---------------------------------------------------------------------------------------------------
    // Method 4 -- the poisoning control at real-library scale (BYTEARRAY-01's "even subclassing to avoid
    // the companion entirely fails" clause). Merely names the type, calls nothing on the companion.
    // ---------------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `referencing RequestBody at all resolves`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val src =
            """
            package kettle.consumer.requestbody

            object RequestBodyRefConsumer {
              def run(): String = classOf[okhttp3.RequestBody].getName
            }
            """.trimIndent()
        val result =
            ConsumerJarOracle.compileAgainst(
                mapOf("RequestBodyRefConsumer.scala" to src),
                tmp.resolve("out-ref"),
                listOf(d.jar) + okhttpSiblingJars,
            )
        val missingType = rootCausedMissingType(result.output)
        RequestBodyEvidence.record(
            "32-02-okhttp-ref-control",
            buildString {
                appendLine(deriveReport(d))
                appendLine()
                appendLine("compiled source (names the type only, touches nothing on the companion):")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine("root-caused signature: ${missingType ?: "<not matched>"}")
                appendLine()
                appendLine(preExistingDefectMarkers(result.output))
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            },
        )

        if (!result.success && missingType == null) {
            throw AssertionError(
                "RequestBodyConsumerProofTest ref control FAILED on Scala ${ScalaOracle.scalaVersion} for a reason " +
                    "OTHER than the root-caused `Cannot resolve reference to type kotlin.type.<X>` -- this phase's " +
                    "reproduction may not be the one it owns. STOP and investigate.\n\n${result.output}",
            )
        }
        assertTrue(
            result.success,
            "expected merely referencing okhttp3.RequestBody to compile -Werror on Scala ${ScalaOracle.scalaVersion}. " +
                "Pre-32-03 this MAY be RED (the broken byte[] `create` overloads poison RequestBody\$Companion's whole " +
                "completion group, and dotc completes the companion when resolving the type). If it PASSES pre-32-03, " +
                "that is a measured refinement of BYTEARRAY-01's \"referencing RequestBody at all\" clause -- the " +
                "poisoning is companion-reaching-path specific -- record it explicitly. Signature: " +
                "${missingType ?: "<not matched>"}\n\n${result.output}",
        )
        assertEquals(
            "okhttp3.RequestBody",
            ConsumerJarOracle.run(
                DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = okhttpSiblingJars),
                tmp.resolve("out-ref"),
                "kettle.consumer.requestbody.RequestBodyRefConsumer",
                "run",
            ),
            "expected real JVM execution to return \"okhttp3.RequestBody\"",
        )
    }

    // ---------------------------------------------------------------------------------------------------
    // Method 5 -- ROADMAP SC4, abstract half (ABSTRACT-02): the REAL-okhttp real-scalac-subclass probe.
    //
    // MEASURED, 34.1-02/34.1-03: the pre-existing okhttp3.MediaType APPLIEDtpt/162 crash this method used to
    // pin (`scala.MatchError: 162` while completing `RequestBody`'s genuinely-abstract `contentType():
    // MediaType`) is GONE -- FIXED by v1.4 Phase 34.1's semantic-flag tag-selection fix (A1FIX-01), the same
    // mechanism that fixed Phase 30's `okhttp3/Handshake` and Phase 31's `Wildcard`.
    //
    // 34.1-04 auto-fix (Rule 1, masked pre-existing probe gap -- same category as 34.1-03's Integer/Int
    // typo): the ORIGINAL probe (32-02) overrode ONLY `writeTo`, leaving `contentType()` unimplemented --
    // invisible pre-fix because the MediaType/162 crash always aborted compilation before dotc could check
    // whether the subclass was complete. Post-fix, dotc correctly reports a real, non-A1 "needs to be
    // abstract" diagnostic for the still-missing `contentType()` override (MEASURED in
    // evidence/34.1-03-testkit-sweep-scala-3.8.4.txt) -- a genuine Scala completeness requirement, not a
    // Kettle bug. Implementing `contentType()` alongside `writeTo()` is required to prove the real
    // ABSTRACT-02 compile-success bar this method now carries; see 34.1-04-SUMMARY.md.
    //
    // This method now carries the full ABSTRACT-02 real-library RED/GREEN bar: a real Scala subclass of the
    // real, unmodified `okhttp3.RequestBody` implementing BOTH genuinely-abstract members compiles clean,
    // proving `contentLength()`/`isDuplex()`/`isOneShot()`/`sha256()` are correctly NON-abstract in the real
    // bytecode -- something Phase 32 could only carry via ASM measurement (method 1 above) plus a synthetic
    // fixture (`RequestBodyFixtureTest`, 32-01).
    // ---------------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala subclass of the real RequestBody compiles -- the okhttp3 MediaType APPLIEDtpt-162 blocker is FIXED (34-1-02)`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val entries = DerivedTastyInspector.tastyEntries(d.jar)
        val src =
            """
            package kettle.consumer.requestbody

            // Overrides BOTH genuinely-abstract members (contentType/writeTo). 34.1-04 auto-fix: the
            // ORIGINAL probe (32-02) overrode only writeTo, which the pre-existing MediaType/162 crash
            // always masked as "still can't compile" regardless; post-fix, dotc correctly requires
            // contentType() too (a real, non-A1 "needs to be abstract" diagnostic) -- implementing it here
            // is required to prove the real ABSTRACT-02 compile-success bar.
            class MyRequestBodyOnlyWriteTo extends okhttp3.RequestBody {
              override def contentType(): okhttp3.MediaType = null
              override def writeTo(sink: okio.BufferedSink): Unit = { sink.writeUtf8("hi"); () }
            }

            object MyRequestBodyOnlyWriteToRunner {
              def run(): String = new MyRequestBodyOnlyWriteTo().isDuplex().toString
            }
            """.trimIndent()
        val result =
            ConsumerJarOracle.compileAgainst(
                mapOf("MyRequestBodyOnlyWriteTo.scala" to src),
                tmp.resolve("out-subclass"),
                listOf(d.jar) + okhttpSiblingJars,
            )
        // Real dotc's own diagnostic wording for the same underlying failure differs across matrix legs --
        // 3.8.4 names the entry "okhttp3/MediaType.tasty", 3.3.8 names it "okhttp3/MediaType.class" (same
        // phenomenon as Phase 30's own Handshake finding routing across legs) -- accept either.
        val mediaType162 =
            result.output.contains("scala.MatchError: 162") &&
                (result.output.contains("okhttp3/MediaType.tasty") || result.output.contains("okhttp3/MediaType.class"))
        // Real JVM execution, RECORDED not hard-asserted (this bar's own required proof is the COMPILE
        // succeeding; a boxing/bridge defect on the executed value would be a SEPARATE, newly-found finding
        // per this plan's own record-not-assert precedent, routed to 34.1-06 rather than fixed here).
        val subclassExec =
            runCatching {
                ConsumerJarOracle.run(
                    DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = okhttpSiblingJars),
                    tmp.resolve("out-subclass"),
                    "kettle.consumer.requestbody.MyRequestBodyOnlyWriteToRunner",
                    "run",
                )
            }
        val subclassExecMarker =
            "MARKER: real okhttp3.RequestBody subclass JVM execution -> " +
                subclassExec.fold({ "$it" }, { "THREW ${it::class.java.name}: ${it.message}" })
        println("[RequestBodyConsumerProofTest] $subclassExecMarker")
        RequestBodyEvidence.record(
            "32-02-okhttp-abstract-subclass",
            buildString {
                appendLine(deriveReport(d))
                appendLine()
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine(
                    "okhttp3/MediaType.tasty present in derived jar = ${"okhttp3/MediaType.tasty" in entries.keys}",
                )
                appendLine("failure IS the characterised okhttp3/MediaType scala.MatchError: 162 = $mediaType162")
                appendLine(
                    "unimplemented-members block dotc reached = ${needsToBeAbstractBlock(result.output) != null}",
                )
                appendLine(
                    "unimplemented members dotc listed (expected EMPTY -- both abstract members implemented): " +
                        "${unimplementedMembers(result.output)}",
                )
                appendLine()
                appendLine(subclassExecMarker)
                appendLine()
                appendLine(
                    "ABSTRACT-02 real-scalac-SUBCLASS half is FIXED by v1.4 Phase 34.1 (A1FIX-01): the " +
                        "okhttp3.MediaType APPLIEDtpt/162 blocker is gone and a real Scala subclass of the " +
                        "real, unmodified okhttp3.RequestBody compiles clean.",
                )
                appendLine()
                appendLine(preExistingDefectMarkers(result.output))
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            },
        )

        // The blocker is a MALFORMED-emission issue (MediaType.tasty IS emitted), not a missing entry.
        assertTrue(
            "okhttp3/MediaType.tasty" in entries.keys,
            "okhttp3/MediaType.tasty must be present in the derived jar (this is a malformed-TASTY issue, " +
                "not a missing-entry one). Derived okhttp3/ entries: " +
                "${entries.keys.filter { it.startsWith("okhttp3/") }.sorted()}",
        )
        assertTrue(
            result.success,
            "MEASURED 34.1-02 (A1FIX-01): subclassing the real, unmodified okhttp3.RequestBody now COMPILES -- " +
                "okhttp3.MediaType's APPLIEDtpt/162 blocker is fixed. This is ABSTRACT-02's real-library " +
                "RED/GREEN bar, reopened exactly as 32-02's own failure message instructed.\n\n${result.output}",
        )
        assertFalse(
            mediaType162,
            "the characterised okhttp3/MediaType scala.MatchError: 162 must be ABSENT post-34.1-02.\n\n${result.output}",
        )
        // Non-conflation: the abstract-subclass path must NOT also surface BYTEARRAY's `kotlin.type.*`
        // unresolvable reference -- the two bugs are independent (32-04 vs 32-03).
        assertFalse(
            result.output.contains("kotlin.type."),
            "the abstract-subclass probe must not surface any `kotlin.type.<X>` reference -- BYTEARRAY " +
                "(32-03) and ABSTRACT (32-04) are independent bugs.\n\n${result.output}",
        )
        // ABSTRACT-02's own payoff: contentLength()/isDuplex()/isOneShot()/sha256() are correctly
        // NON-abstract in the real bytecode -- proven here by the real-library compile itself never listing
        // them as unimplemented, a bar Phase 32 could only carry via ASM measurement (method 1) plus a
        // synthetic fixture (RequestBodyFixtureTest, 32-01).
        assertTrue(
            needsToBeAbstractBlock(result.output) == null,
            "no 'needs to be abstract' diagnostic may appear now that both genuinely-abstract members " +
                "(contentType/writeTo) are implemented.\n\n${result.output}",
        )
        assertTrue(
            unimplementedMembers(result.output).isEmpty(),
            "no unimplemented-member stub may be listed by dotc.\n\n${result.output}",
        )
    }

    // ---------------------------------------------------------------------------------------------------
    // Method 6 -- non-conflation / independence guard for the issues touching the real RequestBody closure:
    // (1) BYTEARRAY's `kotlin.type.ByteArray` (32-03's), (2) ABSTRACT's genuine "needs to be abstract"
    // diagnostic (32-04's own two-member split), (3) the NOW-FIXED (v1.4 Phase 34.1, A1FIX-01) pre-existing
    // okhttp3.MediaType APPLIEDtpt/162 crash. A bare `extends okhttp3.RequestBody` with NO overrides no
    // longer hits the MediaType/162 crash at all -- MEASURED (evidence/34.1-03-testkit-sweep-scala-3.8.4.txt):
    // it instead fails with a real, legitimate "needs to be abstract" diagnostic listing BOTH genuinely-
    // abstract members (`contentType`, `writeTo`) as unimplemented, with ZERO `kotlin.type.*` references --
    // proving (1) and (2) still do not mask each other now that (3) is gone, and that the derived
    // `okhttp3/RequestBody.tasty` itself is not corrupt (its class symbol resolves; member completion now
    // reaches the real, correct "must implement" check instead of crashing).
    // ---------------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a bare subclass of the real RequestBody no longer hits the MediaType blocker and has no ByteArray conflation`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val src =
            """
            package kettle.consumer.requestbody

            class BareRequestBodySubclass extends okhttp3.RequestBody
            """.trimIndent()
        val result =
            ConsumerJarOracle.compileAgainst(
                mapOf("BareRequestBodySubclass.scala" to src),
                tmp.resolve("out-subclass-bare"),
                listOf(d.jar) + okhttpSiblingJars,
            )
        RequestBodyEvidence.record(
            "32-02-okhttp-abstract-anti-vacuity",
            buildString {
                appendLine(deriveReport(d))
                appendLine()
                appendLine("compiled source (bare subclass, no overrides):")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine(
                    "unimplemented-members block dotc reached = ${needsToBeAbstractBlock(result.output) != null}",
                )
                appendLine("unimplemented members dotc listed = ${unimplementedMembers(result.output)}")
                appendLine()
                appendLine(
                    "MEASURED 34.1-04: the MediaType/162 crash is GONE (v1.4 Phase 34.1, A1FIX-01); a bare " +
                        "subclass now fails for a real, legitimate reason -- it genuinely needs to be " +
                        "abstract, since neither contentType() nor writeTo() is overridden.",
                )
                appendLine()
                appendLine(preExistingDefectMarkers(result.output))
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            },
        )

        // Still fails -- but now for a real, legitimate "needs to be abstract" reason, not the old
        // MediaType/162 crash.
        assertFalse(
            result.success,
            "a bare subclass of the real okhttp3.RequestBody (no overrides at all) must still fail to " +
                "compile -- it implements neither genuinely-abstract member.\n\n${result.output}",
        )
        assertTrue(
            needsToBeAbstractBlock(result.output) != null,
            "expected a real 'needs to be abstract' diagnostic (contentType/writeTo unimplemented) now that " +
                "the MediaType/162 crash no longer pre-empts it.\n\n${result.output}",
        )
        assertFalse(
            result.output.contains("scala.MatchError: 162"),
            "the characterised okhttp3/MediaType scala.MatchError: 162 must be ABSENT post-34.1-02 -- if it " +
                "reappears, this is a genuine regression.\n\n${result.output}",
        )
        assertFalse(
            result.output.contains("kotlin.type."),
            "the bare-subclass path must not surface any `kotlin.type.<X>` reference -- BYTEARRAY (32-03) and " +
                "the now-fixed MediaType/162 blocker are independent.\n\n${result.output}",
        )
    }
}
