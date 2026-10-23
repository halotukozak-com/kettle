package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * One compiled Scala consumer, run twice against a Kettle-derived class: the rich kotlin-reflect
 * surface works only when the consumer supplies kotlin-reflect.jar; the lightweight surface works
 * either way.
 */
class KReflectRichSurfaceAcceptanceTest {
    private companion object {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        val kotlinReflectJar: Path by lazy {
            Path.of(
                System.getProperty("kettle.kotlinReflect.jar")
                    ?: error(
                        "kettle.kotlinReflect.jar is not set -- the test task must inject the resolved kotlin-reflect jar",
                    ),
            )
        }

        //language=kotlin
        const val FIXTURE = """
            package kettle.kreflect.rich

            class Box(val value: Int) {
                val doubled: Int get() = value * 2
                fun triple(): Int = value * 3
            }
            """

        //language=Scala
        const val CONSUMER = """
            package kettle.consumer.kreflect.rich
            import kettle.kreflect.rich.Box
            import scala.jdk.CollectionConverters.*

            object RichConsumer:
              private def boxClass: kotlin.reflect.KClass[Box] = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[Box])

              def light: String =
                val k = boxClass
                k.getSimpleName + "|" + k.isInstance(new Box(2))

              def rich: String =
                val k = boxClass
                val members = k.getMembers.asScala.toList
                val names = members.map(_.getName).sorted.mkString(",")
                val triple = members.find(_.getName == "triple").get
                val box = new Box(5)
                val called = triple.call(box)
                val calledBy = triple.callBy(java.util.Map.of[kotlin.reflect.KParameter, AnyRef](triple.getParameters.get(0), box))
                names + "|" + triple.getParameters.size + "|" + triple.getReturnType + "|" + called + "|" + calledBy
            """
    }

    /** Compiles [FIXTURE] through Kettle's real pipeline, then compiles [CONSUMER] against the emitted
     *  TASTY ONCE, WITHOUT kotlin-reflect.jar on the compile classpath -- proving the rich API compiles
     *  from kotlin-stdlib alone. Returns (consumerOut, classesDir). */
    private fun compileConsumer(tmp: Path): Pair<Path, Path> {
        val out = KettleEmittedClasspath.from(tmp, "Box.kt" to FIXTURE.trimIndent())
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf("RichConsumer.scala" to CONSUMER.trimIndent()),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "consumer must compile under -Werror:\n" + compiled.output)

        return consumerOut to out.classesDir
    }

    /** Walks [t]'s own cause chain by CLASS NAME -- the error class lives in `ScalaOracle.invokeObjectMethod`'s
     *  own isolated classloader, so an `is`/`filterIsInstance` check across loaders would never match. */
    private fun causeChainNames(t: Throwable): List<String> =
        generateSequence(t) { it.cause }.map { it.javaClass.name }.toList()

    @Test
    fun `the rich kotlin-reflect surface works on a Kettle-derived class when kotlin-reflect jar is on the consumer classpath`(
        @TempDir tmp: Path,
    ) {
        assertTrue(Files.isRegularFile(kotlinReflectJar), "expected a real kotlin-reflect jar at $kotlinReflectJar")
        assertTrue(
            kotlinReflectJar.fileName.toString().startsWith("kotlin-reflect-"),
            "expected a kotlin-reflect-*.jar file name; got: ${kotlinReflectJar.fileName}",
        )

        val (consumerOut, classesDir) = compileConsumer(tmp)
        val present = listOf(consumerOut, classesDir, kotlinStdlibJar, kotlinReflectJar)

        assertEquals(
            "doubled,equals,hashCode,toString,triple,value|1|kotlin.Int|15|15",
            ScalaOracle.invokeObjectMethod(present, "kettle.consumer.kreflect.rich.RichConsumer", "rich"),
        )
        assertEquals(
            "Box|true",
            ScalaOracle.invokeObjectMethod(present, "kettle.consumer.kreflect.rich.RichConsumer", "light"),
        )
    }

    @Test
    fun `the same consumer throws KotlinReflectionNotSupportedError for the rich surface when kotlin-reflect jar is absent`(
        @TempDir tmp: Path,
    ) {
        val scalaOracleClasspath = System.getProperty("kettle.scalaOracle.classpath")!!.split(File.pathSeparator)
        val offendingEntries = scalaOracleClasspath.filter {
            Path
                .of(
                    it,
                ).fileName
                .toString()
                .startsWith("kotlin-reflect")
        }
        assertTrue(
            offendingEntries.isEmpty(),
            "the scalaOracle classpath must carry no kotlin-reflect jar of its own, so the absent leg stays " +
                "trustworthy; found: $offendingEntries",
        )

        val (consumerOut, classesDir) = compileConsumer(tmp)
        val absent = listOf(consumerOut, classesDir, kotlinStdlibJar)

        val thrown = assertThrows<Throwable> {
            ScalaOracle.invokeObjectMethod(absent, "kettle.consumer.kreflect.rich.RichConsumer", "rich")
        }
        val causeNames = causeChainNames(thrown)
        assertTrue(
            "kotlin.jvm.KotlinReflectionNotSupportedError" in causeNames,
            "cause chain: $causeNames",
        )

        assertEquals(
            "Box|true",
            ScalaOracle.invokeObjectMethod(absent, "kettle.consumer.kreflect.rich.RichConsumer", "light"),
        )
    }
}
