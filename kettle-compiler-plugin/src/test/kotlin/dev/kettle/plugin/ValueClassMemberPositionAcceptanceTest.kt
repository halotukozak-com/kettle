package dev.kettle.plugin

import dev.kettle.plugin.support.KettleCompilation
import dev.kettle.plugin.support.KettleEmittedClasspath
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path

/**
 * Real-JVM round trips for a value class used as a class property or constructor parameter type.
 */
class ValueClassMemberPositionAcceptanceTest {
    companion {
        //language=kotlin
        const val CTOR_FIXTURE = """
            package kettle.sample

            @JvmInline value class Meters(val value: Double)

            class Box(val m: Meters)
            data class Pointy(val m: Meters)
            class Plain(val n: Int)
            class Lazy { val lm: Meters by lazy { Meters(4.0) } }
            """

        /** [name]+[descriptor]'s real, declared access flags on the kotlinc-compiled class at [classFile],
         *  or null when no such method is declared. */
        private fun accessFlagsOf(
            classFile: Path,
            name: String,
            descriptor: String,
        ): Int? {
            var found: Int? = null
            ClassReader(Files.readAllBytes(classFile)).accept(
                object : ClassVisitor(Opcodes.ASM9) {
                    override fun visitMethod(
                        access: Int,
                        methodName: String,
                        methodDescriptor: String,
                        signature: String?,
                        exceptions: Array<out String>?,
                    ): MethodVisitor? {
                        if (methodName == name && methodDescriptor == descriptor) found = access
                        return null
                    }
                },
                ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
            )
            return found
        }
    }

    // ---- measurement first -- re-measure kotlinc's hidden erased-ctor constructor ----

    @Test
    fun `measured -- kotlinc hides a value-class-erased ctor private, paired with a public synthetic DefaultConstructorMarker twin`(
        @TempDir tmp: Path,
    ) {
        val result = KettleCompilation.compile(
            "Ctor.kt" to CTOR_FIXTURE.trimIndent(),
            workingDir = tmp.toFile(),
        )
        withClue("the CTOR_FIXTURE must compile under plain kotlinc:\n" + result.messages) {
            result.success.shouldBeTrue()
        }
        val out = result.outputDirectory.toPath()

        val boxClass = out.resolve("kettle/sample/Box.class")
        val privateCtor = accessFlagsOf(boxClass, "<init>", "(D)V")
        val markerCtor = accessFlagsOf(boxClass, "<init>", "(DLkotlin/jvm/internal/DefaultConstructorMarker;)V")
        checkNotNull(privateCtor) { "Box must declare <init>(D)V on kotlinc 2.4.20" }
        checkNotNull(markerCtor) { "Box must declare the public marker-twin constructor on kotlinc 2.4.20" }
        withClue("measured: Box.<init>(D)V must be ACC_PRIVATE") {
            (privateCtor and Opcodes.ACC_PRIVATE) shouldNotBe 0
        }
        withClue("measured: Box.<init>(D,DefaultConstructorMarker)V must be ACC_PUBLIC|ACC_SYNTHETIC") {
            (markerCtor and Opcodes.ACC_PUBLIC) shouldNotBe 0
            (markerCtor and Opcodes.ACC_SYNTHETIC) shouldNotBe 0
        }

        val pointyClass = out.resolve("kettle/sample/Pointy.class")
        val pointyPrivateCtor = accessFlagsOf(pointyClass, "<init>", "(D)V")
        checkNotNull(pointyPrivateCtor) { "Pointy must declare <init>(D)V on kotlinc 2.4.20" }
        withClue("measured: Pointy.<init>(D)V must be ACC_PRIVATE -- the same hidden-ctor shape as Box") {
            (pointyPrivateCtor and Opcodes.ACC_PRIVATE) shouldNotBe 0
        }
    }

    // ---- construction / delegated-property round trips ----

    @Test
    fun `a plain constructor with no value-class ctor param keeps its real access flags unchanged -- control`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Ctor.kt" to CTOR_FIXTURE.trimIndent())
        val plainCtorAccess = accessFlagsOf(out.classesDir.resolve("kettle/sample/Plain.class"), "<init>", "(I)V")
        checkNotNull(plainCtorAccess) { "Plain must declare <init>(I)V" }
        withClue("Plain's own real public constructor must stay untouched by the erased-ctor widening logic") {
            (plainCtorAccess and Opcodes.ACC_PUBLIC) shouldNotBe 0
        }
        withClue("Plain's constructor was never private to begin with and must not become private") {
            (plainCtorAccess and Opcodes.ACC_PRIVATE) shouldBe 0
        }
    }
}
