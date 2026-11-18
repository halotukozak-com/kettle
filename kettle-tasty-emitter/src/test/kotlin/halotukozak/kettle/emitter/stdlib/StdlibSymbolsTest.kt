package halotukozak.kettle.emitter.stdlib

import halotukozak.kettle.emitter.model.QualifiedRef
import halotukozak.kettle.emitter.support.openStdlib
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.catchToNull
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class StdlibSymbolsTest {
    companion {
        private val stdlib: StdlibSymbols = openStdlib()
    }

    @Test
    fun `scala Any resolves to a package-owned, non-generic class`() {
        val any = stdlib.resolve(QualifiedRef.ANY)
        any.dottedName shouldEqual NES("scala.Any")
        any.packageName shouldEqual NES("scala")
        any.simpleName shouldEqual NES("Any")
        any.typeParamCount shouldEqual 0
        any.isTrait.shouldBeFalse()
    }

    @Test
    fun `java lang Object resolves with the java lang package split`() {
        val obj = stdlib.resolve(QualifiedRef.OBJECT)
        obj.dottedName shouldEqual NES("java.lang.Object")
        obj.packageName shouldEqual NES("java.lang")
        obj.simpleName shouldEqual NES("Object")
        obj.typeParamCount shouldEqual 0
    }

    @Test
    fun `scala AnyRef resolves to java lang Object, with the originally requested name preserved`() {
        val anyRef = stdlib.resolve(QualifiedRef.ANY_REF)
        anyRef.dottedName shouldEqual NES("java.lang.Object")
        anyRef.requestedName shouldEqual NES("scala.AnyRef")
    }

    @Test
    fun `scala Product resolves as a trait, and Unit as a class`() {
        val product = stdlib.resolve(QualifiedRef.PRODUCT)
        product.dottedName shouldEqual NES("scala.Product")
        product.packageName shouldEqual NES("scala")
        withClue("Product is a trait; a class cannot use it as its primary parent") { product.isTrait.shouldBeTrue() }
        product.typeParamCount shouldEqual 0

        val unit = stdlib.resolve(QualifiedRef.UNIT)
        unit.dottedName shouldEqual NES("scala.Unit")
        unit.isTrait.shouldBeFalse()
    }

    @Test
    fun `arity comes from the lookup, not from a guess`() {
        val function0 = stdlib.resolve(QualifiedRef(NES("scala.Function0")))
        function0.dottedName shouldEqual NES("scala.Function0")
        withClue("Function0 declares one type parameter (its result)") { function0.typeParamCount shouldEqual 1 }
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
        catchToNull { truncated.resolve(QualifiedRef.ANY).dottedName } shouldEqual NES("scala.Any")
        shouldThrow<StdlibResolutionException> {
            truncated.resolve(QualifiedRef.PRODUCT)
        }
    }
}
