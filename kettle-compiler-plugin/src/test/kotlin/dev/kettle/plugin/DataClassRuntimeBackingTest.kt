package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.RuntimeContract
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.net.URLClassLoader
import java.nio.file.Path

/**
 * The real-pipeline proof: a real Kotlin `data class Point(val x: Int, val y: Int)`, compiled by a real
 * kotlinc through the real Kettle plugin, produces class files whose Scala 3 case-class members EXECUTE
 * correctly on a real JVM — closing the DATA-01 runtime-execution half this plan's own objective scopes
 * (DATA-01 itself stays `[ ]` Pending; only 04-13's real-scalac round trip may tick it).
 */
class DataClassRuntimeBackingTest {
    private fun pointOutput(tmp: Path) = KettleEmittedClasspath.from(tmp, RuntimeContract.POINT_SOURCE)

    @Test
    fun `runtime backing runs with no skips and leaves no kettle-backing sidecar in the output`(
        @TempDir tmp: Path,
    ) {
        val out = pointOutput(tmp)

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
    fun `the emitted class files declare the full case-class protocol`(
        @TempDir tmp: Path,
    ) {
        val out = pointOutput(tmp)

        val module = ClassFileFacts.read(out.classesDir.resolve("kettle/sample/Point\$.class"))
        assertTrue(module.hasField("MODULE\$", "Lkettle/sample/Point\$;"), "module facts: $module")
        assertTrue(module.hasMethod("apply", "(II)Lkettle/sample/Point;"), "module facts: $module")
        assertTrue(module.hasMethod("unapply", "(Lkettle/sample/Point;)Lkettle/sample/Point;"), "module facts: $module")
        assertTrue(module.hasMethod("fromProduct", "(Lscala/Product;)Lkettle/sample/Point;"), "module facts: $module")
        assertTrue(module.hasMethod("fromProduct", "(Lscala/Product;)Ljava/lang/Object;"), "module facts: $module")

        val root = ClassFileFacts.read(out.classesDir.resolve("kettle/sample/Point.class"))
        assertTrue(root.hasMethod("x", "()I"), "root facts: $root")
        assertTrue(root.hasMethod("_1", "()I"), "root facts: $root")
        assertTrue(root.hasMethod("copy", "(II)Lkettle/sample/Point;"), "root facts: $root")
        assertTrue(root.hasMethod("productElement", "(I)Ljava/lang/Object;"), "root facts: $root")
        assertTrue(root.interfaces.contains("scala/Product"), "root interfaces: ${root.interfaces}")
    }

    @Test
    fun `the emitted classes execute correctly on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val out = pointOutput(tmp)
        val urls =
            (listOf(out.classesDir) + ScalaOracle.classpathEntries)
                .map { it.toUri().toURL() }
                .toTypedArray()
        val loader = URLClassLoader(urls, ClassLoader.getPlatformClassLoader())

        val moduleClass = loader.loadClass("kettle.sample.Point\$")
        val module = moduleClass.getField("MODULE\$").get(null)
        val pointClass = loader.loadClass("kettle.sample.Point")

        val result =
            moduleClass
                .getMethod("apply", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                .invoke(module, 1, 2)

        assertEquals(1, pointClass.getMethod("_1").invoke(result))
        assertEquals(2, pointClass.getMethod("_2").invoke(result))
        assertEquals(1, pointClass.getMethod("x").invoke(result))
        assertEquals(2, pointClass.getMethod("productArity").invoke(result))
        assertEquals(1, pointClass.getMethod("productElement", Int::class.javaPrimitiveType).invoke(result, 0))
        assertEquals("y", pointClass.getMethod("productElementName", Int::class.javaPrimitiveType).invoke(result, 1))
        assertEquals("Point", pointClass.getMethod("productPrefix").invoke(result))
        assertEquals(true, pointClass.getMethod("canEqual", Any::class.java).invoke(result, result))

        val copy =
            pointClass
                .getMethod("copy", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                .invoke(result, 3, 4)
        assertEquals(3, pointClass.getMethod("_1").invoke(copy))

        val unapplied = moduleClass.getMethod("unapply", pointClass).invoke(module, result)
        assertSame(result, unapplied)
    }

    @Test
    fun `RuntimeContract missingFrom reports no Point or Point-companion entry`(
        @TempDir tmp: Path,
    ) {
        val out = pointOutput(tmp)

        val missing =
            RuntimeContract
                .missingFrom(out.classesDir)
                .filter { it.ownerInternalName.startsWith("kettle/sample/Point") }

        assertTrue(missing.isEmpty(), "Point-owned members still missing: $missing")
    }
}
