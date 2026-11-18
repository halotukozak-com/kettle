package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.classfile.KettleClassFileWriter
import halotukozak.kettle.emitter.classfile.TastyAttributionPass
import halotukozak.kettle.emitter.pickle.NameTableWriter
import halotukozak.kettle.emitter.pickle.Scala3TreePickler
import halotukozak.kettle.emitter.pickle.TastyFileWriter
import halotukozak.kettle.emitter.testing.shouldCompile
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class TastyAttributionPassTest {
    @Test
    fun `uuidOf recovers exactly the uuid TastyFileWriter wrote into the header`() {
        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(SOLO)
        TastyAttributionPass.uuidOf(TastyFileWriter.assemble(names, asts)).toList() shouldEqual
            TastyFileWriter.uuidBytes(names, asts).toList()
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

        report.patched shouldEqual listOf(classPath)
        val patchedBytes = Files.readAllBytes(classPath).toString(Charsets.ISO_8859_1)
        patchedBytes shouldContain "TASTY"
        patchedBytes shouldContain "Scala"
        TastyAttributionPass.uuidOf(tastyBytes).toList() shouldEqual uuid.toList()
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
        report.created shouldEqual listOf(classPath)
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
        first.patched shouldHaveSize 1
        val afterFirst = Files.readAllBytes(classPath)

        val second = TastyAttributionPass.run(tmp)
        second.alreadyAttributed shouldHaveSize 1
        Files.readAllBytes(classPath).toList() shouldEqual afterFirst.toList()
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

        report.created shouldEqual listOf(nested.resolve("Foo.class"))
    }

    @Test
    fun `run on a nonexistent directory returns an empty report rather than throwing`(
        @TempDir tmp: Path,
    ) {
        val report = TastyAttributionPass.run(tmp.resolve("does/not/exist"))
        report.total shouldEqual 0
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

        report.skipped shouldHaveSize 1
        report.skipped.single() shouldContain "CompletionHandler.common\$package"
        report.created shouldEqual listOf(tmp.resolve("kettle/emitted/Foo.class"))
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
        report.patched shouldHaveSize 1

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
        result.shouldCompile()
    }

    companion {
        val SOLO = Scala3ObjectUnit(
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
