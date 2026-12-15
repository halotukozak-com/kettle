@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.ClassFacts
import halotukozak.kettle.testkit.ClassFileFacts
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.ScalaVersions
import halotukozak.kettle.testkit.testing.shouldCompile
import halotukozak.kettle.testkit.testing.shouldNotReferenceOwner
import halotukozak.kettle.testkit.testing.shouldReferenceMember
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.Opcodes
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The `varargFixture` jar's own end-to-end proof: real derive, real `-Werror` Scala 3 `T*` compile, real
 * JVM execution. Mirrors `DefaultBridgeFixtureTest`'s derive/deriveRecording/record-before-assert shape.
 *
 * This test class touches zero production code. It only drives the real production
 * [DerivedJarAssembler.assemble] over the plain-kotlinc `varargFixture` jar and inspects real,
 * ASM-read bytecode and real JVM execution.
 */
class VarargFixtureTest {
    private val varargFixtureJar: Path = Path.of(
        withClue("kettle.varargFixture.jar is not set -- the test task must inject the fixture jar") {
            System.getProperty("kettle.varargFixture.jar").shouldNotBeNull()
        },
    )

    /** Drives the fixture jar through the REAL production assembler. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
        plainJar = varargFixtureJar,
        classpath = [],
        workRoot = tmp.resolve("work"),
        outJar = tmp.resolve("vararg-fixture-derived.jar"),
    )

    private fun deriveRecording(tmp: Path, baseName: String): DerivedJarAssembler.DerivedJar = deriveWithEvidence(
        baseName = baseName,
        record = VarargEvidence::record,
        header = {
            appendLine("fixture jar: $varargFixtureJar")
            appendLine()
        },
    ) { derive(tmp) }

    /**
     * Resolves the `kettle.vararg` file's own derived module-facade class -- its real internal name, read
     * from the derived jar's own entries rather than hardcoded (the "$package" suffix is Kettle's own
     * convention, not guaranteed spelling to hand-assume).
     */
    private fun facadeClassBytes(jar: Path): Pair<String, ByteArray> = ZipFile(jar.toFile()).use { zip ->
        val entry = withClue({ $$"no kettle/vararg/*$package$.class entry found in $$jar" }) {
            zip
                .classFiles()
                .firstOrNull {
                    it.name.startsWith("kettle/vararg/") && it.name.endsWith($$"$package$.class")
                }.shouldNotBeNull()
        }
        entry.name.removeSuffix(".class") to zip.getBytes(entry).shouldNotBeNull()
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala T-star call against the vararg fixture compiles and executes`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "40-05-green-rung3")

        // (b) derivation health for THIS fixture's own members.
        val concerning = ["echo", "echoPairs", "countArray", "plain", "leadingVararg"]
        val unexpectedSkips = d.skipped.filter { skip -> concerning.any { it in skip } }
        val unexpectedMapperUnsupported = d.mapperUnsupported.filter { u ->
            concerning.any { it in u.declarationName }
        }
        val collisionDiagnostics = d.skipped.filter { "repeated parameters" in it }

        // (c) the derived facade's own declared shape.
        val [facadeInternalName, facadeBytes] = facadeClassBytes(d.jar)
        val facts = ClassFileFacts.read(facadeBytes)
        val echoMember = facts.methods.singleOrNull { it.name == NES("echo") }
        val echoPairsMember = facts.methods.singleOrNull { it.name == NES("echoPairs") }
        val leadingVarargMember = facts.methods.singleOrNull { it.name == NES("leadingVararg") }
        val countArrayMember = facts.methods.singleOrNull { it.name == NES("countArray") }
        val varargsFlaggedMembers = facts.methods.filter { it.access and Opcodes.ACC_VARARGS != 0 }

        // (d) the four consumer probes, each its own compilation unit / out-dir / classpath entry --
        // the kotlin-stdlib jar is needed at COMPILE time too, for echoPairs' own kotlin.Pair reference.
        val classpath = [d.jar, ConsumerJarOracle.kotlinStdlibJar]

        val directSrc = """
            package kettle.consumer.vararg
            object DirectProbe { def go(): Int = kettle.vararg.echo("a", "b", "c") }
        """.trimIndent()
        val directOutDir = tmp.resolve("out-direct")
        val directResult = ConsumerJarOracle.compileAgainst(
            mapOf("DirectProbe.scala" to directSrc),
            directOutDir,
            classpath,
        )

        val spreadCall = if (ScalaVersions.atLeast(ScalaOracle.scalaVersion, 3, 4)) {
            "kettle.vararg.echo(xs*)"
        } else {
            "kettle.vararg.echo(xs: _*)"
        }
        val spreadSrc = """
            package kettle.consumer.vararg
            object SpreadProbe { def go(): Int = { val xs = Array("a", "b"); $spreadCall } }
        """.trimIndent()
        val spreadOutDir = tmp.resolve("out-spread")
        val spreadResult = ConsumerJarOracle.compileAgainst(
            mapOf("SpreadProbe.scala" to spreadSrc),
            spreadOutDir,
            classpath,
        )

        val pairSrc = """
            package kettle.consumer.vararg
            object PairProbe {
              def go(): Int = kettle.vararg.echoPairs(new kotlin.Pair("a", 1), new kotlin.Pair("b", 2))
            }
        """.trimIndent()
        val pairOutDir = tmp.resolve("out-pair")
        val pairResult = ConsumerJarOracle.compileAgainst(mapOf("PairProbe.scala" to pairSrc), pairOutDir, classpath)

        val controlSrc = """
            package kettle.consumer.vararg
            object ControlProbe { def go(): Int = kettle.vararg.plain("abcd") }
        """.trimIndent()
        val controlOutDir = tmp.resolve("out-control")
        val controlResult = ConsumerJarOracle.compileAgainst(
            mapOf("ControlProbe.scala" to controlSrc),
            controlOutDir,
            classpath,
        )

        val leadingSrc = """
            package kettle.consumer.vararg
            object LeadingProbe { def go(): Int = kettle.vararg.leadingVararg("a", "b")(5) }
        """.trimIndent()
        val leadingOutDir = tmp.resolve("out-leading")
        val leadingResult = ConsumerJarOracle.compileAgainst(
            mapOf("LeadingProbe.scala" to leadingSrc),
            leadingOutDir,
            classpath,
        )

        fun runProbe(outDir: Path, objectFqn: String) = runCatching {
            ConsumerJarOracle.run(DerivedJarResult(d.jar, d.skipped), outDir, objectFqn, "go")
        }

        val directOutcome =
            ifOrNull(directResult.success) { runProbe(directOutDir, "kettle.consumer.vararg.DirectProbe") }
        val spreadOutcome =
            ifOrNull(spreadResult.success) { runProbe(spreadOutDir, "kettle.consumer.vararg.SpreadProbe") }
        val pairOutcome = ifOrNull(pairResult.success) { runProbe(pairOutDir, "kettle.consumer.vararg.PairProbe") }
        val controlOutcome =
            ifOrNull(controlResult.success) { runProbe(controlOutDir, "kettle.consumer.vararg.ControlProbe") }
        val leadingOutcome =
            ifOrNull(leadingResult.success) { runProbe(leadingOutDir, "kettle.consumer.vararg.LeadingProbe") }

        // (e) the call-site shape the whole phase turns on.
        val directRefs = if (directResult.success) {
            ClassFileFacts.referencesFrom(directOutDir, NES("kettle/vararg/"))
        } else {
            []
        }

        // (f) record EVERYTHING before any assertion -- a red run must never destroy its own evidence.
        VarargEvidence.record(
            "40-05-green-rung3-consumer",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("fixture jar: $varargFixtureJar")
                appendLine("derived jar: ${d.jar}")
                appendLine("skipped (${d.skipped.size}): ${d.skipped}")
                appendLine("mapperUnsupported (${d.mapperUnsupported.size}):")
                d.mapperUnsupported.forEach { appendLine("  $it") }
                appendLine("unexpectedSkips (mentioning echo/echoPairs/countArray/plain): $unexpectedSkips")
                appendLine("unexpectedMapperUnsupported: $unexpectedMapperUnsupported")
                appendLine("collisionDiagnostics: $collisionDiagnostics")
                appendLine()
                appendLine("facade internal name: $facadeInternalName")
                appendLine("facade declared methods: ${facts.methodSignatures}")
                appendLine("facade methods with the varargs access flag set: $varargsFlaggedMembers")
                appendLine("echo member: $echoMember")
                appendLine("echoPairs member: $echoPairsMember")
                appendLine("countArray member: $countArrayMember")
                appendLine("leadingVararg member: $leadingVarargMember")
                appendLine()
                appendLine("=== DIRECT PROBE ===")
                appendLine(directSrc)
                appendLine("compile.success = ${directResult.success}")
                appendLine(directResult.output)
                appendLine("run outcome: $directOutcome")
                appendLine("referencesFrom(directOutDir, \"kettle/vararg/\") = $directRefs")
                appendLine()
                appendLine("=== SPREAD PROBE ===")
                appendLine(spreadSrc)
                appendLine("compile.success = ${spreadResult.success}")
                appendLine(spreadResult.output)
                appendLine("run outcome: $spreadOutcome")
                appendLine()
                appendLine("=== PAIR PROBE ===")
                appendLine(pairSrc)
                appendLine("compile.success = ${pairResult.success}")
                appendLine(pairResult.output)
                appendLine("run outcome: $pairOutcome")
                appendLine()
                appendLine("=== CONTROL PROBE ===")
                appendLine(controlSrc)
                appendLine("compile.success = ${controlResult.success}")
                appendLine(controlResult.output)
                appendLine("run outcome: $controlOutcome")
                appendLine()
                appendLine("=== LEADING PROBE ===")
                appendLine(leadingSrc)
                appendLine("compile.success = ${leadingResult.success}")
                appendLine(leadingResult.output)
                appendLine("run outcome: $leadingOutcome")
            },
        )

        // ---- Hard assertions: this is the GREEN proof, not a permissive baseline. ----

        withClue("unexpected skips: $unexpectedSkips (full skipped: ${d.skipped})") {
            unexpectedSkips.shouldBeEmpty()
        }
        withClue("unexpected mapperUnsupported: $unexpectedMapperUnsupported (full: ${d.mapperUnsupported})") {
            unexpectedMapperUnsupported.shouldBeEmpty()
        }
        collisionDiagnostics.shouldBeEmpty()

        val echo = withClue({ "expected the facade to declare echo; methods were: ${facts.methodSignatures}" }) {
            echoMember.shouldNotBeNull()
        }
        val echoPairs = withClue({
            "expected the facade to declare echoPairs; methods were: ${facts.methodSignatures}"
        }) {
            echoPairsMember.shouldNotBeNull()
        }
        val countArray = withClue({
            "expected the facade to declare countArray; methods were: ${facts.methodSignatures}"
        }) {
            countArrayMember.shouldNotBeNull()
        }
        echo.descriptor shouldEqual Descriptor("(Lscala/collection/immutable/Seq;)I")
        echoPairs.descriptor shouldEqual Descriptor("(Lscala/collection/immutable/Seq;)I")
        countArray.descriptor shouldEqual Descriptor("([Ljava/lang/String;)I")
        val leadingVararg = withClue({
            "expected the facade to declare leadingVararg; methods were: ${facts.methodSignatures}"
        }) {
            leadingVarargMember.shouldNotBeNull()
        }
        leadingVararg.descriptor shouldEqual Descriptor("(Lscala/collection/immutable/Seq;I)I")
        varargsFlaggedMembers.shouldBeEmpty()

        directResult.shouldCompile()
        directOutcome?.getOrThrow() shouldEqual 3

        spreadResult.shouldCompile()
        spreadOutcome?.getOrThrow() shouldEqual 2

        pairResult.shouldCompile()
        pairOutcome?.getOrThrow() shouldEqual 2

        controlResult.shouldCompile()
        controlOutcome?.getOrThrow() shouldEqual 4

        leadingResult.shouldCompile()
        leadingOutcome?.getOrThrow() shouldEqual 7

        directRefs
            .shouldReferenceMember(JvmInternalName(facadeInternalName), "echo", "(Lscala/collection/immutable/Seq;)I")
        directRefs shouldNotReferenceOwner JvmInternalName("kettle/vararg/EchoKt")
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `two colliding merge vararg overloads both link and execute with real T-star syntax`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "40-10-collision-rung3")

        // (b) the disambiguation succeeded -- neither a skip nor a decline for `merge`.
        val mergeSkips = d.skipped.filter { "merge" in it }
        val declinedDisambiguation = d.skipped.filter { "could not be given distinct JVM names" in it }

        // (c) the derived facade's own declared shape: two distinct, disambiguated names, no bare `merge`.
        val [facadeInternalName, facadeBytes] = facadeClassBytes(d.jar)
        val facts = ClassFileFacts.read(facadeBytes)
        val mergeStringMember = facts.methods.singleOrNull { it.name == NES($$"merge$vararg$String") }
        val mergePairMember = facts.methods.singleOrNull { it.name == NES($$"merge$vararg$Pair") }
        val bareMergeMembers = facts.methods.filter { it.name == NES("merge") }

        // (d) three consumer probes, each its own compilation unit / out-dir.
        val classpath = [d.jar, ConsumerJarOracle.kotlinStdlibJar]

        val mergeStringSrc = """
            package kettle.consumer.vararg
            object MergeStringProbe { def go(): Int = kettle.vararg.merge("a", "b", "c") }
        """.trimIndent()
        val mergeStringOutDir = tmp.resolve("out-merge-string")
        val mergeStringResult = ConsumerJarOracle.compileAgainst(
            mapOf("MergeStringProbe.scala" to mergeStringSrc),
            mergeStringOutDir,
            classpath,
        )

        val mergePairSrc = """
            package kettle.consumer.vararg
            object MergePairProbe {
              def go(): Int = kettle.vararg.merge(new kotlin.Pair[String, Int]("a", 1))
            }
        """.trimIndent()
        val mergePairOutDir = tmp.resolve("out-merge-pair")
        val mergePairResult = ConsumerJarOracle.compileAgainst(
            mapOf("MergePairProbe.scala" to mergePairSrc),
            mergePairOutDir,
            classpath,
        )

        val mergeSpreadCall = if (ScalaVersions.atLeast(ScalaOracle.scalaVersion, 3, 4)) {
            "kettle.vararg.merge(xs*)"
        } else {
            "kettle.vararg.merge(xs: _*)"
        }
        val mergeSpreadSrc = """
            package kettle.consumer.vararg
            object MergeSpreadProbe { def go(): Int = { val xs = Array("a", "b", "c"); $mergeSpreadCall } }
        """.trimIndent()
        val mergeSpreadOutDir = tmp.resolve("out-merge-spread")
        val mergeSpreadResult = ConsumerJarOracle.compileAgainst(
            mapOf("MergeSpreadProbe.scala" to mergeSpreadSrc),
            mergeSpreadOutDir,
            classpath,
        )

        fun runProbe(outDir: Path, objectFqn: String) = runCatching {
            ConsumerJarOracle.run(DerivedJarResult(d.jar, d.skipped), outDir, objectFqn, "go")
        }

        val mergeStringOutcome = ifOrNull(
            mergeStringResult.success,
        ) { runProbe(mergeStringOutDir, "kettle.consumer.vararg.MergeStringProbe") }
        val mergePairOutcome =
            ifOrNull(mergePairResult.success) { runProbe(mergePairOutDir, "kettle.consumer.vararg.MergePairProbe") }
        val mergeSpreadOutcome = ifOrNull(
            mergeSpreadResult.success,
        ) { runProbe(mergeSpreadOutDir, "kettle.consumer.vararg.MergeSpreadProbe") }

        // (e) the call-site shape: each probe reaches its OWN disambiguated facade name, never EchoKt.
        val mergeStringRefs = if (mergeStringResult.success) {
            ClassFileFacts.referencesFrom(
                mergeStringOutDir,
                NES("kettle/vararg/"),
            )
        } else {
            []
        }
        val mergePairRefs = if (mergePairResult.success) {
            ClassFileFacts.referencesFrom(
                mergePairOutDir,
                NES("kettle/vararg/"),
            )
        } else {
            []
        }

        // (f) record EVERYTHING before any assertion -- this SAME base name overwrites deriveRecording's
        // own earlier write, so the derivation result line is repeated here rather than lost (reaching
        // this point at all already proves it, since deriveRecording's own getOrThrow() would have thrown
        // otherwise).
        VarargEvidence.record(
            "40-10-collision-rung3",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("fixture jar: $varargFixtureJar")
                appendLine("derived jar: ${d.jar}")
                appendLine("RESULT: derivation SUCCEEDED")
                appendLine("skipped (${d.skipped.size}): ${d.skipped}")
                appendLine("mergeSkips: $mergeSkips")
                appendLine("declinedDisambiguation: $declinedDisambiguation")
                appendLine()
                appendLine("facade internal name: $facadeInternalName")
                appendLine("facade declared methods: ${facts.methodSignatures}")
                appendLine($$"merge$vararg$String member: $$mergeStringMember")
                appendLine($$"merge$vararg$Pair member: $$mergePairMember")
                appendLine("bare 'merge' members: $bareMergeMembers")
                appendLine()
                appendLine("=== MERGE STRING PROBE ===")
                appendLine(mergeStringSrc)
                appendLine("compile.success = ${mergeStringResult.success}")
                appendLine(mergeStringResult.output)
                appendLine("run outcome: $mergeStringOutcome")
                appendLine("referencesFrom(mergeStringOutDir, \"kettle/vararg/\") = $mergeStringRefs")
                appendLine()
                appendLine("=== MERGE PAIR PROBE ===")
                appendLine(mergePairSrc)
                appendLine("compile.success = ${mergePairResult.success}")
                appendLine(mergePairResult.output)
                appendLine("run outcome: $mergePairOutcome")
                appendLine("referencesFrom(mergePairOutDir, \"kettle/vararg/\") = $mergePairRefs")
                appendLine()
                appendLine("=== MERGE SPREAD PROBE ===")
                appendLine(mergeSpreadSrc)
                appendLine("compile.success = ${mergeSpreadResult.success}")
                appendLine(mergeSpreadResult.output)
                appendLine("run outcome: $mergeSpreadOutcome")
            },
        )

        // ---- Hard assertions: this is the GREEN proof, not a permissive baseline. ----

        withClue("expected no skip mentioning merge -- skipped: ${d.skipped}") {
            mergeSkips.shouldBeEmpty()
        }
        withClue("expected the disambiguation to SUCCEED for merge, not decline -- skipped: ${d.skipped}") {
            declinedDisambiguation.shouldBeEmpty()
        }

        val mergeString = withClue({
            $$"expected the facade to declare merge$vararg$String; methods were: $${facts.methodSignatures}"
        }) {
            mergeStringMember.shouldNotBeNull()
        }
        val mergePair = withClue({
            $$"expected the facade to declare merge$vararg$Pair; methods were: $${facts.methodSignatures}"
        }) {
            mergePairMember.shouldNotBeNull()
        }
        mergeString.descriptor shouldEqual Descriptor("(Lscala/collection/immutable/Seq;)I")
        mergePair.descriptor shouldEqual Descriptor("(Lscala/collection/immutable/Seq;)I")
        bareMergeMembers.shouldBeEmpty()

        mergeStringResult.shouldCompile()
        mergeStringOutcome?.getOrThrow() shouldEqual 3

        mergePairResult.shouldCompile()
        mergePairOutcome?.getOrThrow() shouldEqual 10

        mergeSpreadResult.shouldCompile()
        mergeSpreadOutcome?.getOrThrow() shouldEqual 3

        mergeStringRefs.shouldReferenceMember(
            JvmInternalName(facadeInternalName),
            $$"merge$vararg$String",
            "(Lscala/collection/immutable/Seq;)I",
        )
        mergePairRefs.shouldReferenceMember(
            JvmInternalName(facadeInternalName),
            $$"merge$vararg$Pair",
            "(Lscala/collection/immutable/Seq;)I",
        )
        mergeStringRefs shouldNotReferenceOwner JvmInternalName("kettle/vararg/EchoKt")
        mergePairRefs shouldNotReferenceOwner JvmInternalName("kettle/vararg/EchoKt")
    }

    /** Reads `kettle/vararg/EchoKt.class` directly out of the plain (pre-derivation) fixture jar -- the real,
     *  plain-kotlinc-compiled bytecode, not anything Kettle produced. */
    private fun plainEchoKtFacts(): ClassFacts =
        ClassFileFacts.read(ZipFile(varargFixtureJar.toFile()).getBytes("kettle/vararg/EchoKt.class").shouldNotBeNull())

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a bounded vararg element erases to its bound and a Scala T-star call executes`(
        @TempDir tmp: Path,
    ) {
        // Ground truth (SC2): the real, plain-kotlinc-compiled host descriptors -- read directly, the
        // javap-equivalent real-bytecode check. (Also confirmed by hand via
        // `javap -p -s -cp <fixture jar> kettle.vararg.EchoKt`; the measured lines are recorded in SUMMARY.)
        val plainFacts = plainEchoKtFacts()
        val sortedOfHost = plainFacts.methods.singleOrNull { it.name == NES("sortedOf") }
        val maxOfAllHost = plainFacts.methods.singleOrNull { it.name == NES("maxOfAll") }
        val totalLengthHost = plainFacts.methods.singleOrNull { it.name == NES("totalLength") }
        sortedOfHost?.descriptor shouldEqual Descriptor("([Ljava/lang/Comparable;)Ljava/util/List;")
        maxOfAllHost?.descriptor shouldEqual
            Descriptor("(Ljava/lang/Comparable;[Ljava/lang/Comparable;)Ljava/lang/Comparable;")
        totalLengthHost?.descriptor shouldEqual Descriptor("([Ljava/lang/CharSequence;)I")

        val d = deriveRecording(tmp, "bounded-vararg")

        // Derivation health: a skip here is exactly the pre-fix symptom -- the forwarder's computed host
        // descriptor (Object-erased) found no real member, since the real member is Comparable/CharSequence-erased.
        val concerning = ["sortedOf", "maxOfAll", "totalLength"]
        val unexpectedSkips = d.skipped.filter { skip -> concerning.any { it in skip } }
        val unexpectedMapperUnsupported = d.mapperUnsupported.filter { u ->
            concerning.any { it in u.declarationName.toString() }
        }

        // Facade shape: the derived module facade declares each with a Seq-shaped parameter and no
        // ACC_VARARGS flag.
        val [facadeInternalName, facadeBytes] = facadeClassBytes(d.jar)
        val facts = ClassFileFacts.read(facadeBytes)
        val sortedOfMember = facts.methods.singleOrNull { it.name == NES("sortedOf") }
        val maxOfAllMember = facts.methods.singleOrNull { it.name == NES("maxOfAll") }
        val totalLengthMember = facts.methods.singleOrNull { it.name == NES("totalLength") }
        val varargsFlaggedMembers = facts.methods.filter {
            it.name.toString() in concerning && it.access and Opcodes.ACC_VARARGS != 0
        }

        val classpath = [d.jar, ConsumerJarOracle.kotlinStdlibJar]

        val sortedSrc = """
            package kettle.consumer.vararg
            object SortedProbe { def go(): String = kettle.vararg.sortedOf("c", "a", "b").toString }
        """.trimIndent()
        val sortedOutDir = tmp.resolve("out-sorted")
        val sortedResult = ConsumerJarOracle.compileAgainst(
            mapOf("SortedProbe.scala" to sortedSrc),
            sortedOutDir,
            classpath,
        )

        val maxSrc = """
            package kettle.consumer.vararg
            object MaxProbe { def go(): String = kettle.vararg.maxOfAll("b", "d", "a") }
        """.trimIndent()
        val maxOutDir = tmp.resolve("out-max")
        val maxResult = ConsumerJarOracle.compileAgainst(mapOf("MaxProbe.scala" to maxSrc), maxOutDir, classpath)

        val maxSpreadCall = if (ScalaVersions.atLeast(ScalaOracle.scalaVersion, 3, 4)) {
            "kettle.vararg.maxOfAll(\"a\", xs*)"
        } else {
            "kettle.vararg.maxOfAll(\"a\", xs: _*)"
        }
        val maxSpreadSrc = """
            package kettle.consumer.vararg
            object MaxSpreadProbe { def go(): String = { val xs = Array("x", "z", "y"); $maxSpreadCall } }
        """.trimIndent()
        val maxSpreadOutDir = tmp.resolve("out-max-spread")
        val maxSpreadResult = ConsumerJarOracle.compileAgainst(
            mapOf("MaxSpreadProbe.scala" to maxSpreadSrc),
            maxSpreadOutDir,
            classpath,
        )

        val lengthSrc = """
            package kettle.consumer.vararg
            object LengthProbe { def go(): Int = kettle.vararg.totalLength("ab", "cde") }
        """.trimIndent()
        val lengthOutDir = tmp.resolve("out-length")
        val lengthResult = ConsumerJarOracle.compileAgainst(
            mapOf("LengthProbe.scala" to lengthSrc),
            lengthOutDir,
            classpath,
        )

        fun runProbe(outDir: Path, objectFqn: String) = runCatching {
            ConsumerJarOracle.run(DerivedJarResult(d.jar, d.skipped), outDir, objectFqn, "go")
        }

        val sortedOutcome =
            ifOrNull(sortedResult.success) { runProbe(sortedOutDir, "kettle.consumer.vararg.SortedProbe") }
        val maxOutcome = ifOrNull(maxResult.success) { runProbe(maxOutDir, "kettle.consumer.vararg.MaxProbe") }
        val maxSpreadOutcome =
            ifOrNull(maxSpreadResult.success) { runProbe(maxSpreadOutDir, "kettle.consumer.vararg.MaxSpreadProbe") }
        val lengthOutcome =
            ifOrNull(lengthResult.success) { runProbe(lengthOutDir, "kettle.consumer.vararg.LengthProbe") }

        // Call-site shape: the SortedProbe's own call site reaches the facade's Seq-shaped sortedOf, never
        // EchoKt directly.
        val sortedRefs = if (sortedResult.success) {
            ClassFileFacts.referencesFrom(sortedOutDir, NES("kettle/vararg/"))
        } else {
            []
        }
        val sortedRefsToSeqSortedOf = sortedRefs.filter {
            it.ownerInternalName == JvmInternalName(facadeInternalName) && it.name == NES("sortedOf") &&
                "Lscala/collection/immutable/Seq;" in it.descriptor
        }

        // Record EVERYTHING before any assertion -- a red run must never destroy its own evidence.
        VarargEvidence.record(
            "bounded-vararg-consumer",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("fixture jar: $varargFixtureJar")
                appendLine("derived jar: ${d.jar}")
                appendLine("skipped (${d.skipped.size}): ${d.skipped}")
                appendLine("mapperUnsupported (${d.mapperUnsupported.size}):")
                d.mapperUnsupported.forEach { appendLine("  $it") }
                appendLine("unexpectedSkips (mentioning sortedOf/maxOfAll/totalLength): $unexpectedSkips")
                appendLine("unexpectedMapperUnsupported: $unexpectedMapperUnsupported")
                appendLine()
                appendLine("plain EchoKt sortedOf host descriptor: ${sortedOfHost?.descriptor}")
                appendLine("plain EchoKt maxOfAll host descriptor: ${maxOfAllHost?.descriptor}")
                appendLine("plain EchoKt totalLength host descriptor: ${totalLengthHost?.descriptor}")
                appendLine()
                appendLine("facade internal name: $facadeInternalName")
                appendLine("facade declared methods: ${facts.methodSignatures}")
                appendLine("sortedOf member: $sortedOfMember")
                appendLine("maxOfAll member: $maxOfAllMember")
                appendLine("totalLength member: $totalLengthMember")
                appendLine("varargsFlaggedMembers: $varargsFlaggedMembers")
                appendLine()
                appendLine("=== SORTED PROBE ===")
                appendLine(sortedSrc)
                appendLine("compile.success = ${sortedResult.success}")
                appendLine(sortedResult.output)
                appendLine("run outcome: $sortedOutcome")
                appendLine("referencesFrom(sortedOutDir, \"kettle/vararg/\") = $sortedRefs")
                appendLine()
                appendLine("=== MAX PROBE ===")
                appendLine(maxSrc)
                appendLine("compile.success = ${maxResult.success}")
                appendLine(maxResult.output)
                appendLine("run outcome: $maxOutcome")
                appendLine()
                appendLine("=== MAX SPREAD PROBE ===")
                appendLine(maxSpreadSrc)
                appendLine("compile.success = ${maxSpreadResult.success}")
                appendLine(maxSpreadResult.output)
                appendLine("run outcome: $maxSpreadOutcome")
                appendLine()
                appendLine("=== LENGTH PROBE ===")
                appendLine(lengthSrc)
                appendLine("compile.success = ${lengthResult.success}")
                appendLine(lengthResult.output)
                appendLine("run outcome: $lengthOutcome")
            },
        )

        // ---- Hard assertions: this is the GREEN proof, not a permissive baseline. ----

        withClue("unexpected skips: $unexpectedSkips (full skipped: ${d.skipped})") {
            unexpectedSkips.shouldBeEmpty()
        }
        withClue("unexpected mapperUnsupported: $unexpectedMapperUnsupported (full: ${d.mapperUnsupported})") {
            unexpectedMapperUnsupported.shouldBeEmpty()
        }

        val sortedOf = withClue({
            "expected the facade to declare sortedOf; methods were: ${facts.methodSignatures}"
        }) {
            sortedOfMember.shouldNotBeNull()
        }
        val maxOfAll = withClue({
            "expected the facade to declare maxOfAll; methods were: ${facts.methodSignatures}"
        }) {
            maxOfAllMember.shouldNotBeNull()
        }
        val totalLength = withClue({
            "expected the facade to declare totalLength; methods were: ${facts.methodSignatures}"
        }) {
            totalLengthMember.shouldNotBeNull()
        }
        sortedOf.descriptor.toString() shouldContain "Lscala/collection/immutable/Seq;"
        maxOfAll.descriptor.toString() shouldContain "Lscala/collection/immutable/Seq;"
        totalLength.descriptor.toString() shouldContain "Lscala/collection/immutable/Seq;"
        varargsFlaggedMembers.shouldBeEmpty()

        sortedResult.shouldCompile()
        sortedOutcome?.getOrThrow() shouldEqual "[a, b, c]"

        maxResult.shouldCompile()
        maxOutcome?.getOrThrow() shouldEqual "d"

        maxSpreadResult.shouldCompile()
        maxSpreadOutcome?.getOrThrow() shouldEqual "z"

        lengthResult.shouldCompile()
        lengthOutcome?.getOrThrow() shouldEqual 5

        withClue(
            "expected the Sorted probe's own call site to reach $facadeInternalName.sortedOf with a Seq-shaped " +
                "descriptor; refs were: $sortedRefs",
        ) {
            sortedRefsToSeqSortedOf.shouldNotBeEmpty()
        }
        sortedRefs shouldNotReferenceOwner JvmInternalName("kettle/vararg/EchoKt")
    }
}
