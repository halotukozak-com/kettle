package dev.kettle.emitter

import dev.kettle.emitter.classfile.KettleClassFileWriter
import dev.kettle.emitter.classfile.TastyAttributionPass
import dev.kettle.emitter.pickle.NameTableWriter
import dev.kettle.emitter.pickle.Scala3TreePickler
import dev.kettle.emitter.pickle.TastyFileWriter
import dev.kettle.emitter.pickle.TastyVersionTarget
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class TastyAttributionPassTest {
    @Test
    fun `uuidOf recovers exactly the uuid TastyFileWriter wrote into the header`() {
        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(SOLO)
        assertArrayEquals(
            TastyFileWriter.uuidBytes(names, asts),
            TastyAttributionPass.uuidOf(TastyFileWriter.assemble(names, asts)),
            "header parse drifted from TastyFileWriter's layout (tooling string is '" +
                TastyVersionTarget.TOOLING + "')",
        )
    }

    @Test
    fun `run patches an unattributed sibling class file and reports it as patched`(
        @TempDir tmp: Path,
    ) {
        val written = Scala3TastyEmitter().writeTo(SOLO, tmp, createRootClassFile = false)
        val tastyBytes = Files.readAllBytes(written.first { it.toString().endsWith(".tasty") })
        val uuid = TastyAttributionPass.uuidOf(tastyBytes)
        val classPath = tmp.resolve("kettle/emitted/Solo.class")
        Files.write(
            classPath,
            KettleClassFileWriter.emptyClass(KettleClassFileWriter.internalName(NES("kettle.emitted"), NES("Solo"))),
        )

        val report = TastyAttributionPass.run(tmp)

        assertEquals(listOf(classPath), report.patched)
        val patchedBytes = Files.readAllBytes(classPath).toString(Charsets.ISO_8859_1)
        patchedBytes shouldContain "TASTY"
        patchedBytes shouldContain "Scala"
        assertArrayEquals(uuid, TastyAttributionPass.uuidOf(tastyBytes))
    }

    @Test
    fun `run creates a class file when none exists and reports it as created`(
        @TempDir tmp: Path,
    ) {
        Files.createDirectories(tmp.resolve("kettle/emitted"))
        val tastyPath = tmp.resolve("kettle/emitted/Foo.tasty")
        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(SOLO)
        Files.write(tastyPath, TastyFileWriter.assemble(names, asts))

        val report = TastyAttributionPass.run(tmp)

        val classPath = tmp.resolve("kettle/emitted/Foo.class")
        assertEquals(listOf(classPath), report.created)
        classPath.shouldExist()
        Files.readAllBytes(classPath).toString(Charsets.ISO_8859_1) shouldContain "TASTY"
    }

    @Test
    fun `run twice is a no-op the second time and leaves bytes byte-for-byte unchanged`(
        @TempDir tmp: Path,
    ) {
        Scala3TastyEmitter().writeTo(SOLO, tmp, createRootClassFile = false)
        val classPath = tmp.resolve("kettle/emitted/Solo.class")
        Files.write(
            classPath,
            KettleClassFileWriter.emptyClass(KettleClassFileWriter.internalName(NES("kettle.emitted"), NES("Solo"))),
        )

        val first = TastyAttributionPass.run(tmp)
        assertEquals(1, first.patched.size)
        val afterFirst = Files.readAllBytes(classPath)

        val second = TastyAttributionPass.run(tmp)
        assertEquals(1, second.alreadyAttributed.size)
        assertArrayEquals(afterFirst, Files.readAllBytes(classPath))
    }

    @Test
    fun `run recurses into package subdirectories and ignores non-tasty files`(
        @TempDir tmp: Path,
    ) {
        val nested = tmp.resolve("a/b/c")
        Files.createDirectories(nested)
        Files.writeString(nested.resolve("notes.txt"), "not a tasty file")
        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(SOLO)
        Files.write(nested.resolve("Foo.tasty"), TastyFileWriter.assemble(names, asts))

        val report = TastyAttributionPass.run(tmp)

        assertEquals(listOf(nested.resolve("Foo.class")), report.created)
    }

    @Test
    fun `run on a nonexistent directory returns an empty report rather than throwing`(
        @TempDir tmp: Path,
    ) {
        val report = TastyAttributionPass.run(tmp.resolve("does/not/exist"))
        assertEquals(0, report.total)
    }

    @Test
    fun `run skips a unit whose own file name carries a literal dot instead of aborting the whole batch`(
        @TempDir tmp: Path,
    ) {
        // Mirrors the real crash on kotlinx-coroutines-core-jvm:1.8.0's Kotlin-Multiplatform common-package
        // facades (kotlinx/coroutines/CompletionHandler.common$package.tasty,
        // kotlinx/coroutines/internal/Synchronized.common$package.tasty): nameWithoutExtension strips only
        // the trailing ".tasty", leaving a base name that itself contains a literal '.' -- illegal as a JVM
        // internal name (only '/' is a legal package separator), which previously made
        // KettleClassFileWriter.emptyClass throw IllegalArgumentException uncaught, aborting the whole
        // directory walk rather than skipping just this one unit.
        Files.createDirectories(tmp.resolve("kettle/emitted"))
        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(SOLO)
        Files.write(
            tmp.resolve("kettle/emitted/CompletionHandler.common\$package.tasty"),
            TastyFileWriter.assemble(names, asts),
        )
        Files.write(tmp.resolve("kettle/emitted/Foo.tasty"), TastyFileWriter.assemble(names, asts))

        val report = TastyAttributionPass.run(tmp)

        assertEquals(1, report.skipped.size, "report was: $report")
        report.skipped.single() shouldContain "CompletionHandler.common\$package"
        assertEquals(listOf(tmp.resolve("kettle/emitted/Foo.class")), report.created)
    }

    @Test
    fun `production emission plus attribution compose against a real Scala 3 compiler`(
        @TempDir tmp: Path,
    ) {
        val dep = tmp.resolve("dep")
        Scala3TastyEmitter().writeTo(SOLO, dep, createRootClassFile = false)

        // Stand in for kotlinc's own output: an ordinary unattributed class file for Solo.
        Files.write(
            dep.resolve("kettle/emitted/Solo.class"),
            KettleClassFileWriter.emptyClass(KettleClassFileWriter.internalName(NES("kettle.emitted"), NES("Solo"))),
        )

        val report = TastyAttributionPass.run(dep)
        assertEquals(1, report.patched.size, "report was: $report")

        val result = ScalaOracle.compile(
            mapOf(
                "C.scala" to
                    "package kettle.consumer\n\nobject C {\n" +
                    "  val s: String = kettle.emitted.Solo.greet()\n}\n",
            ),
            tmp.resolve("out"),
            extraClasspath = [dep],
            options = ["-Werror"],
        )
        withClue(
            "scalac rejected the attributed, production-emitted Solo:\n" + result.output,
        ) {
            result.success.shouldBeTrue()
        }
    }

    companion {
        val SOLO = Scala3SourceUnit(
            packageName = NES("kettle.emitted"),
            rootName = NES("Solo"),
            objectDef = Scala3ObjectDef(
                packageName = NES("kettle.emitted"),
                simpleName = NES("Solo"),
                methods = [Scala3DefDef(NES("greet"), Scala3TypeRef.STRING)],
            ),
        )
    }
}
