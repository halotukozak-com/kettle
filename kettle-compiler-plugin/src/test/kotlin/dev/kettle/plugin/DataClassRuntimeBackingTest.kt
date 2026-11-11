package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.RuntimeContract
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.haveField
import dev.kettle.testkit.haveMethod
import dev.kettle.util.urlClassLoaderOf
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.should
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * The real-pipeline proof: a real Kotlin `data class Point(val x: Int, val y: Int)`, compiled by a real
 * kotlinc through the real Kettle plugin, produces class files whose Scala 3 case-class members EXECUTE
 * correctly on a real JVM.
 */
class DataClassRuntimeBackingTest {
    private fun pointOutput(tmp: Path) = KettleEmittedClasspath.from(tmp, RuntimeContract.POINT_SOURCE)

    @Test
    fun `runtime backing runs with no skips and leaves no kettle-backing sidecar in the output`(
        @TempDir tmp: Path,
    ) {
        val out = pointOutput(tmp)

        out.attribution.runtimeBacking.skipped.shouldBeEmpty()
        withClue("a .kettle-backing sidecar survived into the output") {
            out.files.filter { it.endsWith(".kettle-backing") }.shouldBeEmpty()
        }
    }

    @Test
    fun `the emitted class files declare the full case-class protocol`(
        @TempDir tmp: Path,
    ) {
        val out = pointOutput(tmp)

        val module = ClassFileFacts.read(out.classesDir.resolve("kettle/sample/Point$.class"))
        module should haveField("MODULE$", "Lkettle/sample/Point$;")
        module should haveMethod("apply", "(II)Lkettle/sample/Point;")
        module should haveMethod("unapply", "(Lkettle/sample/Point;)Lkettle/sample/Point;")
        module should haveMethod("fromProduct", "(Lscala/Product;)Lkettle/sample/Point;")
        module should haveMethod("fromProduct", "(Lscala/Product;)Ljava/lang/Object;")

        val root = ClassFileFacts.read(out.classesDir.resolve("kettle/sample/Point.class"))
        root should haveMethod("x", "()I")
        root should haveMethod("_1", "()I")
        root should haveMethod("copy", "(II)Lkettle/sample/Point;")
        root should haveMethod("productElement", "(I)Ljava/lang/Object;")
        root.interfaces shouldContain "scala/Product"
    }

    @Test
    fun `the emitted classes execute correctly on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val out = pointOutput(tmp)
        val loader = urlClassLoaderOf(
            listOf(out.classesDir) + ScalaOracle.classpathEntries,
            ClassLoader.getPlatformClassLoader(),
        )

        val moduleClass = loader.loadClass("kettle.sample.Point$")
        val module = moduleClass.getField("MODULE$").get(null)
        val pointClass = loader.loadClass("kettle.sample.Point")

        val result = moduleClass
            .getMethod("apply", Int::class.javaPrimitiveType!!, Int::class.javaPrimitiveType!!)
            .invoke(module, 1, 2)

        assertEquals(1, pointClass.getMethod("_1").invoke(result))
        assertEquals(2, pointClass.getMethod("_2").invoke(result))
        assertEquals(1, pointClass.getMethod("x").invoke(result))
        assertEquals(2, pointClass.getMethod("productArity").invoke(result))
        assertEquals(1, pointClass.getMethod("productElement", Int::class.javaPrimitiveType!!).invoke(result, 0))
        assertEquals("y", pointClass.getMethod("productElementName", Int::class.javaPrimitiveType!!).invoke(result, 1))
        assertEquals("Point", pointClass.getMethod("productPrefix").invoke(result))
        assertEquals(true, pointClass.getMethod("canEqual", Any::class.java).invoke(result, result))

        val copy = pointClass
            .getMethod("copy", Int::class.javaPrimitiveType!!, Int::class.javaPrimitiveType!!)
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

        val missing = RuntimeContract
            .missingFrom(out.classesDir)
            .filter { it.ownerInternalName.startsWith("kettle/sample/Point") }

        withClue("Point-owned members still missing") { missing.shouldBeEmpty() }
    }
}
