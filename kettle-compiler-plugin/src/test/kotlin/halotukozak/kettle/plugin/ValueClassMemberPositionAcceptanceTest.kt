package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.KettleCompilation
import halotukozak.kettle.plugin.support.KettleEmittedClasspath
import halotukozak.kettle.plugin.support.shouldCompile
import halotukozak.kettle.plugin.testing.shouldHaveAllAccessBits
import halotukozak.kettle.plugin.testing.shouldHaveNoAccessBits
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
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
        result.shouldCompile()
        val out = result.outputDirectory.toPath()

        val boxClass = out.resolve("kettle/sample/Box.class")
        val privateCtor = withClue("Box must declare <init>(D)V on kotlinc 2.4.20") {
            accessFlagsOf(boxClass, "<init>", "(D)V").shouldNotBeNull()
        }
        val markerCtor = withClue("Box must declare the public marker-twin constructor on kotlinc 2.4.20") {
            accessFlagsOf(boxClass, "<init>", "(DLkotlin/jvm/internal/DefaultConstructorMarker;)V").shouldNotBeNull()
        }
        privateCtor shouldHaveAllAccessBits Opcodes.ACC_PRIVATE
        markerCtor shouldHaveAllAccessBits Opcodes.ACC_PUBLIC
        markerCtor shouldHaveAllAccessBits Opcodes.ACC_SYNTHETIC

        val pointyClass = out.resolve("kettle/sample/Pointy.class")
        val pointyPrivateCtor = withClue("Pointy must declare <init>(D)V on kotlinc 2.4.20") {
            accessFlagsOf(pointyClass, "<init>", "(D)V").shouldNotBeNull()
        }
        pointyPrivateCtor shouldHaveAllAccessBits Opcodes.ACC_PRIVATE
    }

    // ---- construction / delegated-property round trips ----

    @Test
    fun `a plain constructor with no value-class ctor param keeps its real access flags unchanged -- control`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Ctor.kt" to CTOR_FIXTURE.trimIndent())
        val plainCtorAccess = withClue("Plain must declare <init>(I)V") {
            accessFlagsOf(out.classesDir.resolve("kettle/sample/Plain.class"), "<init>", "(I)V").shouldNotBeNull()
        }
        plainCtorAccess shouldHaveAllAccessBits Opcodes.ACC_PUBLIC
        plainCtorAccess shouldHaveNoAccessBits Opcodes.ACC_PRIVATE
    }
}
