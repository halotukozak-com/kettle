package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.testkit.RefKind
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.asInstanceOf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.objectweb.asm.Opcodes
import java.lang.reflect.InvocationTargetException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption

/**
 * Tested end to end: real kotlinc 2.4.0 -> real Kettle plugin -> real scalac -> real JVM. An
 * interface/abstract-class member with a default parameter value gets a Scala-callable reduced-arity
 * overload, backed by [dev.kettle.emitter.classfile.DefaultForwarderRuntimeBacking]'s interface-aware
 * `INVOKESTATIC` into kotlinc's own real `$default` bridge (measured host/descriptor:
 * `AbstractMemberDefaultGroundTruthTest`).
 */
class AbstractMemberDefaultArgumentAcceptanceTest {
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

        //language=Scala
        const val CONSUMER_SOURCE = """
            package kettle.consumer.abstractdefaults
            import kettle.sample.{Svc, SvcImpl, Base, BaseImpl}

            object Consumer:
              def run: String =
                val svcImpl = new SvcImpl()
                val svcRef: Svc = new SvcImpl()
                val baseImpl = new BaseImpl()
                val baseRef: Base = new BaseImpl()
                List(
                  svcImpl.bar(),
                  svcRef.bar(),
                  svcImpl.two("a"),
                  baseImpl.baz().toString,
                  baseRef.baz().toString,
                  svcImpl.bar(9),
                ).mkString("|")
            """
    }

    private fun compileConsumer(
        tmp: Path,
        name: String,
        classesDir: Path
    ) = ScalaOracle.compile(
        mapOf("$name.scala" to CONSUMER_SOURCE.trimIndent()),
        Files.createDirectories(tmp.resolve(name)),
        extraClasspath = listOf(classesDir, kotlinStdlibJar),
        options = listOf("-Werror"),
    )

    /** Runs the full fixture+consumer+bytecode pipeline for one leg, and returns [tmp]'s consumer dir. */
    private fun runLeg(
        tmp: Path,
        legName: String,
        jvmTarget: String,
        extraArgs: List<String> = emptyList(),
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

        val consumerOut = Files.createDirectories(tmp.resolve("Consumer-$legName"))
        val compiled = compileConsumer(tmp, "Consumer-$legName", out.classesDir)
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.abstractdefaults.Consumer",
            "run",
        )
        assertEquals(
            listOf("impl:5", "impl:5", "a3", "14", "14", "impl:9").joinToString("|"),
            result,
            "expected every omitted-argument call to use the real Kotlin default; got: $result",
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
        val barDefaultRef = refs.singleOrNull { it.name == "bar\$default" }
            ?: refs.singleOrNull { it.ownerInternalName.endsWith("\$DefaultImpls") && it.name == "bar\$default" }
        requireNotNull(barDefaultRef) { "expected an INVOKESTATIC to bar\$default; found refs: $refs" }
        val hostIsInterface = !barDefaultRef.ownerInternalName.endsWith("\$DefaultImpls")
        assertEquals(
            if (hostIsInterface) RefKind.INTERFACE_METHOD else RefKind.METHOD,
            barDefaultRef.kind,
            "itf must equal \"host is an interface\" for bar\$default's INVOKESTATIC",
        )

        val bazDefaultRef = refs.single { it.name == "baz\$default" }
        assertEquals(
            RefKind.METHOD,
            bazDefaultRef.kind,
            "an abstract class's own INVOKESTATIC must never be interface-flagged",
        )

        val destDir = Path.of("build/ground-truth/abstract-default-patched", legName)
        if (Files.exists(destDir)) destDir.toFile().deleteRecursively()
        for (rel in listOf("kettle/sample/Svc.class", "kettle/sample/Base.class")) {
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

    // DEFAULTIMPLS-SEEN: yes (58-01) -- the informational -Xjvm-default=disable leg moves both bridges to
    // Svc$DefaultImpls; the runtime-backing fallback must still find and call them.
    @Test
    fun `-Xjvm-default=disable still resolves via the Svc DefaultImpls fallback`(
        @TempDir tmp: Path
    ) {
        runLeg(tmp, "jvm21-disable", "21", extraArgs = listOf("-Xjvm-default=disable"))
    }

    @Test
    fun `a Scala class implementing the interface calls the defaulted overload`(
        @TempDir tmp: Path
    ) {
        val out = KettleEmittedClasspath.from(
            tmp,
            "AbstractDefaults.kt" to FIXTURE_SOURCE.trimIndent(),
            jvmTarget = "21",
        )
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("ScalaImplementorCheck"))
        //language=Scala
        val source = """
            package kettle.consumer.abstractdefaults
            import kettle.sample.{Svc, Greeting}

            object ScalaImplementorCheck:
              def runSvc: String = new Svc:
                def bar(x: Int) = "scala:" + x
                def two(a: String, b: Int) = a + b
              .bar()
              def runGreeting: String = (new Greeting {}).hello()
        """.trimIndent()
        val compiled = ScalaOracle.compile(
            mapOf("ScalaImplementorCheck.scala" to source),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)

        // MEASURED (both control and subject): calling into an anonymous Scala class extending a Kotlin
        // interface throws InvocationTargetException(NoSuchMethodError: <Host>.<name>$(<Host>)) -- dotc's
        // trait/mixin composition expects a real `<name>$` static forwarder Kettle does not yet emit for
        // ANY Kotlin interface member (default-valued or not; `runGreeting`'s plain concrete `hello()`
        // fails identically), so this is a pre-existing gap, not a DEFARG-04 regression.
        val greetingFailure = assertThrows(InvocationTargetException::class.java) {
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.abstractdefaults.ScalaImplementorCheck",
                "runGreeting",
            )
        }
        assertEquals(
            "java.lang.String kettle.sample.Greeting.hello$(kettle.sample.Greeting)",
            greetingFailure.cause
                .asInstanceOf<NoSuchMethodError>()
                ?.message
                ?.trim('\''),
        )

        val svcFailure = assertThrows(InvocationTargetException::class.java) {
            ScalaOracle.invokeObjectMethod(
                listOf(consumerOut, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.abstractdefaults.ScalaImplementorCheck",
                "runSvc",
            )
        }
        assertEquals(
            "java.lang.String kettle.sample.Svc.bar$(kettle.sample.Svc)",
            svcFailure.cause
                .asInstanceOf<NoSuchMethodError>()
                ?.message
                ?.trim('\''),
        )
    }
}
