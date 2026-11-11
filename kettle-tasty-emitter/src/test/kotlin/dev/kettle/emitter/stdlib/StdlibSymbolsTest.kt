package dev.kettle.emitter.stdlib

import dev.kettle.emitter.model.QualifiedRef
import dev.kettle.emitter.support.openStdlib
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.NES
import dev.kettle.util.catchToNull
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class StdlibSymbolsTest {
    companion {
        private val stdlib: StdlibSymbols = openStdlib()
    }

    @Test
    fun `scala Any resolves to a package-owned, non-generic class`() {
        val any = stdlib.resolve(QualifiedRef.ANY)
        assertEquals(NES("scala.Any"), any.dottedName)
        assertEquals(NES("scala"), any.packageName)
        assertEquals(NES("Any"), any.simpleName)
        assertEquals(0, any.typeParamCount)
        any.isTrait.shouldBeFalse()
    }

    @Test
    fun `java lang Object resolves with the java lang package split`() {
        val obj = stdlib.resolve(QualifiedRef.OBJECT)
        assertEquals(NES("java.lang.Object"), obj.dottedName)
        assertEquals(NES("java.lang"), obj.packageName)
        assertEquals(NES("Object"), obj.simpleName)
        assertEquals(0, obj.typeParamCount)
    }

    @Test
    fun `scala AnyRef resolves to java lang Object, with the originally requested name preserved`() {
        val anyRef = stdlib.resolve(QualifiedRef.ANY_REF)
        assertEquals(NES("java.lang.Object"), anyRef.dottedName)
        assertEquals(NES("scala.AnyRef"), anyRef.requestedName)
    }

    @Test
    fun `scala Product resolves as a trait, and Unit as a class`() {
        val product = stdlib.resolve(QualifiedRef.PRODUCT)
        assertEquals(NES("scala.Product"), product.dottedName)
        assertEquals(NES("scala"), product.packageName)
        withClue("Product is a trait; a class cannot use it as its primary parent") { product.isTrait.shouldBeTrue() }
        assertEquals(0, product.typeParamCount)

        val unit = stdlib.resolve(QualifiedRef.UNIT)
        assertEquals(NES("scala.Unit"), unit.dottedName)
        unit.isTrait.shouldBeFalse()
    }

    @Test
    fun `arity comes from the lookup, not from a guess`() {
        val function0 = stdlib.resolve(QualifiedRef(NES("scala.Function0")))
        assertEquals(NES("scala.Function0"), function0.dottedName)
        assertEquals(1, function0.typeParamCount, "Function0 declares one type parameter (its result)")
        function0.isTrait.shouldBeTrue()
    }

    @Test
    fun `an unknown reference fails loudly instead of producing a plausible wrong one`() {
        val error = assertThrows<StdlibResolutionException> {
            stdlib.resolve(QualifiedRef(NES("scala.NotAThing")))
        }
        error.message.shouldNotBeNull() shouldContain "scala.NotAThing"
    }

    @Test
    fun `a truncated classpath resolves Any but not Product, which is why the whole classpath is required`() {
        val truncated = StdlibSymbols.open([ScalaOracle.scala3LibraryJar])
        // Any keeps working, which is exactly what makes the mistake hard to notice.
        assertEquals(NES("scala.Any"), catchToNull { truncated.resolve(QualifiedRef.ANY).dottedName })
        assertThrows<StdlibResolutionException> {
            truncated.resolve(QualifiedRef.PRODUCT)
        }
    }

    @Test
    fun `the oracle version under test is the single matrix leg`() {
        assertEquals("3.9.0", ScalaOracle.scalaVersion, "unexpected -PscalaTestVersion: " + ScalaOracle.scalaVersion)
    }
}
