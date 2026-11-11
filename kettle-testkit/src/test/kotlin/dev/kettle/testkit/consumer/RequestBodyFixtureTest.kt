package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The SYNTHETIC half of the ByteArray/abstract-member regression bar (the real-`okhttp-jvm` half is
 * `RequestBodyConsumerProofTest`; both are required, neither substitutes for the other). Drives the REAL
 * production [DerivedJarAssembler] over the plain-kotlinc `requestBodyFixture` jar and proves each shape
 * with real `scalac -Werror` (via [ConsumerJarOracle.compileAgainst]) plus real JVM EXECUTION (via
 * [ConsumerJarOracle.run]) — never `.success` alone.
 *
 * Root causes are established with HIGH confidence (real dotc source citation + real, reverted
 * `kettle-mapper` / `kettle-tasty-emitter` patches + real scalac 3.3.8 compile/execute); this file is the
 * committed, re-runnable proof, NOT a re-investigation.
 *
 * **EXPECTED STATE UNTIL THE FIXES LAND: this class is RED.**
 * - `the requestBody fixture jar carries the measured primitive-array descriptors and abstract flags` —
 *   the fixture shape guard — is GREEN from the start (it guards the fixture itself, not Kettle).
 * - `a Scala subclass that omits a genuinely abstract member is still rejected` — the anti-vacuity
 *   guard — is GREEN both before and after the fix.
 * - `all three ByteBody create overloads resolve and execute` and
 *   `the clean String overload alone is poisoned today and clean after the fix` and
 *   `all eight primitive array types resolve and execute` go GREEN with an 8-entry
 *   `Scala3TypeMapping` primitive-array table.
 * - `a Scala subclass implements only the genuinely abstract members` goes GREEN with `isAbstract`
 *   threading + placeholder-rhs emission in `defDef()` / `valDef()`.
 *
 * The two RED signatures, both reproduced against real scalac 3.3.8:
 * ```
 *   Cannot resolve reference to type kotlin.type.<X>Array.
 *   The classfile defining the type might be missing from the classpath.
 *
 *   class Sub needs to be abstract, since:
 *   it has N unimplemented members.
 *     def sha256Like(): String = ???
 *     ...
 * ```
 */
class RequestBodyFixtureTest {
    private val requestBodyFixtureJar: Path = Path.of(
        System.getProperty("kettle.requestBodyFixture.jar")
            ?: error("kettle.requestBodyFixture.jar is not set -- the test task must inject the fixture jar"),
    )

    /** Drives the fixture jar through the REAL production assembler. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
        plainJar = requestBodyFixtureJar,
        classpath = [],
        workRoot = tmp.resolve("work"),
        outJar = tmp.resolve("request-body-fixture-derived.jar"),
    )

    /** The full derivation report — recorded BEFORE any assertion so a red run keeps its evidence. */
    private fun reportOf(d: DerivedJarAssembler.DerivedJar): String = buildString {
        appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
        appendLine("fixture jar: $requestBodyFixtureJar")
        appendLine(
            "report: patched=${d.report.patched.size} created=${d.report.created.size} " +
                "alreadyAttributed=${d.report.alreadyAttributed.size} " +
                "runtimeBacking.backed=${d.report.runtimeBacking.backed.size} " +
                "runtimeBacking.skipped=${d.report.runtimeBacking.skipped.size}",
        )
        appendLine("skipped (${d.skipped.size}): ${d.skipped}")
        appendLine("frontEndDiagnostics (${d.frontEndDiagnostics.size}):")
        d.frontEndDiagnostics.forEach { appendLine("  $it") }
        appendLine("mapperUnsupported (${d.mapperUnsupported.size}):")
        d.mapperUnsupported.forEach { appendLine("  $it") }
        appendLine(
            "derived .tasty entries: " +
                DerivedTastyInspector.tastyEntries(d.jar).keys.sorted(),
        )
    }

    private fun classBytesFromFixtureJar(entry: String): ByteArray =
        ZipFile(requestBodyFixtureJar.toFile()).getBytes(entry) ?: error("no $entry entry in $requestBodyFixtureJar")

    private fun classNode(entry: String): ClassNode {
        val node = ClassNode()
        ClassReader(classBytesFromFixtureJar(entry)).accept(node, ClassReader.SKIP_CODE)
        return node
    }

    /**
     * The root-caused signature, in any of the three forms real dotc 3.8.4 surfaces it:
     *  - `Cannot resolve reference to type kotlin.type.<X>Array` (overload-group completion, measured for
     *    the `ByteBody.create` overload cluster);
     *  - `could not resolve reference kotlin.<X>Array` / `Required: kotlin.<X>Array` (a plain, non-overloaded
     *    call like `AllArrays.bytes(...)` gets far enough to report a parameter type mismatch instead — the
     *    SAME missing `Scala3TypeMapping.BUILTINS` entry, a different dotc surface. Recorded here
     *    explicitly since the original reproduction used only the overloaded cluster).
     */
    private fun missingTypeSignature(output: String): String? =
        Regex("""Cannot resolve reference to type kotlin\.type\.(\w+)""")
            .find(output)
            ?.let { "Cannot resolve reference to type kotlin.type.${it.groupValues[1]}" }
            ?: Regex("""(?:could not resolve reference|Required:)\s+kotlin\.(\w*Array)""")
                .find(output)
                ?.let { "unresolvable reference kotlin.${it.groupValues[1]}" }

    /** Every printable-ASCII run of length >= [min] in [bytes] — a `strings`-style scan of a name table. */
    private fun printableRuns(bytes: ByteArray, min: Int = 3): List<String> {
        val runs = mutableListOf<String>()
        val sb = StringBuilder()
        for (b in bytes) {
            val c = b.toInt() and 0xFF
            if (c in 0x20..0x7E) {
                sb.append(c.toChar())
            } else {
                if (sb.length >= min) runs += sb.toString()
                sb.setLength(0)
            }
        }
        if (sb.length >= min) runs += sb.toString()
        return runs
    }

    // ---------------------------------------------------------------------------------------------
    // Method 1 — the fixture shape guard. GREEN from the start. Stops the whole bar going vacuous if
    // a future kotlinc changes what it emits.
    // ---------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the requestBody fixture jar carries the measured primitive-array descriptors and abstract flags`() {
        val allArrays = classNode("kettle/requestbody/AllArrays.class")
        val companion = classNode("kettle/requestbody/ByteBody\$Companion.class")
        val abstractBody = classNode("kettle/requestbody/AbstractBody.class")

        val allArrayDescriptors = allArrays.methods.map { "${it.name}${it.desc}" }
        val companionCreate = companion.methods.filter { it.name == "create" }.map { it.desc }
        val abstractBodyMethods = abstractBody.methods.map {
            "${it.name}${it.desc} abstract=${(it.access and Opcodes.ACC_ABSTRACT) != 0} " +
                "final=${(it.access and Opcodes.ACC_FINAL) != 0}"
        }
        RequestBodyEvidence.record(
            "32-01-fixture-shape-guard",
            buildString {
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("fixture jar: $requestBodyFixtureJar")
                appendLine("AllArrays methods: $allArrayDescriptors")
                appendLine("ByteBody\$Companion create descriptors: $companionCreate")
                appendLine("AbstractBody methods:")
                abstractBodyMethods.forEach { appendLine("  $it") }
            },
        )

        ["([B)", "([I)", "([J)", "([S)", "([F)", "([D)", "([Z)", "([C)"].forEach { desc ->
            withClue(
                "AllArrays must declare a method whose single parameter descriptor is $desc; " +
                    "actual methods=$allArrayDescriptors",
            ) {
                allArrays.methods.shouldExist { it.desc.startsWith(desc) }
            }
        }
        assertEquals(
            3,
            companion.methods.count { it.name == "create" },
            "ByteBody\$Companion must carry exactly three `create` methods; actual create descriptors=$companionCreate",
        )

        val abstractMethodNames = abstractBody.methods
            .filter {
                (it.access and Opcodes.ACC_ABSTRACT) != 0
            }.map { it.name }
            .toSet()
        ["contentTypeLike", "writeToLike", "getKindLike"].forEach { m ->
            withClue("AbstractBody.$m must be ACC_ABSTRACT in the real compiled bytecode; abstract methods=$abstractMethodNames") {
                abstractMethodNames shouldContain m
            }
        }
        ["contentLengthLike", "isDuplexLike", "isOneShotLike", "sha256Like"].forEach { m ->
            withClue(
                "AbstractBody.$m must NOT be ACC_ABSTRACT in the real compiled bytecode (it has a real body); " +
                    "abstract methods=$abstractMethodNames",
            ) {
                abstractMethodNames shouldNotContain m
            }
        }
        withClue("AbstractBody.sha256Like must be ACC_FINAL (Kotlin methods are final by default); methods=$abstractBodyMethods") {
            (abstractBody.methods.single { it.name == "sha256Like" }.access and Opcodes.ACC_FINAL) shouldNotBe 0
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Method 2 — all three overloads in ONE source; the CLEAN create(String) call is in the same
    // source, so "ALL overloads remain callable" is mechanically enforced. RED until the primitive-array
    // table fix, with `Cannot resolve reference to type kotlin.type.ByteArray`.
    // ---------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `all three ByteBody create overloads resolve and execute`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val src = """
            package kettle.consumer.requestbody

            object ByteBodyConsumer {
              def run(): String =
                kettle.requestbody.ByteBody.create("hello").describe() + "|" +
                kettle.requestbody.ByteBody.create(Array[Byte](1, 2, 3)).describe() + "|" +
                kettle.requestbody.ByteBody.create(Array[Int](1, 2, 3, 4)).describe()
            }
        """.trimIndent()
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("ByteBodyConsumer.scala" to src),
            tmp.resolve("out-bytebody"),
            [d.jar],
        )
        val signature = missingTypeSignature(result.output)
        RequestBodyEvidence.record(
            "32-01-fixture-bytebody-overloads",
            buildString {
                appendLine(reportOf(d))
                appendLine()
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine("root-caused signature: ${signature ?: "<not matched>"}")
                appendLine()
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            },
        )

        if (!result.success && signature == null) {
            throw AssertionError(
                "RequestBodyFixtureTest ByteBody-overloads probe FAILED on Scala ${ScalaOracle.scalaVersion} " +
                    "for a reason OTHER than the root-caused `Cannot resolve reference to type kotlin.type.<X>` " +
                    "-- this phase's reproduction may not be the one it owns. STOP and investigate.\n\n${result.output}",
            )
        }
        withClue(
            "expected all three ByteBody.create overloads to compile -Werror on Scala ${ScalaOracle.scalaVersion}. " +
                "Before the primitive-array table fix this is the required RED with signature: ${signature ?: "<not matched>"}\n\n${result.output}",
        ) {
            result.success.shouldBeTrue()
        }
        assertEquals(
            "s:hello|b:3|i:4",
            ConsumerJarOracle.run(
                DerivedJarResult(d.jar, d.skipped),
                tmp.resolve("out-bytebody"),
                "kettle.consumer.requestbody.ByteBodyConsumer",
                "run",
            ),
            "expected real JVM execution of all three ByteBody.create overloads to return \"s:hello|b:3|i:4\"",
        )
    }

    // ---------------------------------------------------------------------------------------------
    // Method 3 — the poisoning control: isolates the mechanism. ONLY create("hello") is called; it
    // fails TODAY purely because its broken siblings exist.
    // ---------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the clean String overload alone is poisoned today and clean after the fix`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val src = """
            package kettle.consumer.requestbody

            object ByteBodyCleanConsumer {
              def run(): String = kettle.requestbody.ByteBody.create("hello").describe()
            }
        """.trimIndent()
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("ByteBodyCleanConsumer.scala" to src),
            tmp.resolve("out-bytebody-clean"),
            [d.jar],
        )
        val signature = missingTypeSignature(result.output)
        RequestBodyEvidence.record(
            "32-01-fixture-bytebody-clean-control",
            buildString {
                appendLine(reportOf(d))
                appendLine()
                appendLine("compiled source (ONLY the clean create(String) overload is called):")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine("root-caused signature: ${signature ?: "<not matched>"}")
                appendLine()
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            },
        )

        if (!result.success && signature == null) {
            throw AssertionError(
                "RequestBodyFixtureTest clean-overload control FAILED on Scala ${ScalaOracle.scalaVersion} for a " +
                    "reason OTHER than the root-caused `Cannot resolve reference to type kotlin.type.<X>` -- this " +
                    "phase's reproduction may not be the one it owns. STOP and investigate.\n\n${result.output}",
            )
        }
        withClue(
            "expected the CLEAN create(String) call alone to compile -Werror on Scala ${ScalaOracle.scalaVersion}. " +
                "Before the primitive-array table fix this is the required RED -- the broken ByteArray/IntArray " +
                "siblings poison the whole `create` overload group in dotc's own resolution. Signature: " +
                "${signature ?: "<not matched>"}\n\n" +
                result.output,
        ) {
            result.success.shouldBeTrue()
        }
        assertEquals(
            "s:hello",
            ConsumerJarOracle.run(
                DerivedJarResult(d.jar, d.skipped),
                tmp.resolve("out-bytebody-clean"),
                "kettle.consumer.requestbody.ByteBodyCleanConsumer",
                "run",
            ),
            "expected real JVM execution of the clean create(String) overload to return \"s:hello\"",
        )
    }

    // ---------------------------------------------------------------------------------------------
    // Method 4 — exercises the WHOLE 8-row primitive-array table, not just ByteArray. Distinct
    // ascending lengths so a wrong dispatch shows up in the VALUE, not just a boolean.
    // ---------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `all eight primitive array types resolve and execute`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val src = """
            package kettle.consumer.requestbody

            object AllArraysConsumer {
              def run(): String = {
                val o = kettle.requestbody.AllArrays
                o.bytes(Array[Byte](1)).toString + "|" +
                o.ints(Array[Int](1, 2)).toString + "|" +
                o.longs(Array[Long](1L, 2L, 3L)).toString + "|" +
                o.shorts(Array[Short](1, 2, 3, 4)).toString + "|" +
                o.floats(Array[Float](1f, 2f, 3f, 4f, 5f)).toString + "|" +
                o.doubles(Array[Double](1d, 2d, 3d, 4d, 5d, 6d)).toString + "|" +
                o.booleans(Array[Boolean](true, false, true, false, true, false, true)).toString + "|" +
                o.chars(Array[Char]('a', 'b', 'c', 'd', 'e', 'f', 'g', 'h')).toString
              }
            }
        """.trimIndent()
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("AllArraysConsumer.scala" to src),
            tmp.resolve("out-allarrays"),
            [d.jar],
        )
        val signature = missingTypeSignature(result.output)

        val allArraysTasty = DerivedTastyInspector.tastyEntries(d.jar)["kettle/requestbody/AllArrays.tasty"]
        val nameRuns = allArraysTasty?.let { printableRuns(it) }.orEmpty()
        val arraySimpleNames = [
            "ByteArray",
            "IntArray",
            "LongArray",
            "ShortArray",
            "FloatArray",
            "DoubleArray",
            "BooleanArray",
            "CharArray",
        ]
        val leakedArrayNames = arraySimpleNames.filter { name -> nameRuns.any { it.contains(name) } }

        RequestBodyEvidence.record(
            "32-01-fixture-all-primitive-arrays",
            buildString {
                appendLine(reportOf(d))
                appendLine()
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine("root-caused signature: ${signature ?: "<not matched>"}")
                appendLine()
                appendLine("AllArrays.tasty present = ${allArraysTasty != null}")
                appendLine("AllArrays.tasty printable runs: $nameRuns")
                appendLine("leaked kotlin <X>Array simple names in the name table: $leakedArrayNames")
                appendLine()
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            },
        )

        if (!result.success && signature == null) {
            throw AssertionError(
                "RequestBodyFixtureTest all-primitive-arrays probe FAILED on Scala ${ScalaOracle.scalaVersion} for " +
                    "a reason OTHER than the root-caused `Cannot resolve reference to type kotlin.type.<X>Array` -- " +
                    "STOP and investigate.\n\n${result.output}",
            )
        }
        withClue(
            "expected all eight AllArrays primitive-array methods to compile -Werror on Scala " +
                "${ScalaOracle.scalaVersion}. Before the primitive-array table fix this is the required RED. " +
                "Signature: ${signature ?: "<not matched>"}\n\n${result.output}",
        ) {
            result.success.shouldBeTrue()
        }
        assertEquals(
            "1|2|3|4|5|6|7|8",
            ConsumerJarOracle.run(
                DerivedJarResult(d.jar, d.skipped),
                tmp.resolve("out-allarrays"),
                "kettle.consumer.requestbody.AllArraysConsumer",
                "run",
            ),
            "expected real JVM execution of all eight primitive-array methods to return \"1|2|3|4|5|6|7|8\"",
        )
        withClue(
            "after the fix, the derived AllArrays.tasty name table must carry `Array` and NONE of the eight " +
                "kotlin `<X>Array` simple names; leaked=$leakedArrayNames runs=$nameRuns",
        ) {
            leakedArrayNames.shouldBeEmpty()
            nameRuns.shouldExist { it.contains("Array") }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Method 5 — the sharpest bar: a subclass overriding EXACTLY the three genuinely abstract members.
    // RED until the isAbstract fix: dotc wrongly lists the six CONCRETE members as unimplemented.
    // ---------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala subclass implements only the genuinely abstract members`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val src = """
            package kettle.consumer.requestbody

            class MyBody extends kettle.requestbody.AbstractBody("t1") {
              override def contentTypeLike(): String = "text/plain"
              override def writeToLike(sink: java.lang.StringBuilder): Unit = { sink.append("w"); () }
              override val kindLike: String = "k"
            }

            object AbstractBodyConsumer {
              def run(): String = {
                val b = new MyBody
                b.contentTypeLike() + "|" + b.contentLengthLike() + "|" + b.isDuplexLike() + "|" +
                  b.isOneShotLike() + "|" + b.sha256Like() + "|" + b.tag + "|" + b.derivedLabel + "|" + b.kindLike
              }
            }
        """.trimIndent()
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("AbstractBodyConsumer.scala" to src),
            tmp.resolve("out-abstractbody"),
            [d.jar],
        )

        val needsToBeAbstractBlock = Regex(
            """(?s)(needs to be abstract.*?)(\n\s*\n|\Z)""",
        ).find(result.output)?.groupValues?.get(1)
        // dotc renders the stub list as `      |       def <name>(): <T> = ???` / `val <name>: <T> = ???`
        // (a leading `|` gutter from the console renderer) -- match on the `def`/`val <name> ... = ???`
        // shape anywhere in the line, not a `startsWith`.
        val unimplementedLines = result.output.lines().filter {
            Regex(
                """\b(def|val)\s+\w+.*=\s*\?\?\?""",
            ).containsMatchIn(it)
        }
        val concreteMembers =
            ["contentLengthLike", "isDuplexLike", "isOneShotLike", "sha256Like", "tag", "derivedLabel"]
        val concreteWronglyUnimplemented = concreteMembers.filter { m ->
            result.output.lines().any {
                Regex("""\b(def|val)\s+""" + Regex.escape(m) + """\b.*=\s*\?\?\?""").containsMatchIn(it)
            }
        }

        RequestBodyEvidence.record(
            "32-01-fixture-abstract-subclass",
            buildString {
                appendLine(reportOf(d))
                appendLine()
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine()
                appendLine("needs to be abstract block:")
                appendLine(needsToBeAbstractBlock ?: "<not present>")
                appendLine()
                appendLine("unimplemented members dotc listed:")
                unimplementedLines.forEach { appendLine("  ${it.trim()}") }
                appendLine()
                appendLine(
                    "CONCRETE members wrongly listed as unimplemented (must be empty after the fix): $concreteWronglyUnimplemented",
                )
                appendLine()
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            },
        )

        // Unconditional, independent of result.success -- THIS is the assertion the isAbstract fix turns
        // green, and it is stated over the CONCRETE members specifically so an over-broad fix (making the
        // genuinely abstract members concrete too) is still caught by method 6 below.
        withClue(
            "dotc must NOT list any of $concreteMembers as unimplemented for a subclass that overrides only the " +
                "three genuinely-abstract members. Before the fix this is the required RED. " +
                "Wrongly listed: $concreteWronglyUnimplemented\n\n${result.output}",
        ) {
            concreteWronglyUnimplemented.shouldBeEmpty()
        }
        withClue(
            "expected a Scala subclass overriding only contentTypeLike/writeToLike/kindLike to compile -Werror " +
                "on Scala ${ScalaOracle.scalaVersion}. Before the fix this is the required RED.\n\n${result.output}",
        ) {
            result.success.shouldBeTrue()
        }
        assertEquals(
            "text/plain|-1|false|false|sha256:t1|t1|label:t1|k",
            ConsumerJarOracle.run(
                DerivedJarResult(d.jar, d.skipped),
                tmp.resolve("out-abstractbody"),
                "kettle.consumer.requestbody.AbstractBodyConsumer",
                "run",
            ),
            "expected real JVM execution of the subclass to return \"text/plain|-1|false|false|sha256:t1|t1|label:t1|k\"",
        )
    }

    // ---------------------------------------------------------------------------------------------
    // Method 6 — the anti-vacuity guard. A subclass that OMITS `kindLike` must STILL be rejected.
    // GREEN both before and after the fix; if it ever compiles, the fix has made a genuinely-abstract
    // member concrete and that is a hard failure.
    // ---------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala subclass that omits a genuinely abstract member is still rejected`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val src = """
            package kettle.consumer.requestbody

            class MyBodyMissingKind extends kettle.requestbody.AbstractBody("t2") {
              override def contentTypeLike(): String = "text/plain"
              override def writeToLike(sink: java.lang.StringBuilder): Unit = { sink.append("w"); () }
            }
        """.trimIndent()
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("MyBodyMissingKind.scala" to src),
            tmp.resolve("out-abstractbody-missing"),
            [d.jar],
        )
        RequestBodyEvidence.record(
            "32-01-fixture-abstract-subclass-anti-vacuity",
            buildString {
                appendLine(reportOf(d))
                appendLine()
                appendLine("compiled source (omits the genuinely-abstract kindLike):")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine()
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            },
        )

        withClue(
            "a Scala subclass that omits the genuinely-abstract `kindLike` MUST be rejected, before AND after " +
                "the fix. It compiled -- the fix has wrongly made a genuinely-abstract member concrete.\n\n${result.output}",
        ) {
            result.success.shouldBeFalse()
        }
        withClue("the rejection must name `kindLike` as the unimplemented member; actual output:\n${result.output}") {
            result.output shouldContain "kindLike"
        }
    }
}
