@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ClassFacts
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.ScalaVersions
import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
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
        System.getProperty("kettle.varargFixture.jar")
            ?: error("kettle.varargFixture.jar is not set -- the test task must inject the fixture jar"),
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
        val entry = zip.classFiles().firstOrNull {
            it.name.startsWith("kettle/vararg/") && it.name.endsWith($$"$package$.class")
        } ?: error($$"no kettle/vararg/*$package$.class entry found in $$jar")
        entry.name.removeSuffix(".class") to zip.getBytes(entry)!!
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala T-star call against the vararg fixture compiles and executes`(
        @TempDir tmp: Path,
    ) {
        val d = deriveRecording(tmp, "40-05-green-rung3")

        // (b) derivation health for THIS fixture's own members.
        val concerning = ["echo", "echoPairs", "countArray", "plain"]
        val unexpectedSkips = d.skipped.filter { skip -> concerning.any { it in skip } }
        val unexpectedMapperUnsupported = d.mapperUnsupported.filter { u ->
            concerning.any { it in u.declarationName }
        }
        val leadingVarargRefused = d.mapperUnsupported.any { "leadingVararg" in it.declarationName }
        val collisionDiagnostics = d.skipped.filter { "repeated parameters" in it }

        // (c) the derived facade's own declared shape.
        val [facadeInternalName, facadeBytes] = facadeClassBytes(d.jar)
        val facts = ClassFileFacts.read(facadeBytes)
        val echoMember = facts.methods.singleOrNull { it.name == "echo" }
        val echoPairsMember = facts.methods.singleOrNull { it.name == "echoPairs" }
        val countArrayMember = facts.methods.singleOrNull { it.name == "countArray" }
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

        // (e) the call-site shape the whole phase turns on.
        val directRefs = if (directResult.success) {
            ClassFileFacts.referencesFrom(directOutDir, "kettle/vararg/")
        } else {
            []
        }
        val directRefsToEchoKt = directRefs.filter { it.ownerInternalName == "kettle/vararg/EchoKt" }
        val directRefsToSeqEcho = directRefs.filter {
            it.ownerInternalName == facadeInternalName && it.name == "echo" &&
                it.descriptor == "(Lscala/collection/immutable/Seq;)I"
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
                appendLine("leadingVarargRefused: $leadingVarargRefused")
                appendLine("collisionDiagnostics: $collisionDiagnostics")
                appendLine()
                appendLine("facade internal name: $facadeInternalName")
                appendLine("facade declared methods: ${facts.methodSignatures}")
                appendLine("facade methods with the varargs access flag set: $varargsFlaggedMembers")
                appendLine("echo member: $echoMember")
                appendLine("echoPairs member: $echoPairsMember")
                appendLine("countArray member: $countArrayMember")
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
            },
        )

        // ---- Hard assertions: this is the GREEN proof, not a permissive baseline. ----

        withClue("unexpected skips: $unexpectedSkips (full skipped: ${d.skipped})") {
            unexpectedSkips.shouldBeEmpty()
        }
        withClue("unexpected mapperUnsupported: $unexpectedMapperUnsupported (full: ${d.mapperUnsupported})") {
            unexpectedMapperUnsupported.shouldBeEmpty()
        }
        withClue("expected leadingVararg to stay refused (non-last vararg); mapperUnsupported was: ${d.mapperUnsupported}") {
            leadingVarargRefused.shouldBeTrue()
        }
        withClue("unexpected vararg collision diagnostics: $collisionDiagnostics") {
            collisionDiagnostics.shouldBeEmpty()
        }

        requireNotNull(echoMember) { "expected the facade to declare echo; methods were: ${facts.methodSignatures}" }
        requireNotNull(
            echoPairsMember,
        ) { "expected the facade to declare echoPairs; methods were: ${facts.methodSignatures}" }
        requireNotNull(countArrayMember) {
            "expected the facade to declare countArray; methods were: ${facts.methodSignatures}"
        }
        echoMember.descriptor shouldBe "(Lscala/collection/immutable/Seq;)I"
        echoPairsMember.descriptor shouldBe "(Lscala/collection/immutable/Seq;)I"
        withClue("countArray is not a vararg -- unchanged") {
            countArrayMember.descriptor shouldBe "([Ljava/lang/String;)I"
        }
        withClue("no facade method may carry the varargs access flag: $varargsFlaggedMembers") {
            varargsFlaggedMembers.shouldBeEmpty()
        }

        withClue("expected the direct T* call to compile\n\n${directResult.output}") {
            directResult.success.shouldBeTrue()
        }
        withClue("echo(\"a\", \"b\", \"c\")") { directOutcome?.getOrThrow() shouldBe 3 }

        withClue("expected the spread call ($spreadCall) to compile\n\n${spreadResult.output}") {
            spreadResult.success.shouldBeTrue()
        }
        withClue("$spreadCall over a 2-element array") { spreadOutcome?.getOrThrow() shouldBe 2 }

        withClue("expected the parametrized-element T* call to compile\n\n${pairResult.output}") {
            pairResult.success.shouldBeTrue()
        }
        withClue("echoPairs(Pair(\"a\", 1), Pair(\"b\", 2))") { pairOutcome?.getOrThrow() shouldBe 2 }

        withClue("expected the array-free negative control to compile\n\n${controlResult.output}") {
            controlResult.success.shouldBeTrue()
        }
        withClue("plain(\"abcd\") -- the array-free negative control") { controlOutcome?.getOrThrow() shouldBe 4 }

        withClue(
            "expected the direct probe's own call site to reach $facadeInternalName.echo" +
                "(Lscala/collection/immutable/Seq;)I -- dotc's own measured erasure; refs were: $directRefs",
        ) {
            directRefsToSeqEcho.shouldNotBeEmpty()
        }
        withClue(
            "the consumer must reach the real method only through Kettle's own facade, never EchoKt directly; " +
                "refs to EchoKt were: $directRefsToEchoKt",
        ) {
            directRefsToEchoKt.shouldBeEmpty()
        }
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
        val mergeStringMember = facts.methods.singleOrNull { it.name == $$"merge$vararg$String" }
        val mergePairMember = facts.methods.singleOrNull { it.name == $$"merge$vararg$Pair" }
        val bareMergeMembers = facts.methods.filter { it.name == "merge" }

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
                "kettle/vararg/",
            )
        } else {
            []
        }
        val mergePairRefs = if (mergePairResult.success) {
            ClassFileFacts.referencesFrom(
                mergePairOutDir,
                "kettle/vararg/",
            )
        } else {
            []
        }
        val mergeStringRefsToEchoKt = mergeStringRefs.filter { it.ownerInternalName == "kettle/vararg/EchoKt" }
        val mergePairRefsToEchoKt = mergePairRefs.filter { it.ownerInternalName == "kettle/vararg/EchoKt" }
        val mergeStringRefsToFacade = mergeStringRefs.filter {
            it.ownerInternalName == facadeInternalName && it.name == $$"merge$vararg$String" &&
                it.descriptor == "(Lscala/collection/immutable/Seq;)I"
        }
        val mergePairRefsToFacade = mergePairRefs.filter {
            it.ownerInternalName == facadeInternalName && it.name == $$"merge$vararg$Pair" &&
                it.descriptor == "(Lscala/collection/immutable/Seq;)I"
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

        requireNotNull(mergeStringMember) {
            $$"expected the facade to declare merge$vararg$String; methods were: $${facts.methodSignatures}"
        }
        requireNotNull(mergePairMember) {
            $$"expected the facade to declare merge$vararg$Pair; methods were: $${facts.methodSignatures}"
        }
        mergeStringMember.descriptor shouldBe "(Lscala/collection/immutable/Seq;)I"
        mergePairMember.descriptor shouldBe "(Lscala/collection/immutable/Seq;)I"
        withClue("the facade must never declare a bare, ambiguous 'merge' -- members were: $bareMergeMembers") {
            bareMergeMembers.shouldBeEmpty()
        }

        withClue("expected merge(String*) T* call to compile\n\n${mergeStringResult.output}") {
            mergeStringResult.success.shouldBeTrue()
        }
        withClue("merge(\"a\", \"b\", \"c\")") { mergeStringOutcome?.getOrThrow() shouldBe 3 }

        withClue("expected merge(Pair*) T* call to compile\n\n${mergePairResult.output}") {
            mergePairResult.success.shouldBeTrue()
        }
        withClue("merge(Pair(\"a\", 1))") { mergePairOutcome?.getOrThrow() shouldBe 10 }

        withClue("expected the spread call ($mergeSpreadCall) to compile\n\n${mergeSpreadResult.output}") {
            mergeSpreadResult.success.shouldBeTrue()
        }
        withClue("$mergeSpreadCall over a 3-element array") { mergeSpreadOutcome?.getOrThrow() shouldBe 3 }

        withClue(
            $$"expected the MergeString probe's own call site to reach $$facadeInternalName.merge$vararg$String" +
                "(Lscala/collection/immutable/Seq;)I -- refs were: $mergeStringRefs",
        ) {
            mergeStringRefsToFacade.shouldNotBeEmpty()
        }
        withClue(
            $$"expected the MergePair probe's own call site to reach $$facadeInternalName.merge$vararg$Pair" +
                "(Lscala/collection/immutable/Seq;)I -- refs were: $mergePairRefs",
        ) {
            mergePairRefsToFacade.shouldNotBeEmpty()
        }
        withClue(
            "the MergeString consumer must reach the real method only through Kettle's own facade, never EchoKt " +
                "directly; refs to EchoKt were: $mergeStringRefsToEchoKt",
        ) {
            mergeStringRefsToEchoKt.shouldBeEmpty()
        }
        withClue(
            "the MergePair consumer must reach the real method only through Kettle's own facade, never EchoKt " +
                "directly; refs to EchoKt were: $mergePairRefsToEchoKt",
        ) {
            mergePairRefsToEchoKt.shouldBeEmpty()
        }
    }

    /** Reads `kettle/vararg/EchoKt.class` directly out of the plain (pre-derivation) fixture jar -- the real,
     *  plain-kotlinc-compiled bytecode, not anything Kettle produced. */
    private fun plainEchoKtFacts(): ClassFacts =
        ClassFileFacts.read(ZipFile(varargFixtureJar.toFile()).getBytes("kettle/vararg/EchoKt.class")!!)

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a bounded vararg element erases to its bound and a Scala T-star call executes`(
        @TempDir tmp: Path,
    ) {
        // Ground truth (SC2): the real, plain-kotlinc-compiled host descriptors -- read directly, the
        // javap-equivalent real-bytecode check. (Also confirmed by hand via
        // `javap -p -s -cp <fixture jar> kettle.vararg.EchoKt`; the measured lines are recorded in SUMMARY.)
        val plainFacts = plainEchoKtFacts()
        val sortedOfHost = plainFacts.methods.singleOrNull { it.name == "sortedOf" }
        val maxOfAllHost = plainFacts.methods.singleOrNull { it.name == "maxOfAll" }
        val totalLengthHost = plainFacts.methods.singleOrNull { it.name == "totalLength" }
        sortedOfHost?.descriptor shouldBe "([Ljava/lang/Comparable;)Ljava/util/List;"
        maxOfAllHost?.descriptor shouldBe "(Ljava/lang/Comparable;[Ljava/lang/Comparable;)Ljava/lang/Comparable;"
        totalLengthHost?.descriptor shouldBe "([Ljava/lang/CharSequence;)I"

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
        val sortedOfMember = facts.methods.singleOrNull { it.name == "sortedOf" }
        val maxOfAllMember = facts.methods.singleOrNull { it.name == "maxOfAll" }
        val totalLengthMember = facts.methods.singleOrNull { it.name == "totalLength" }
        val varargsFlaggedMembers = facts.methods.filter {
            it.name in concerning && it.access and Opcodes.ACC_VARARGS != 0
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
            ClassFileFacts.referencesFrom(sortedOutDir, "kettle/vararg/")
        } else {
            []
        }
        val sortedRefsToEchoKt = sortedRefs.filter { it.ownerInternalName == "kettle/vararg/EchoKt" }
        val sortedRefsToSeqSortedOf = sortedRefs.filter {
            it.ownerInternalName == facadeInternalName && it.name == "sortedOf" &&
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

        requireNotNull(
            sortedOfMember,
        ) { "expected the facade to declare sortedOf; methods were: ${facts.methodSignatures}" }
        requireNotNull(
            maxOfAllMember,
        ) { "expected the facade to declare maxOfAll; methods were: ${facts.methodSignatures}" }
        requireNotNull(totalLengthMember) {
            "expected the facade to declare totalLength; methods were: ${facts.methodSignatures}"
        }
        withClue("sortedOf facade descriptor was ${sortedOfMember.descriptor}") {
            sortedOfMember.descriptor shouldContain "Lscala/collection/immutable/Seq;"
        }
        withClue("maxOfAll facade descriptor was ${maxOfAllMember.descriptor}") {
            maxOfAllMember.descriptor shouldContain "Lscala/collection/immutable/Seq;"
        }
        withClue("totalLength facade descriptor was ${totalLengthMember.descriptor}") {
            totalLengthMember.descriptor shouldContain "Lscala/collection/immutable/Seq;"
        }
        withClue("no facade method may carry the varargs access flag: $varargsFlaggedMembers") {
            varargsFlaggedMembers.shouldBeEmpty()
        }

        withClue("expected the sortedOf T* call to compile\n\n${sortedResult.output}") {
            sortedResult.success.shouldBeTrue()
        }
        withClue("sortedOf(\"c\", \"a\", \"b\").toString") { sortedOutcome?.getOrThrow() shouldBe "[a, b, c]" }

        withClue("expected the maxOfAll T* call to compile\n\n${maxResult.output}") {
            maxResult.success.shouldBeTrue()
        }
        withClue("maxOfAll(\"b\", \"d\", \"a\")") { maxOutcome?.getOrThrow() shouldBe "d" }

        withClue("expected the spread call ($maxSpreadCall) to compile\n\n${maxSpreadResult.output}") {
            maxSpreadResult.success.shouldBeTrue()
        }
        withClue("$maxSpreadCall over a 3-element array plus a leading bounded param") {
            maxSpreadOutcome?.getOrThrow() shouldBe "z"
        }

        withClue("expected the totalLength T* call to compile\n\n${lengthResult.output}") {
            lengthResult.success.shouldBeTrue()
        }
        withClue("totalLength(\"ab\", \"cde\")") { lengthOutcome?.getOrThrow() shouldBe 5 }

        withClue(
            "expected the Sorted probe's own call site to reach $facadeInternalName.sortedOf with a Seq-shaped " +
                "descriptor; refs were: $sortedRefs",
        ) {
            sortedRefsToSeqSortedOf.shouldNotBeEmpty()
        }
        withClue(
            "the consumer must reach the real method only through Kettle's own facade, never EchoKt directly; " +
                "refs to EchoKt were: $sortedRefsToEchoKt",
        ) {
            sortedRefsToEchoKt.shouldBeEmpty()
        }
    }
}
