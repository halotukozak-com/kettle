package halotukozak.kettle.model.testing

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.should
import io.kotest.matchers.shouldNot
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class KModuleLookupMatchersTest {
    private val pkg = NES("kettle.sample")
    private val unit = KTypeRef(packageName = NES("kotlin"), simpleName = NES("Unit"))

    private fun fn(name: String) = KFunctionDecl(NES(name), unit)

    private fun cls(
        name: String,
        functions: List<KFunctionDecl> = [],
        nested: List<KClassDecl> = []
    ) = KClassDecl(pkg, NES(name), KPlainClass(), functions = functions, nested = nested)

    private val inner = cls("Inner", functions = [fn("deep")])
    private val outer = cls("Outer", functions = [fn("member")], nested = [inner])
    private val top = fn("topLevel")
    private val module = KModule(
        files = [
            KFileDecl(pkg, NES("A.kt"), classes = [outer], topLevelFunctions = [top]),
            KFileDecl(pkg, NES("B.kt"), classes = [cls("Circle")]),
        ],
    )

    @Test
    fun `shouldContainClassNamed returns a top-level and a nested class`() {
        (module shouldContainClassNamed "Circle").simpleName shouldEqual NES("Circle")
        (module shouldContainClassNamed "Outer") shouldEqual outer
        (module shouldContainClassNamed "Inner") shouldEqual inner
    }

    @Test
    fun `shouldContainClassNamed fails naming the class and the files`() {
        val error = shouldThrow<AssertionError> { module shouldContainClassNamed "Square" }

        error.message.orEmpty() shouldContain "class Square not found"
        error.message.orEmpty() shouldContain "A.kt"
        error.message.orEmpty() shouldContain "B.kt"
    }

    @Test
    fun `shouldContainClassNamed fails on an empty module`() {
        val error = shouldThrow<AssertionError> { KModule() shouldContainClassNamed "Circle" }

        error.message.orEmpty() shouldContain "class Circle not found in module (files: [])"
    }

    @Test
    fun `containClassNamed negated fails when the class exists`() {
        module shouldNot containClassNamed("Square")
        val error = shouldThrow<AssertionError> { module shouldNot containClassNamed("Inner") }

        error.message.orEmpty() shouldContain "should not declare a class named Inner"
    }

    @Test
    fun `shouldContainFunctionNamed finds top-level, member and nested-member functions`() {
        (module shouldContainFunctionNamed "topLevel") shouldEqual top
        (module shouldContainFunctionNamed "member").name shouldEqual NES("member")
        (module shouldContainFunctionNamed "deep").name shouldEqual NES("deep")
    }

    @Test
    fun `shouldContainFunctionNamed prefers the top-level function over a member of the same name`() {
        val clash = KModule(
            files = [
                KFileDecl(
                    pkg,
                    NES("C.kt"),
                    classes = [cls("K", functions = [fn("dup")])],
                    topLevelFunctions = [top.copy(name = NES("dup"))],
                ),
            ],
        )

        (clash shouldContainFunctionNamed "dup") shouldEqual top.copy(name = NES("dup"))
    }

    @Test
    fun `shouldContainFunctionNamed fails naming the function and the names found`() {
        val error = shouldThrow<AssertionError> { module shouldContainFunctionNamed "missing" }

        error.message.orEmpty() shouldContain "function 'missing' not found"
        error.message.orEmpty() shouldContain "topLevel"
        error.message.orEmpty() shouldContain "member"
        error.message.orEmpty() shouldContain "deep"
    }

    @Test
    fun `containFunctionNamed works with should and negated form`() {
        module should containFunctionNamed("member")
        val error = shouldThrow<AssertionError> { module shouldNot containFunctionNamed("member") }

        error.message.orEmpty() shouldContain "should not declare a function named 'member'"
    }
}
