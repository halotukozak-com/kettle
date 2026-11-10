package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.testkit.RefKind
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * Real kotlinc 2.4.0 -> real Kettle plugin, patched-bytecode half (the Scala consumer round trips are the
 * `abstractdefault-*` plugin-derive fixture folders). An
 * interface/abstract-class member with a default parameter value gets a Scala-callable reduced-arity
 * overload, backed by [dev.kettle.emitter.classfile.DefaultForwarderRuntimeBacking]'s interface-aware
 * `INVOKESTATIC` into kotlinc's own real `$default` bridge (measured host/descriptor:
 * `AbstractMemberDefaultGroundTruthTest`).
 */
class AbstractMemberDefaultArgumentAcceptanceTest {
    companion {
        //language=kotlin
        const val FIXTURE_SOURCE = """
            package kettle.sample

            interface Svc {
                fun bar(x: Int = 5): String
                fun two(a: String, b: Int = 3): String
            }

            class SvcImpl : Svc {
                override fun bar(x: Int): String = "impl:" + x
                override fun two(a: String, b: Int): String = a + b
            }

            abstract class Base {
                abstract fun baz(x: Int = 7): Int
            }

            class BaseImpl : Base() {
                override fun baz(x: Int): Int = x * 2
            }

            interface Greeting {
                fun hello(): String = "hi"
            }
            """
    }

    /** Derives the fixture for one leg and checks the patched bytecode. */
    private fun runLeg(
        tmp: Path,
        legName: String,
        jvmTarget: String,
        extraArgs: List<String> = [],
    ) {
        val out = KettleEmittedClasspath.from(
            tmp,
            "AbstractDefaults.kt" to FIXTURE_SOURCE.trimIndent(),
            jvmTarget = jvmTarget,
            extraArgs = extraArgs,
        )
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )
        assertPatchedBytecode(out.classesDir, legName)
    }

    /**
     * Reads the PATCHED `kettle/sample/Svc.class`/`Base.class` back from disk: the reduced-arity overload
     * must be a real, non-abstract method, and its `INVOKESTATIC` into the `$default` bridge must carry the
     * `itf` flag exactly when its host is an interface. Also freezes the patched class files under
     * `build/ground-truth/abstract-default-patched/<legName>` for manual inspection.
     */
    private fun assertPatchedBytecode(classesDir: Path, legName: String) {
        val facts = ClassFileFacts.readAll(classesDir)
        val svcBar = facts
            .getValue("kettle/sample/Svc")
            .methods
            .single { it.name == "bar" && it.descriptor == "()Ljava/lang/String;" }
        assertFalse(svcBar.access and Opcodes.ACC_ABSTRACT != 0, "expected a concrete bar()")
        assertTrue(svcBar.access and Opcodes.ACC_PUBLIC != 0, "expected ACC_PUBLIC bar()")

        val baseBaz = facts
            .getValue("kettle/sample/Base")
            .methods
            .single { it.name == "baz" && it.descriptor == "()I" }
        assertFalse(baseBaz.access and Opcodes.ACC_ABSTRACT != 0, "expected a concrete baz()")
        assertTrue(baseBaz.access and Opcodes.ACC_PUBLIC != 0, "expected ACC_PUBLIC baz()")

        val refs = ClassFileFacts.referencesFrom(classesDir, "kettle/sample/")
        val barDefaultRef = refs.singleOrNull { it.name == $$"bar$default" }
            ?: refs.singleOrNull { it.ownerInternalName.endsWith($$"$DefaultImpls") && it.name == $$"bar$default" }
        requireNotNull(barDefaultRef) { $$"expected an INVOKESTATIC to bar$default; found refs: $$refs" }
        val hostIsInterface = !barDefaultRef.ownerInternalName.endsWith($$"$DefaultImpls")
        assertEquals(
            if (hostIsInterface) RefKind.INTERFACE_METHOD else RefKind.METHOD,
            barDefaultRef.kind,
            $$"itf must equal \"host is an interface\" for bar$default's INVOKESTATIC",
        )

        val bazDefaultRef = refs.single { it.name == $$"baz$default" }
        assertEquals(
            RefKind.METHOD,
            bazDefaultRef.kind,
            "an abstract class's own INVOKESTATIC must never be interface-flagged",
        )

        val destDir = Path.of("build/ground-truth/abstract-default-patched", legName)
        if (Files.exists(destDir)) destDir.toFile().deleteRecursively()
        for (rel in ["kettle/sample/Svc.class", "kettle/sample/Base.class"]) {
            val dest = destDir.resolve(rel)
            Files.createDirectories(dest.parent)
            Files.copy(classesDir.resolve(rel), dest, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    @ParameterizedTest
    @ValueSource(strings = ["1.8", "21"])
    fun `Scala calls interface and abstract-class default-valued members without the omitted argument`(
        jvmTarget: String,
        @TempDir tmp: Path,
    ) {
        runLeg(tmp, "jvm$jvmTarget", jvmTarget)
    }

    // The -Xjvm-default=disable leg moves both bridges to Svc$DefaultImpls; the runtime-backing fallback must
    // still find them.
    @Test
    fun `-Xjvm-default=disable still resolves via the Svc DefaultImpls fallback`(
        @TempDir tmp: Path,
    ) {
        runLeg(tmp, "jvm21-disable", "21", extraArgs = ["-Xjvm-default=disable"])
    }
}
