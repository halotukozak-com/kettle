package dev.kettle.emitter.stdlib

import dev.kettle.emitter.model.QualifiedRef
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test

class StdlibSymbolsTest {
    companion object {
        private lateinit var stdlib: StdlibSymbols

        @JvmStatic
        @BeforeAll
        fun openStdlib() {
            // The WHOLE oracle classpath: on 3.3.8 the stdlib spans scala3-library_3 + scala-library 2.13,
            // and on 3.8.4 scala3-library_3 is an empty shim backed by org.scala-lang:scala-library.
            stdlib = StdlibSymbols.open(ScalaOracle.classpathEntries)
        }
    }

    @Test
    fun `scala Any resolves to a package-owned, non-generic class`() {
        val any = stdlib.resolve(QualifiedRef.ANY)
        assertEquals("scala.Any", any.dottedName)
        assertEquals("scala", any.packageName)
        assertEquals("Any", any.simpleName)
        assertEquals(0, any.typeParamCount)
        assertFalse(any.isTrait)
        assertFalse(any.isAlias)
    }

    @Test
    fun `java lang Object resolves with the java lang package split`() {
        val obj = stdlib.resolve(QualifiedRef.OBJECT)
        assertEquals("java.lang.Object", obj.dottedName)
        assertEquals("java.lang", obj.packageName)
        assertEquals("Object", obj.simpleName)
        assertEquals(0, obj.typeParamCount)
    }

    @Test
    fun `scala AnyRef is an alias that resolves to java lang Object`() {
        val anyRef = stdlib.resolve(QualifiedRef.ANY_REF)
        assertEquals("java.lang.Object", anyRef.dottedName)
        assertEquals("scala.AnyRef", anyRef.requestedName)
        assertTrue(anyRef.isAlias, "AnyRef must be reported as an alias so the pickler writes Object")
    }

    @Test
    fun `scala Product resolves as a trait, and Unit as a class`() {
        val product = stdlib.resolve(QualifiedRef.PRODUCT)
        assertEquals("scala.Product", product.dottedName)
        assertEquals("scala", product.packageName)
        assertTrue(product.isTrait, "Product is a trait; a class cannot use it as its primary parent")
        assertEquals(0, product.typeParamCount)

        val unit = stdlib.resolve(QualifiedRef.UNIT)
        assertEquals("scala.Unit", unit.dottedName)
        assertFalse(unit.isTrait)
    }

    @Test
    fun `arity comes from the lookup, not from a guess`() {
        val function0 = stdlib.resolve(QualifiedRef("scala.Function0"))
        assertEquals("scala.Function0", function0.dottedName)
        assertEquals(1, function0.typeParamCount, "Function0 declares one type parameter (its result)")
        assertTrue(function0.isTrait)
    }

    @Test
    fun `an unknown reference fails loudly instead of producing a plausible wrong one`() {
        val error =
            assertThrows(StdlibResolutionException::class.java) {
                stdlib.resolve(QualifiedRef("scala.NotAThing"))
            }
        assertTrue(error.message!!.contains("scala.NotAThing"), "message was: " + error.message)
    }

    @Test
    fun `a truncated classpath resolves Any but not Product, which is why the whole classpath is required`() {
        val truncated = StdlibSymbols.open(listOf(ScalaOracle.scala3LibraryJar))
        // Any keeps working, which is exactly what makes the mistake hard to notice.
        assertEquals("scala.Any", runCatching { truncated.resolve(QualifiedRef.ANY).dottedName }.getOrNull())
        assertThrows(StdlibResolutionException::class.java) {
            truncated.resolve(QualifiedRef.PRODUCT)
        }
    }

    @Test
    fun `the oracle version under test is one of the two matrix legs`() {
        assertNotEquals("", ScalaOracle.scalaVersion)
        assertTrue(
            ScalaOracle.scalaVersion == "3.3.8" || ScalaOracle.scalaVersion == "3.8.4",
            "unexpected -PscalaTestVersion: " + ScalaOracle.scalaVersion,
        )
    }
}
