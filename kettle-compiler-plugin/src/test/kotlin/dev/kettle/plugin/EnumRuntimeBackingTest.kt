package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.RuntimeContract
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.shouldHaveField
import dev.kettle.testkit.shouldHaveMethod
import dev.kettle.util.urlClassLoaderOf
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * The real-pipeline proof: a real Kotlin `enum class Color { RED, GREEN, BLUE }`, compiled by a real
 * kotlinc through the real Kettle plugin, produces class files whose Scala 3 enum members EXECUTE
 * correctly on a real JVM. Mirrors `DataClassRuntimeBackingTest.kt` exactly.
 */
class EnumRuntimeBackingTest {
    private fun colorOutput(tmp: Path) = KettleEmittedClasspath.from(tmp, RuntimeContract.COLOR_SOURCE)

    @Test
    fun `runtime backing runs with no skips and leaves no kettle-backing sidecar in the output`(
        @TempDir tmp: Path,
    ) {
        val out = colorOutput(tmp)

        out.attribution.runtimeBacking.skipped.shouldBeEmpty()
        withClue("a .kettle-backing sidecar survived into the output") {
            out.files.filter { it.endsWith(".kettle-backing") }.shouldBeEmpty()
        }
    }

    @Test
    fun `the emitted class files declare the full enum protocol`(
        @TempDir tmp: Path,
    ) {
        val out = colorOutput(tmp)

        val module = ClassFileFacts.read(out.classesDir.resolve("kettle/sample/Color$.class"))
        module.shouldHaveField("MODULE$", "Lkettle/sample/Color$;")
        module.shouldHaveField("RED", "Lkettle/sample/Color;")
        module.shouldHaveField("GREEN", "Lkettle/sample/Color;")
        module.shouldHaveField("BLUE", "Lkettle/sample/Color;")
        module.shouldHaveMethod("values", "()[Lkettle/sample/Color;")
        module.shouldHaveMethod("valueOf", "(Ljava/lang/String;)Lkettle/sample/Color;")
        module.shouldHaveMethod("fromOrdinal", "(I)Lkettle/sample/Color;")
        module.shouldHaveMethod("ordinal", "(Lkettle/sample/Color;)I")
        module.shouldHaveMethod("ordinal", "(Ljava/lang/Object;)I")

        val root = ClassFileFacts.read(out.classesDir.resolve("kettle/sample/Color.class"))
        root.shouldHaveMethod("canEqual", "(Ljava/lang/Object;)Z")
        root.shouldHaveMethod("productArity", "()I")
        root.shouldHaveMethod("productElement", "(I)Ljava/lang/Object;")
        root.shouldHaveMethod("productPrefix", "()Ljava/lang/String;")
        root.interfaces shouldContain "scala/Product"
        root.interfaces shouldContain "scala/reflect/Enum"
    }

    @Test
    fun `the emitted classes execute correctly on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val out = colorOutput(tmp)
        // kotlinc compiles Color's synthesized 'entries' val into a call to kotlin.enums.EnumEntriesKt --
        // absent from ScalaOracle's own (scala-only) classpath, so it is located directly from this
        // already-running Kotlin test module's own classloader and added explicitly.
        val kotlinStdlibJar = Path.of(
            Class
                .forName("kotlin.enums.EnumEntriesKt")
                .protectionDomain.codeSource.location
                .toURI(),
        )
        // `+ listOf(kotlinStdlibJar)`, not `+ kotlinStdlibJar`: java.nio.file.Path implements
        // Iterable<Path>, so appending the bare Path resolves to the Iterable `plus` overload and
        // silently flattens it into its own name elements instead of adding it as one path.
        val loader = urlClassLoaderOf(
            listOf(out.classesDir) + ScalaOracle.classpathEntries + listOf(kotlinStdlibJar),
            ClassLoader.getPlatformClassLoader(),
        )

        val colorClass = loader.loadClass("kettle.sample.Color")
        val moduleClass = loader.loadClass("kettle.sample.Color$")
        val module = moduleClass.getField("MODULE$").get(null)
        val nativeRed = colorClass.getField("RED").get(null)

        val values = moduleClass.getMethod("values").invoke(module) as Array<*>
        values shouldHaveSize 3

        val green = moduleClass.getMethod("valueOf", String::class.java).invoke(module, "GREEN")
        green shouldBeSameInstanceAs colorClass.getField("GREEN").get(null)

        val red = moduleClass.getMethod("fromOrdinal", Int::class.javaPrimitiveType!!).invoke(module, 0)
        red shouldBeSameInstanceAs nativeRed

        moduleClass.getMethod("ordinal", colorClass).invoke(module, nativeRed) shouldBe 0

        colorClass.getMethod("canEqual", Any::class.java).invoke(nativeRed, nativeRed) shouldBe true
        colorClass.getMethod("productPrefix").invoke(nativeRed) shouldBe "RED"
        colorClass.getMethod("productArity").invoke(nativeRed) shouldBe 0
    }

    @Test
    fun `RuntimeContract missingFrom reports no Color or Color-companion entry`(
        @TempDir tmp: Path,
    ) {
        val out = colorOutput(tmp)

        val missing = RuntimeContract
            .missingFrom(out.classesDir)
            .filter { it.ownerInternalName.startsWith("kettle/sample/Color") }

        withClue("Color-owned members still missing") { missing.shouldBeEmpty() }
    }

    @Test
    fun `RuntimeContract missingFrom is empty for Point and Color emitted together`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, RuntimeContract.POINT_SOURCE, RuntimeContract.COLOR_SOURCE)

        val missing = RuntimeContract.missingFrom(out.classesDir)

        withClue("expected the whole RuntimeContract.REQUIRED set to be provided") {
            missing.shouldBeEmpty()
        }
    }
}
