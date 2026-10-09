package dev.kettle.plugin

import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.applyStdlibClasspathOverride
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream

/**
 * Kotlin reflection-typed members (KFunctionN, KPropertyN, KMutablePropertyN, KClass, KCallable) of a
 * Kettle-derived class resolve, compile and execute from Scala 3 on both the IR-plugin and metadata
 * paths.
 */
class KReflectTypeAcceptanceTest {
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
        const val FUNCTION_FIXTURE = """
            package kettle.kreflect.fn

            import kotlin.reflect.KFunction0
            import kotlin.reflect.KFunction1
            import kotlin.reflect.KFunction2

            fun fortyTwo(): Int = 42
            fun square(x: Int): Int = x * x
            fun add(a: Int, b: Int): Int = a + b

            object FunctionHandles {
                val fortyTwoRef: KFunction0<Int> = ::fortyTwo
                val squareRef: KFunction1<Int, Int> = ::square
                val addRef: KFunction2<Int, Int, Int> = ::add
            }
            """

        //language=kotlin
        const val PROPERTY_FIXTURE = """
            package kettle.kreflect.prop

            import kotlin.reflect.KCallable
            import kotlin.reflect.KClass
            import kotlin.reflect.KMutableProperty0
            import kotlin.reflect.KMutableProperty1
            import kotlin.reflect.KMutableProperty2
            import kotlin.reflect.KProperty0
            import kotlin.reflect.KProperty1
            import kotlin.reflect.KProperty2

            val answer: Int = 42
            var counter: Int = 0

            class Box(var value: Int) {
                val doubled: Int get() = value * 2
            }

            object PropertyHandles {
                val answerRef: KProperty0<Int> = ::answer
                val counterRef: KMutableProperty0<Int> = ::counter
                val doubledRef: KProperty1<Box, Int> = Box::doubled
                val valueRef: KMutableProperty1<Box, Int> = Box::value
                val pairRef: KProperty2<Box, String, Int>? = null
                val mutablePairRef: KMutableProperty2<Box, String, Int>? = null
                val boxClass: KClass<Box> = Box::class
                val answerCallable: KCallable<Int> = ::answer
            }
            """

        //language=Scala
        const val FUNCTION_CONSUMER = """
            package kettle.consumer.kreflect.fn
            import kettle.kreflect.fn.FunctionHandles

            object FunctionConsumer:
              def run: String =
                val f0: kotlin.reflect.KFunction[Int] = FunctionHandles.fortyTwoRef
                val f1: kotlin.reflect.KFunction[Int] = FunctionHandles.squareRef
                val f2: kotlin.reflect.KFunction[Int] = FunctionHandles.addRef
                val r0 = f0.asInstanceOf[kotlin.jvm.functions.Function0[Int]].invoke()
                val r1 = f1.asInstanceOf[kotlin.jvm.functions.Function1[Int, Int]].invoke(7)
                val r2 = f2.asInstanceOf[kotlin.jvm.functions.Function2[Int, Int, Int]].invoke(3, 4)
                f0.getName + "|" + r0 + "|" + f1.getName + "|" + r1 + "|" + f2.getName + "|" + r2
            """

        //language=Scala
        const val PROPERTY_CONSUMER = """
            package kettle.consumer.kreflect.prop
            import kettle.kreflect.prop.{Box, PropertyHandles}

            object PropertyConsumer:
              def run: String =
                val p0: kotlin.reflect.KProperty0[Int] = PropertyHandles.answerRef
                val m0: kotlin.reflect.KMutableProperty0[Int] = PropertyHandles.counterRef
                val p1: kotlin.reflect.KProperty1[Box, Int] = PropertyHandles.doubledRef
                val m1: kotlin.reflect.KMutableProperty1[Box, Int] = PropertyHandles.valueRef
                val p2: kotlin.reflect.KProperty2[Box, String, Int] = PropertyHandles.pairRef
                val m2: kotlin.reflect.KMutableProperty2[Box, String, Int] = PropertyHandles.mutablePairRef
                val k: kotlin.reflect.KClass[Box] = PropertyHandles.boxClass
                val c: kotlin.reflect.KCallable[Int] = PropertyHandles.answerCallable
                val box = new Box(4)
                m0.set(5)
                m1.set(box, 9)
                p0.getName + "|" + p0.get() + "|" + m0.get() + "|" + p1.get(box) + "|" + (p2 == null) + "|" +
                  (m2 == null) + "|" + k.getSimpleName + "|" + k.isInstance(box) + "|" + c.getName
            """
    }

    /** Compiles [source] with a plain kctfork `KotlinCompilation` -- no `KettlePluginRegistrar` attached --
     *  and re-jars the output deterministically, mirroring
     *  `JvmStaticObjectMemberAcceptanceTest.compilePlainFixtureJar`. This is the input the metadata/derived-jar
     *  path derives from, exactly as a real published Kotlin jar would be. */
    private fun compilePlainFixtureJar(tmp: Path, fileName: String, source: String): Path {
        val compilation = KotlinCompilation().apply {
            sources = listOf(SourceFile.kotlin(fileName, source.trimIndent()))
            compilerPluginRegistrars = emptyList()
            applyStdlibClasspathOverride()
            messageOutputStream = ByteArrayOutputStream()
            workingDir = Files.createDirectories(tmp.resolve("kctfork")).toFile()
            jvmTarget = "21"
        }
        val result = compilation.compile()
        check(result.exitCode == KotlinCompilation.ExitCode.OK) {
            "kreflect fixture $fileName did not compile: ${result.messages}"
        }
        val classesDir = result.outputDirectory.toPath()
        val out = tmp.resolve("plain-fixture.jar")
        val names = Files.walk(classesDir).use { s ->
            s
                .filter { Files.isRegularFile(it) }
                .map { classesDir.relativize(it).toString().replace('\\', '/') }
                .sorted()
                .toList()
        }
        ZipOutputStream(BufferedOutputStream(out.outputStream())).use { zos ->
            for (name in names) {
                val entry = ZipEntry(name)
                entry.time = 0L
                zos.putNextEntry(entry)
                zos.write(Files.readAllBytes(classesDir.resolve(name)))
                zos.closeEntry()
            }
        }
        return out
    }

    /** IR-plugin path: compiles [fixture] with Kettle's registrar attached, asserts zero Kettle warnings and
     *  zero runtime-backing skips, then compiles [consumer] against the emitted TASTY under `-Werror` and
     *  invokes `run` on [objectFqn]. */
    private fun runIrPath(
        tmp: Path,
        fileName: String,
        fixture: String,
        consumerFile: String,
        consumer: String,
        objectFqn: String,
    ): Any? {
        val out = KettleEmittedClasspath.from(tmp, fileName to fixture.trimIndent())
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(consumerFile to consumer.trimIndent()),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "consumer must compile under -Werror:\n" + compiled.output)

        return ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            objectFqn,
            "run",
        )
    }

    /** Metadata path: compiles [fixture] with a plain kctfork compiler (no Kettle registrar), derives a jar
     *  via `DerivedJarAssembler.assemble`, asserts every skip/diagnostic/unsupported channel is empty, then
     *  compiles [consumer] against the derived jar under `-Werror` and invokes `run` on [objectFqn]. */
    private fun runMetadataPath(
        tmp: Path,
        fileName: String,
        fixture: String,
        consumerFile: String,
        consumer: String,
        objectFqn: String,
    ): Any? {
        val plainJar = compilePlainFixtureJar(tmp, fileName, fixture)
        val derived = DerivedJarAssembler.assemble(
            plainJar = plainJar,
            classpath = listOf(kotlinStdlibJar),
            workRoot = Files.createDirectories(tmp.resolve("derive")),
            outJar = tmp.resolve("derived.jar"),
        )
        assertTrue(derived.skipped.isEmpty(), "expected no derived-jar skips; got: ${derived.skipped}")
        assertTrue(
            derived.frontEndDiagnostics.isEmpty(),
            "expected no front-end diagnostics; got: ${derived.frontEndDiagnostics}",
        )
        assertTrue(
            derived.mapperUnsupported.isEmpty(),
            "expected no mapper-unsupported entries; got: ${derived.mapperUnsupported}",
        )
        assertTrue(
            derived.report.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${derived.report.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(consumerFile to consumer.trimIndent()),
            consumerOut,
            extraClasspath = listOf(derived.jar, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "consumer must compile under -Werror:\n" + compiled.output)

        return ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, derived.jar, kotlinStdlibJar),
            objectFqn,
            "run",
        )
    }

    @Test
    fun `KFunction0, KFunction1 and KFunction2 typed members resolve and execute from Scala on the IR plugin path`(
        @TempDir tmp: Path,
    ) {
        val result = runIrPath(
            tmp,
            "ReflectFn.kt",
            FUNCTION_FIXTURE,
            "FunctionConsumer.scala",
            FUNCTION_CONSUMER,
            "kettle.consumer.kreflect.fn.FunctionConsumer",
        )
        assertEquals("fortyTwo|42|square|49|add|7", result)
    }

    @Test
    fun `KFunction0, KFunction1 and KFunction2 typed members resolve and execute from Scala on the metadata path`(
        @TempDir tmp: Path,
    ) {
        val result = runMetadataPath(
            tmp,
            "ReflectFn.kt",
            FUNCTION_FIXTURE,
            "FunctionConsumer.scala",
            FUNCTION_CONSUMER,
            "kettle.consumer.kreflect.fn.FunctionConsumer",
        )
        assertEquals("fortyTwo|42|square|49|add|7", result)
    }

    @Test
    fun `KProperty, KMutableProperty, KClass and KCallable typed members resolve and execute from Scala on the IR plugin path`(
        @TempDir tmp: Path,
    ) {
        val result = runIrPath(
            tmp,
            "ReflectProp.kt",
            PROPERTY_FIXTURE,
            "PropertyConsumer.scala",
            PROPERTY_CONSUMER,
            "kettle.consumer.kreflect.prop.PropertyConsumer",
        )
        assertEquals("answer|42|5|18|true|true|Box|true|answer", result)
    }

    @Test
    fun `KProperty, KMutableProperty, KClass and KCallable typed members resolve and execute from Scala on the metadata path`(
        @TempDir tmp: Path,
    ) {
        val result = runMetadataPath(
            tmp,
            "ReflectProp.kt",
            PROPERTY_FIXTURE,
            "PropertyConsumer.scala",
            PROPERTY_CONSUMER,
            "kettle.consumer.kreflect.prop.PropertyConsumer",
        )
        assertEquals("answer|42|5|18|true|true|Box|true|answer", result)
    }
}
