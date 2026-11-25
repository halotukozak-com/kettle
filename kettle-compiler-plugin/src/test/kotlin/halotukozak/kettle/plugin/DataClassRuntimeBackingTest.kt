package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.KettleEmittedClasspath
import halotukozak.kettle.plugin.support.RuntimeContract
import halotukozak.kettle.testkit.ClassFileFacts
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.haveField
import halotukozak.kettle.testkit.haveMethod
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.urlClassLoaderOf
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.should
import io.kotest.matchers.types.shouldBeSameInstanceAs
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

        out.attribution.runtimeBacking.skipped
            .shouldBeEmpty()
        out.files.filter { it.endsWith(".kettle-backing") }.shouldBeEmpty()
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
        root.interfaces shouldContain JvmInternalName("scala/Product")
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
        val intType = Int::class.javaPrimitiveType.shouldNotBeNull()

        val result = moduleClass
            .getMethod("apply", intType, intType)
            .invoke(module, 1, 2)

        pointClass.getMethod("_1").invoke(result) shouldEqual 1
        pointClass.getMethod("_2").invoke(result) shouldEqual 2
        pointClass.getMethod("x").invoke(result) shouldEqual 1
        pointClass.getMethod("productArity").invoke(result) shouldEqual 2
        pointClass.getMethod("productElement", intType).invoke(result, 0) shouldEqual 1
        pointClass.getMethod("productElementName", intType).invoke(result, 1) shouldEqual "y"
        pointClass.getMethod("productPrefix").invoke(result) shouldEqual "Point"
        pointClass.getMethod("canEqual", Any::class.java).invoke(result, result) shouldEqual true

        val copy = pointClass
            .getMethod("copy", intType, intType)
            .invoke(result, 3, 4)
        pointClass.getMethod("_1").invoke(copy) shouldEqual 3

        val unapplied = moduleClass.getMethod("unapply", pointClass).invoke(module, result)
        unapplied shouldBeSameInstanceAs result
    }

    @Test
    fun `RuntimeContract missingFrom reports no Point or Point-companion entry`(
        @TempDir tmp: Path,
    ) {
        val out = pointOutput(tmp)

        val missing = RuntimeContract
            .missingFrom(out.classesDir)
            .filter { it.ownerInternalName.startsWith("kettle/sample/Point") }

        missing.shouldBeEmpty()
    }
}
