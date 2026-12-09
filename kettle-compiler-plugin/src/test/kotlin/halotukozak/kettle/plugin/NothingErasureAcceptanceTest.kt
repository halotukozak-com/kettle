package halotukozak.kettle.plugin

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.emitter.testing.shouldCompile
import halotukozak.kettle.plugin.support.compilePlainFixtureJar
import halotukozak.kettle.testkit.ClassFileFacts
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.shouldHaveMethod
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.ZipFile
import halotukozak.kettle.util.shouldContainEntry
import halotukozak.kettle.util.urlClassLoaderOf
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * A real kotlinc fixture whose signatures carry `Nothing` -- a top-level function, an extension function, an
 * object member, and a `Nothing?` parameter -- links and executes from a real `-Werror` Scala 3 consumer on
 * a real JVM (the executing runs live in the `nothingerasure-*` fixture folders): the facade keeps scalac's own `Nothing$` erasure (what the consumer's compiled call site
 * links against) while the real kotlinc host declares `Void`, bridged by a `CHECKCAST` in the forwarder.
 */
class NothingErasureAcceptanceTest {
    companion {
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

            object NothingConsumer {
              def run: String = {
                val a = try { boom("top-level"); "not thrown" } catch { case e: IllegalStateException => e.getMessage }
                val b = try { new java.lang.StringBuilder("ext:").failInto("receiver"); "not thrown" } catch { case e: IllegalStateException => e.getMessage }
                val c = try { Halt.now("object"); "not thrown" } catch { case e: IllegalStateException => e.getMessage }
                a + "|" + b + "|" + c
              }
            }
            """
    }

    private fun jarEntryNames(jar: Path): Set<String> = ZipFile(jar.toFile()).use { zip ->
        zip.names
    }

    private fun readJarEntryBytes(jar: Path, entryName: String): ByteArray = jar shouldContainEntry entryName

    data class NothingErasureFixture(val plainJar: Path, val derived: DerivedJarAssembler.DerivedJar,)

    /** Derives [fileName]/[fixture] through the real metadata (derived-jar) path and asserts every
     *  skip/diagnostic channel is empty BEFORE returning -- the evidence must be recorded even on a red run,
     *  per this project's own measurement-first test discipline. */
    private fun deriveNothingFixture(
        tmp: Path,
        fileName: String = "NothingShapes.kt",
        fixture: String = NOTHING_FIXTURE,
    ): NothingErasureFixture {
        val plainJar = compilePlainFixtureJar(tmp, fileName, fixture)
        val derived = DerivedJarAssembler.assemble(
            plainJar = plainJar,
            classpath = [kotlinStdlibJar],
            workRoot = Files.createDirectories(tmp.resolve("derive")),
            outJar = tmp.resolve("derived.jar"),
        )
        println("Nothing-erasure derive: skipped=${derived.skipped}")
        println("Nothing-erasure derive: frontEndDiagnostics=${derived.frontEndDiagnostics}")
        println("Nothing-erasure derive: mapperUnsupported=${derived.mapperUnsupported}")
        println("Nothing-erasure derive: runtimeBacking.skipped=${derived.report.runtimeBacking.skipped}")
        derived.skipped.shouldBeEmpty()
        derived.frontEndDiagnostics.shouldBeEmpty()
        derived.mapperUnsupported.shouldBeEmpty()
        derived.report.runtimeBacking.skipped
            .shouldBeEmpty()
        return NothingErasureFixture(plainJar, derived)
    }

    @Test
    fun `Nothing-returning top-level, extension and object members execute from Scala on the metadata path`(
        @TempDir tmp: Path,
    ) {
        val derived = deriveNothingFixture(tmp).derived

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf("NothingConsumer.scala" to NOTHING_CONSUMER.trimIndent()),
            consumerOut,
            extraClasspath = [derived.jar, kotlinStdlibJar],
            options = ["-Werror"],
        )
        compiled.shouldCompile()

        val consumerRefs = ClassFileFacts.referencesFrom(consumerOut, NES("kettle/nothing/"))
        val boomRef = consumerRefs.singleOrNull { it.name == NES("boom") }
        withClue("boom reference was: $boomRef; all refs were: $consumerRefs") {
            boomRef?.descriptor shouldEqual Descriptor("(Ljava/lang/String;)Lscala/runtime/Nothing$;")
        }

        val facadeEntry = withClue({
            "no package-facade class found in ${derived.jar}; entries were: ${jarEntryNames(derived.jar)}"
        }) {
            jarEntryNames(derived.jar)
                .singleOrNull {
                    it.startsWith("kettle/nothing/") && it.endsWith($$"$package$.class") &&
                        !it.contains($$"$object$package")
                }.shouldNotBeNull()
        }
        val facadeFacts = ClassFileFacts.read(readJarEntryBytes(derived.jar, facadeEntry))
        facadeFacts.shouldHaveMethod("boom", "(Ljava/lang/String;)Lscala/runtime/Nothing$;")
    }

    // Kettle types a Kotlin `Nothing?` parameter as Scala `Nothing`, so a Scala caller cannot pass `null`
    // (measured: `Found: Null, Required: Nothing`) -- this proves parameter position by reflection instead,
    // loading the real derived facade on a real JVM and calling it with a null argument directly.
    @Test
    fun `a Nothing-question-mark parameter forwards to kotlinc's Void host on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val (plainJar, derived) = deriveNothingFixture(tmp)

        val hostEntry = jarEntryNames(plainJar).single { it == "kettle/nothing/NothingShapesKt.class" }
        val hostFacts = ClassFileFacts.read(readJarEntryBytes(plainJar, hostEntry))
        hostFacts.shouldHaveMethod("pick", "(Ljava/lang/Object;Ljava/lang/Void;)Ljava/lang/Object;")
        hostFacts.shouldHaveMethod("pickInt", "(ILjava/lang/Void;)I")

        val facadeEntry = withClue({
            "no package-facade class found in ${derived.jar}; entries were: ${jarEntryNames(derived.jar)}"
        }) {
            jarEntryNames(derived.jar)
                .singleOrNull {
                    it.startsWith("kettle/nothing/") && it.endsWith($$"$package$.class") &&
                        !it.contains($$"$object$package")
                }.shouldNotBeNull()
        }
        val facadeFacts = ClassFileFacts.read(readJarEntryBytes(derived.jar, facadeEntry))
        facadeFacts.shouldHaveMethod("pick", "(Ljava/lang/Object;Lscala/runtime/Nothing$;)Ljava/lang/Object;")
        facadeFacts.shouldHaveMethod("pickInt", "(ILscala/runtime/Nothing$;)I")

        // scala.runtime.Nothing$ is declared in the plain `scala-library` jar (the Scala 2-heritage
        // runtime support classes Scala 3 still depends on for this), not `scala3-library_3` --
        // javap-measured against the pinned scala-library-3.9.0.jar.
        val scalaLibraryJar = ScalaOracle.classpathEntries.single {
            it.fileName.toString().startsWith("scala-library-")
        }
        val facadeInternalName = facadeEntry.removeSuffix(".class")
        val facadeFqn = facadeInternalName.replace('/', '.')
        val loader = urlClassLoaderOf(
            listOf(derived.jar, kotlinStdlibJar, scalaLibraryJar),
            ClassLoader.getPlatformClassLoader(),
        )
        try {
            val moduleClass = loader.loadClass(facadeFqn)
            val module = moduleClass.getField("MODULE$").get(null)
            val nothingClass = loader.loadClass("scala.runtime.Nothing$")

            val pickMethod = moduleClass.getMethod("pick", Any::class.java, nothingClass)
            pickMethod.invoke(module, "v", null) shouldEqual "v"

            val pickIntMethod = moduleClass.getMethod("pickInt", Int::class.javaPrimitiveType, nothingClass)
            pickIntMethod.invoke(module, 7, null) shouldEqual 7
        } finally {
            loader.close()
        }
    }
}
