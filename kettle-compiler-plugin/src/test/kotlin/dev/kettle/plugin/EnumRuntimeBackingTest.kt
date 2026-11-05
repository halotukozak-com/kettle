package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.RuntimeContract
import dev.kettle.plugin.support.primitiveClassOf
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.urlClassLoaderOf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * The real-pipeline proof: a real Kotlin `enum class Color { RED, GREEN, BLUE }`, compiled by a real
 * kotlinc through the real Kettle plugin, produces class files whose Scala 3 enum members EXECUTE
 * correctly on a real JVM — closing the DATA-02 runtime-execution half this plan's own objective scopes
 * (DATA-02 itself stays `[ ]` Pending; only 04-13's real-scalac round trip may tick it). Mirrors
 * `DataClassRuntimeBackingTest.kt` (04-11) exactly.
 */
class EnumRuntimeBackingTest {
    private fun colorOutput(tmp: Path) = KettleEmittedClasspath.from(tmp, RuntimeContract.COLOR_SOURCE)

    @Test
    fun `runtime backing runs with no skips and leaves no kettle-backing sidecar in the output`(
        @TempDir tmp: Path,
    ) {
        val out = colorOutput(tmp)

        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "unexpected skips: ${out.attribution.runtimeBacking.skipped}",
        )
        assertTrue(
            out.files.none { it.endsWith(".kettle-backing") },
            "a .kettle-backing sidecar survived into the output: ${out.files}",
        )
    }

    @Test
    fun `the emitted class files declare the full enum protocol`(
        @TempDir tmp: Path,
    ) {
        val out = colorOutput(tmp)

        val module = ClassFileFacts.read(out.classesDir.resolve("kettle/sample/Color\$.class"))
        assertTrue(module.hasField("MODULE\$", "Lkettle/sample/Color\$;"), "module facts: $module")
        assertTrue(module.hasField("RED", "Lkettle/sample/Color;"), "module facts: $module")
        assertTrue(module.hasField("GREEN", "Lkettle/sample/Color;"), "module facts: $module")
        assertTrue(module.hasField("BLUE", "Lkettle/sample/Color;"), "module facts: $module")
        assertTrue(module.hasMethod("values", "()[Lkettle/sample/Color;"), "module facts: $module")
        assertTrue(module.hasMethod("valueOf", "(Ljava/lang/String;)Lkettle/sample/Color;"), "module facts: $module")
        assertTrue(module.hasMethod("fromOrdinal", "(I)Lkettle/sample/Color;"), "module facts: $module")
        assertTrue(module.hasMethod("ordinal", "(Lkettle/sample/Color;)I"), "module facts: $module")
        assertTrue(module.hasMethod("ordinal", "(Ljava/lang/Object;)I"), "module facts: $module")

        val root = ClassFileFacts.read(out.classesDir.resolve("kettle/sample/Color.class"))
        assertTrue(root.hasMethod("canEqual", "(Ljava/lang/Object;)Z"), "root facts: $root")
        assertTrue(root.hasMethod("productArity", "()I"), "root facts: $root")
        assertTrue(root.hasMethod("productElement", "(I)Ljava/lang/Object;"), "root facts: $root")
        assertTrue(root.hasMethod("productPrefix", "()Ljava/lang/String;"), "root facts: $root")
        assertTrue(root.interfaces.contains("scala/Product"), "root interfaces: ${root.interfaces}")
        assertTrue(root.interfaces.contains("scala/reflect/Enum"), "root interfaces: ${root.interfaces}")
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
        val moduleClass = loader.loadClass("kettle.sample.Color\$")
        val module = moduleClass.getField("MODULE\$").get(null)
        val nativeRed = colorClass.getField("RED").get(null)

        val values = moduleClass.getMethod("values").invoke(module) as Array<*>
        assertEquals(3, values.size)

        val green = moduleClass.getMethod("valueOf", String::class.java).invoke(module, "GREEN")
        assertSame(colorClass.getField("GREEN").get(null), green)

        val red = moduleClass.getMethod("fromOrdinal", primitiveClassOf<Int>()).invoke(module, 0)
        assertSame(nativeRed, red)

        assertEquals(0, moduleClass.getMethod("ordinal", colorClass).invoke(module, nativeRed))

        assertEquals(true, colorClass.getMethod("canEqual", Any::class.java).invoke(nativeRed, nativeRed))
        assertEquals("RED", colorClass.getMethod("productPrefix").invoke(nativeRed))
        assertEquals(0, colorClass.getMethod("productArity").invoke(nativeRed))
    }

    @Test
    fun `RuntimeContract missingFrom reports no Color or Color-companion entry`(
        @TempDir tmp: Path,
    ) {
        val out = colorOutput(tmp)

        val missing = RuntimeContract
            .missingFrom(out.classesDir)
            .filter { it.ownerInternalName.startsWith("kettle/sample/Color") }

        assertTrue(missing.isEmpty(), "Color-owned members still missing: $missing")
    }

    @Test
    fun `RuntimeContract missingFrom is empty for Point and Color emitted together`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, RuntimeContract.POINT_SOURCE, RuntimeContract.COLOR_SOURCE)

        val missing = RuntimeContract.missingFrom(out.classesDir)

        assertTrue(
            missing.isEmpty(),
            "expected the whole RuntimeContract.REQUIRED set to be provided, still missing: $missing",
        )
    }
}
