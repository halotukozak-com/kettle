package dev.kettle.plugin

import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.applyStdlibClasspathOverride
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream

/**
 * A real kotlinc fixture whose signatures carry `Nothing` -- a top-level function, an extension function, an
 * object member, and a `Nothing?` parameter -- links and executes from a real `-Werror` Scala 3 consumer on
 * a real JVM: the facade keeps scalac's own `Nothing$` erasure (what the consumer's compiled call site
 * links against) while the real kotlinc host declares `Void`, bridged by a `CHECKCAST` in the forwarder.
 */
class NothingErasureAcceptanceTest {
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
        const val NOTHING_FIXTURE = """
            package kettle.nothing

            fun boom(message: String): Nothing = throw IllegalStateException(message)
            fun StringBuilder.failInto(message: String): Nothing {
                append(message)
                throw IllegalStateException(toString())
            }
            fun <A> pick(value: A, thisRef: Nothing?): A = value
            fun pickInt(x: Int, n: Nothing?): Int = x
            object Halt {
                fun now(reason: String): Nothing = throw IllegalStateException(reason)
            }
            """

        //language=Scala
        const val NOTHING_CONSUMER = """
            package kettle.consumer.nothing
            import kettle.nothing.*

            object NothingConsumer:
              def run: String =
                val a = try { boom("top-level"); "not thrown" } catch { case e: IllegalStateException => e.getMessage }
                val b = try { new java.lang.StringBuilder("ext:").failInto("receiver"); "not thrown" } catch { case e: IllegalStateException => e.getMessage }
                val c = try { Halt.now("object"); "not thrown" } catch { case e: IllegalStateException => e.getMessage }
                a + "|" + b + "|" + c
            """
    }

    /** One real, in-process `kctfork` compile with no `KettlePluginRegistrar` attached -- the input the
     *  metadata/derived-jar path derives from, exactly as a real published Kotlin jar would be. Copied from
     *  `KReflectTypeAcceptanceTest`/`JvmStaticObjectMemberAcceptanceTest`'s own identical helper; a third
     *  private copy rather than a shared one, since lifting it out of this test's own files is out of this
     *  plan's scope. */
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
            "Nothing-erasure fixture $fileName did not compile: ${result.messages}"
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

    private fun jarEntryNames(jar: Path): List<String> = ZipFile(jar.toFile()).use { zip ->
        zip.entries().asSequence().map { it.name }.toList()
    }

    private fun readJarEntryBytes(jar: Path, entryName: String): ByteArray = ZipFile(jar.toFile()).use { zip ->
        val entry = zip.getEntry(entryName)
            ?: error("$entryName not found in $jar; entries were: ${jarEntryNames(jar)}")
        zip.getInputStream(entry).use { it.readBytes() }
    }

    /** Derives [fileName]/[fixture] through the real metadata (derived-jar) path and asserts every
     *  skip/diagnostic channel is empty BEFORE returning -- the evidence must be recorded even on a red run,
     *  per this project's own measurement-first test discipline. */
    private fun deriveNothingFixture(
        tmp: Path,
        fileName: String = "NothingShapes.kt",
        fixture: String = NOTHING_FIXTURE,
    ): Pair<Path, DerivedJarAssembler.DerivedJar> {
        val plainJar = compilePlainFixtureJar(tmp, fileName, fixture)
        val derived = DerivedJarAssembler.assemble(
            plainJar = plainJar,
            classpath = listOf(kotlinStdlibJar),
            workRoot = Files.createDirectories(tmp.resolve("derive")),
            outJar = tmp.resolve("derived.jar"),
        )
        println("Nothing-erasure derive: skipped=${derived.skipped}")
        println("Nothing-erasure derive: frontEndDiagnostics=${derived.frontEndDiagnostics}")
        println("Nothing-erasure derive: mapperUnsupported=${derived.mapperUnsupported}")
        println("Nothing-erasure derive: runtimeBacking.skipped=${derived.report.runtimeBacking.skipped}")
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
        return plainJar to derived
    }

    @Test
    fun `Nothing-returning top-level, extension and object members execute from Scala on the metadata path`(
        @TempDir tmp: Path,
    ) {
        val (_, derived) = deriveNothingFixture(tmp)

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf("NothingConsumer.scala" to NOTHING_CONSUMER.trimIndent()),
            consumerOut,
            extraClasspath = listOf(derived.jar, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "consumer must compile under -Werror:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, derived.jar, kotlinStdlibJar),
            "kettle.consumer.nothing.NothingConsumer",
            "run",
        )
        assertEquals("top-level|ext:receiver|object", result)

        val consumerRefs = ClassFileFacts.referencesFrom(consumerOut, "kettle/nothing/")
        val boomRef = consumerRefs.singleOrNull { it.name == "boom" }
        assertEquals(
            "(Ljava/lang/String;)Lscala/runtime/Nothing\$;",
            boomRef?.descriptor,
            "boom reference was: $boomRef; all refs were: $consumerRefs",
        )

        val facadeEntry = jarEntryNames(derived.jar).singleOrNull {
            it.startsWith("kettle/nothing/") && it.endsWith("\$package\$.class")
        } ?: error("no package-facade class found in ${derived.jar}; entries were: ${jarEntryNames(derived.jar)}")
        val facadeFacts = ClassFileFacts.read(readJarEntryBytes(derived.jar, facadeEntry))
        assertTrue(
            facadeFacts.hasMethod("boom", "(Ljava/lang/String;)Lscala/runtime/Nothing\$;"),
            "facade ($facadeEntry) methods were: ${facadeFacts.methodSignatures}",
        )
    }

    // Kettle types a Kotlin `Nothing?` parameter as Scala `Nothing`, so a Scala caller cannot pass `null`
    // (measured: `Found: Null, Required: Nothing`) -- this proves parameter position by reflection instead,
    // loading the real derived facade on a real JVM and calling it with a null argument directly.
    @Test
    fun `a Nothing-question-mark parameter forwards to kotlinc's Void host on a real JVM`(@TempDir tmp: Path) {
        val (plainJar, derived) = deriveNothingFixture(tmp)

        val hostEntry = jarEntryNames(plainJar).single { it == "kettle/nothing/NothingShapesKt.class" }
        val hostFacts = ClassFileFacts.read(readJarEntryBytes(plainJar, hostEntry))
        assertTrue(
            hostFacts.hasMethod("pick", "(Ljava/lang/Object;Ljava/lang/Void;)Ljava/lang/Object;"),
            "host methods were: ${hostFacts.methodSignatures}",
        )
        assertTrue(
            hostFacts.hasMethod("pickInt", "(ILjava/lang/Void;)I"),
            "host methods were: ${hostFacts.methodSignatures}",
        )

        val facadeEntry = jarEntryNames(derived.jar).singleOrNull {
            it.startsWith("kettle/nothing/") && it.endsWith("\$package\$.class")
        } ?: error("no package-facade class found in ${derived.jar}; entries were: ${jarEntryNames(derived.jar)}")
        val facadeFacts = ClassFileFacts.read(readJarEntryBytes(derived.jar, facadeEntry))
        assertTrue(
            facadeFacts.hasMethod("pick", "(Ljava/lang/Object;Lscala/runtime/Nothing\$;)Ljava/lang/Object;"),
            "facade ($facadeEntry) methods were: ${facadeFacts.methodSignatures}",
        )
        assertTrue(
            facadeFacts.hasMethod("pickInt", "(ILscala/runtime/Nothing\$;)I"),
            "facade ($facadeEntry) methods were: ${facadeFacts.methodSignatures}",
        )

        // scala.runtime.Nothing$ is declared in the plain `scala-library` jar (the Scala 2-heritage
        // runtime support classes Scala 3 still depends on for this), not `scala3-library_3` --
        // javap-measured against the pinned scala-library-3.9.0.jar.
        val scalaLibraryJar = ScalaOracle.classpathEntries.single {
            it.fileName.toString().startsWith("scala-library-")
        }
        val facadeInternalName = facadeEntry.removeSuffix(".class")
        val facadeFqn = facadeInternalName.replace('/', '.')
        val loader = URLClassLoader(
            arrayOf(
                derived.jar.toUri().toURL(),
                kotlinStdlibJar.toUri().toURL(),
                scalaLibraryJar.toUri().toURL(),
            ),
            ClassLoader.getPlatformClassLoader(),
        )
        try {
            val moduleClass = loader.loadClass(facadeFqn)
            val module = moduleClass.getField("MODULE$").get(null)
            val nothingClass = loader.loadClass("scala.runtime.Nothing$")

            val pickMethod = moduleClass.getMethod("pick", Any::class.java, nothingClass)
            assertEquals("v", pickMethod.invoke(module, "v", null))

            val pickIntMethod = moduleClass.getMethod("pickInt", Int::class.javaPrimitiveType, nothingClass)
            assertEquals(7, pickIntMethod.invoke(module, 7, null))
        } finally {
            loader.close()
        }
    }

    @Test
    fun `Nothing-returning top-level, extension and object members execute from Scala on the IR plugin path`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "NothingShapes.kt" to NOTHING_FIXTURE.trimIndent())
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf("NothingConsumer.scala" to NOTHING_CONSUMER.trimIndent()),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "consumer must compile under -Werror:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.nothing.NothingConsumer",
            "run",
        )
        assertEquals("top-level|ext:receiver|object", result)
    }
}
