package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.lang.reflect.InvocationTargetException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption

/**
 * Real JVM dispatch through intersection-bound type parameters. kotlinc erases an all-interface bound to the
 * first-declared interface, while dotc's call site picks the lexicographically first. Where they coincide, or a
 * class bound is present, Scala calls work; where they differ, a Scala-side call or construction fails to link
 * (pinned below as a known limitation).
 */
class IntersectionBoundDispatchAcceptanceTest {
    private companion object {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        //language=kotlin
        const val FIXTURE_SOURCE = """
            package kettle.sample

            interface Named { fun name(): String }
            interface Aged { fun age(): Int }
            open class Animal(val tag: String)

            class Person(private val n: String, private val a: Int) : Named, Aged {
                override fun name(): String = n
                override fun age(): Int = a
            }

            class Dog(tag: String, private val a: Int) : Animal(tag), Aged { override fun age(): Int = a }

            class Pick<T>(val first: T, val second: T) where T : Named, T : Aged {
                fun total(): Int = first.age() + second.age()
                fun label(): String = first.name() + "+" + second.name()
            }

            object PickFactory { fun make(): Pick<Person> = Pick(Person("ann", 3), Person("bob", 4)) }
            object Describe { fun <T> describe(t: T): String where T : Aged, T : Named = t.name() + ":" + t.age() }
            object DescribeReversed { fun <T> describe(t: T): String where T : Named, T : Aged = t.name() + ":" + t.age() }
            object MixedPick { fun <T> pick(t: T): String where T : Aged, T : Animal = t.tag + ":" + t.age() }
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Bounds.kt" to FIXTURE_SOURCE.trimIndent())

    /** Compiles one Scala object under `-Werror` against the emitted TASTY, then invokes its `run` method. */
    private fun compileAndRun(
        tmp: Path,
        out: KettleEmittedOutput,
        dirName: String,
        fileName: String,
        source: String,
        fqn: String,
    ): Any? {
        val consumerOut = Files.createDirectories(tmp.resolve(dirName))
        val compiled = ScalaOracle.compile(
            mapOf(fileName to source),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(
            compiled.success,
            "expected $fqn to compile against the emitted intersection-bound TASTY:\n" + compiled.output,
        )
        return ScalaOracle.invokeObjectMethod(
            listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
            fqn,
            "run",
        )
    }

    private fun methodDescriptors(classBytes: ByteArray, name: String): List<String> {
        val found = mutableListOf<String>()
        ClassReader(classBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    methodName: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    if (methodName == name) found += descriptor
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return found
    }

    @Test
    fun `a Kotlin-built all-interface intersection-bound value dispatches through T from Scala`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val result = compileAndRun(
            tmp,
            out,
            "safe-run",
            "SafeRun.scala",
            """
            package kettle.consumer
            object SafeRun {
              def run: String = {
                val p = kettle.sample.PickFactory.make()
                s"${'$'}{p.total()},${'$'}{p.label()}"
              }
            }
            """.trimIndent(),
            "kettle.consumer.SafeRun",
        )
        assertEquals("7,ann+bob", result)
    }

    @Test
    fun `a Scala call into an all-interface method bound executes when declaration order matches dotc's choice`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val result = compileAndRun(
            tmp,
            out,
            "aligned-run",
            "AlignedRun.scala",
            """
            package kettle.consumer
            object AlignedRun {
              def run: String = kettle.sample.Describe.describe[kettle.sample.Person](new kettle.sample.Person("ann", 3))
            }
            """.trimIndent(),
            "kettle.consumer.AlignedRun",
        )
        assertEquals("ann:3", result)
    }

    @Test
    fun `a Scala call into a mixed class and interface method bound declared interface-first executes`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val result = compileAndRun(
            tmp,
            out,
            "mixed-run",
            "MixedRun.scala",
            """
            package kettle.consumer
            object MixedRun {
              def run: String = kettle.sample.MixedPick.pick[kettle.sample.Dog](new kettle.sample.Dog("rex", 5))
            }
            """.trimIndent(),
            "kettle.consumer.MixedRun",
        )
        assertEquals("rex:5", result)
    }

    @Test
    fun `emits every intersection-bound declaration with no warnings or runtime-backing skips`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val warningsText = out.kettleWarnings.joinToString("\n")
        val namesOfInterest = listOf("Pick", "Describe", "DescribeReversed", "MixedPick")

        for (n in namesOfInterest) {
            assertTrue(
                out.kettleWarnings.none { it.contains(n) },
                "expected no Kettle warning naming $n; got:\n$warningsText",
            )
        }
        val skipped = out.attribution.runtimeBacking.skipped
        for (n in namesOfInterest) {
            assertTrue(skipped.none { it.contains(n) }, "expected no runtime-backing skip naming $n; got: $skipped")
        }

        val mixedPickBytes = Files.readAllBytes(out.classesDir.resolve("kettle/sample/MixedPick$.class"))
        assertTrue(
            methodDescriptors(mixedPickBytes, "pick").contains("(Lkettle/sample/Animal;)Ljava/lang/String;"),
            "expected MixedPick\$.pick's forwarder to erase T to Animal; got: ${
                methodDescriptors(
                    mixedPickBytes,
                    "pick",
                )
            }",
        )

        val describeBytes = Files.readAllBytes(out.classesDir.resolve("kettle/sample/Describe$.class"))
        assertTrue(
            methodDescriptors(describeBytes, "describe").contains("(Lkettle/sample/Aged;)Ljava/lang/String;"),
            "expected Describe\$.describe's forwarder to erase T to Aged; got: ${
                methodDescriptors(
                    describeBytes,
                    "describe",
                )
            }",
        )

        val describeReversedBytes = Files.readAllBytes(out.classesDir.resolve("kettle/sample/DescribeReversed$.class"))
        assertTrue(
            methodDescriptors(describeReversedBytes, "describe").contains("(Lkettle/sample/Named;)Ljava/lang/String;"),
            "expected DescribeReversed$.describe's forwarder to erase T to Named; got: " +
                "${methodDescriptors(describeReversedBytes, "describe")}",
        )

        val groundTruthDir = Path.of("build/ground-truth/intersection-bound")
        Files.createDirectories(groundTruthDir)
        listOf(
            "MixedPick.class",
            "MixedPick$.class",
            "Describe.class",
            "Describe$.class",
            "DescribeReversed.class",
            "DescribeReversed$.class",
            "Pick.class",
        ).forEach { fileName ->
            Files.copy(
                out.classesDir.resolve("kettle/sample/$fileName"),
                groundTruthDir.resolve(fileName),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
    }

    /**
     * dotc erases `Named & Aged` to `Aged` (lexicographic); kotlinc erases to the first-declared `Named`.
     * Reordering the emitted intersection cannot change dotc's own caller-side choice — a real, structurally
     * open divergence, measured and pinned here rather than hidden.
     */
    @Test
    fun `known limitation - a Scala-side call or construction whose interface order differs from dotc's choice fails to link`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val consumerOut = Files.createDirectories(tmp.resolve("open-case"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "ReversedRun.scala" to """
                    package kettle.consumer
                    object ReversedRun {
                      def run: String = kettle.sample.DescribeReversed.describe[kettle.sample.Person](new kettle.sample.Person("ann", 3))
                    }
                """.trimIndent(),
                "ConstructRun.scala" to """
                    package kettle.consumer
                    object ConstructRun {
                      def run: Int = new kettle.sample.Pick[kettle.sample.Person](new kettle.sample.Person("a", 1), new kettle.sample.Person("b", 2)).total()
                    }
                """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
        )
        assertTrue(
            compiled.success,
            "expected both open-case call sites to TYPECHECK — the divergence only bites at link time:\n" +
                compiled.output,
        )

        val reversedError = assertThrows(InvocationTargetException::class.java) {
            ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.ReversedRun",
                "run",
            )
        }
        assertTrue(
            reversedError.cause is NoSuchMethodError,
            "expected NoSuchMethodError; got ${reversedError.cause}",
        )
        assertTrue(
            reversedError.cause?.message?.contains("describe") == true,
            "expected the exception message to name describe; got ${reversedError.cause?.message}",
        )

        val constructError = assertThrows(InvocationTargetException::class.java) {
            ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.ConstructRun",
                "run",
            )
        }
        assertTrue(
            constructError.cause is NoSuchMethodError,
            "expected NoSuchMethodError; got ${constructError.cause}",
        )
        assertTrue(
            constructError.cause?.message?.contains("<init>") == true,
            "expected the exception message to name <init>; got ${constructError.cause?.message}",
        )
    }
}
