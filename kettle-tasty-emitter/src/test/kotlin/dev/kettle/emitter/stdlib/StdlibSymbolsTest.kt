package dev.kettle.emitter.stdlib

import dev.kettle.emitter.model.QualifiedRef
import dev.kettle.emitter.support.openStdlib
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.NES
import dev.kettle.util.catchToNull
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class StdlibSymbolsTest {
    companion {
        private val stdlib: StdlibSymbols = openStdlib()
    }

    @Test
    fun `scala Any resolves to a package-owned, non-generic class`() {
        val any = stdlib.resolve(QualifiedRef.ANY)
        any.dottedName shouldBe NES("scala.Any")
        any.packageName shouldBe NES("scala")
        any.simpleName shouldBe NES("Any")
        any.typeParamCount shouldBe 0
        any.isTrait.shouldBeFalse()
    }

    @Test
    fun `java lang Object resolves with the java lang package split`() {
        val obj = stdlib.resolve(QualifiedRef.OBJECT)
        obj.dottedName shouldBe NES("java.lang.Object")
        obj.packageName shouldBe NES("java.lang")
        obj.simpleName shouldBe NES("Object")
        obj.typeParamCount shouldBe 0
    }

    @Test
    fun `scala AnyRef resolves to java lang Object, with the originally requested name preserved`() {
        val anyRef = stdlib.resolve(QualifiedRef.ANY_REF)
        anyRef.dottedName shouldBe NES("java.lang.Object")
        anyRef.requestedName shouldBe NES("scala.AnyRef")
    }

    @Test
    fun `scala Product resolves as a trait, and Unit as a class`() {
        val product = stdlib.resolve(QualifiedRef.PRODUCT)
        product.dottedName shouldBe NES("scala.Product")
        product.packageName shouldBe NES("scala")
        withClue("Product is a trait; a class cannot use it as its primary parent") { product.isTrait.shouldBeTrue() }
        product.typeParamCount shouldBe 0

        val unit = stdlib.resolve(QualifiedRef.UNIT)
        unit.dottedName shouldBe NES("scala.Unit")
        unit.isTrait.shouldBeFalse()
    }

    @Test
    fun `arity comes from the lookup, not from a guess`() {
        val function0 = stdlib.resolve(QualifiedRef(NES("scala.Function0")))
        function0.dottedName shouldBe NES("scala.Function0")
        withClue("Function0 declares one type parameter (its result)") { function0.typeParamCount shouldBe 1 }
        function0.isTrait.shouldBeTrue()
    }

    @Test
    fun `an unknown reference fails loudly instead of producing a plausible wrong one`() {
        val error = shouldThrow<StdlibResolutionException> {
            stdlib.resolve(QualifiedRef(NES("scala.NotAThing")))
        }
        error.message.shouldNotBeNull() shouldContain "scala.NotAThing"
    }

    @Test
    fun `a truncated classpath resolves Any but not Product, which is why the whole classpath is required`() {
        val truncated = StdlibSymbols.open([ScalaOracle.scala3LibraryJar])
        // Any keeps working, which is exactly what makes the mistake hard to notice.
        catchToNull { truncated.resolve(QualifiedRef.ANY).dottedName } shouldBe NES("scala.Any")
        shouldThrow<StdlibResolutionException> {
            truncated.resolve(QualifiedRef.PRODUCT)
        }
    }

    @Test
    fun `the oracle version under test is the single matrix leg`() {
        withClue("unexpected -PscalaTestVersion: " + ScalaOracle.scalaVersion) {
            ScalaOracle.scalaVersion shouldBe "3.9.0"
        }
    }
}
