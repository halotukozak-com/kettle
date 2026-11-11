package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * Emit-time shape of intersection-bound type parameters. kotlinc erases an all-interface bound to the
 * first-declared interface, while dotc's call site picks the lexicographically first. Where they coincide, or a
 * class bound is present, Scala calls work; where they differ, a Scala-side call or construction fails to link.
 * The Scala-consumer dispatch legs, including that known limitation, live in the `intersect-*` plugin-derive
 * fixtures.
 */
class IntersectionBoundDispatchAcceptanceTest {
    companion {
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

    private fun methodDescriptors(classBytes: ByteArray, name: String): List<String> = buildList {
        ClassReader(classBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    methodName: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    if (methodName == name) this@buildList += descriptor
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
    }

    @Test
    fun `emits every intersection-bound declaration with no warnings or runtime-backing skips`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val namesOfInterest = ["Pick", "Describe", "DescribeReversed", "MixedPick"]

        for (n in namesOfInterest) {
            withClue("expected no Kettle warning naming $n") {
                out.kettleWarnings.filter { n in it }.shouldBeEmpty()
            }
        }
        val skipped = out.attribution.runtimeBacking.skipped
        for (n in namesOfInterest) {
            withClue("expected no runtime-backing skip naming $n") { skipped.filter { n in it }.shouldBeEmpty() }
        }

        val mixedPickBytes = Files.readAllBytes(out.classesDir.resolve("kettle/sample/MixedPick$.class"))
        withClue($$"expected MixedPick$.pick's forwarder to erase T to Animal") {
            methodDescriptors(mixedPickBytes, "pick") shouldContain "(Lkettle/sample/Animal;)Ljava/lang/String;"
        }

        val describeBytes = Files.readAllBytes(out.classesDir.resolve("kettle/sample/Describe$.class"))
        withClue($$"expected Describe$.describe's forwarder to erase T to Aged") {
            methodDescriptors(describeBytes, "describe") shouldContain "(Lkettle/sample/Aged;)Ljava/lang/String;"
        }

        val describeReversedBytes = Files.readAllBytes(out.classesDir.resolve("kettle/sample/DescribeReversed$.class"))
        withClue($$"expected DescribeReversed$.describe's forwarder to erase T to Named") {
            methodDescriptors(describeReversedBytes, "describe") shouldContain
                "(Lkettle/sample/Named;)Ljava/lang/String;"
        }

        val groundTruthDir = Path.of("build/ground-truth/intersection-bound")
        Files.createDirectories(groundTruthDir)
        for (fileName in ["MixedPick.class", "MixedPick$.class", "Describe.class", "Describe$.class", "DescribeReversed.class", "DescribeReversed$.class", "Pick.class"]) {
            Files.copy(
                out.classesDir.resolve("kettle/sample/$fileName"),
                groundTruthDir.resolve(fileName),
                StandardCopyOption.REPLACE_EXISTING,
            )
        }
    }
}
