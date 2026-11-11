package dev.kettle.model.testing

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KInterface
import dev.kettle.model.intermediate.KObject
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class KModuleMatchersTest {
    private val pkg = NES("kettle.sample")
    private val plain = KClassDecl(pkg, NES("Foo"), KPlainClass())
    private val singleton = KClassDecl(pkg, NES("Solo"), KObject())
    private val contract = KClassDecl(pkg, NES("Bar"), KInterface())
    private val derived = KClassDecl(
        pkg,
        NES("Sub"),
        KPlainClass(),
        superClass = KTypeRef(packageName = NES("kettle.sample"), simpleName = NES("Base")),
    )

    @Test
    fun `shouldHaveKind returns the declaration when the kind matches`() {
        (plain shouldHaveKind KDeclKind.CLASS) shouldBe plain
        (singleton shouldHaveKind KDeclKind.OBJECT) shouldBe singleton
    }

    @Test
    fun `shouldHaveKind fails naming the declaration and both kinds`() {
        val error = shouldThrow<AssertionError> { plain shouldHaveKind KDeclKind.INTERFACE }

        error.message.orEmpty() shouldContain "Foo should be INTERFACE but was CLASS"
    }

    @Test
    fun `shouldHaveNoSuperClass returns the declaration when there is no superclass`() {
        (contract.shouldHaveNoSuperClass()) shouldBe contract
        (plain.shouldHaveNoSuperClass()) shouldBe plain
    }

    @Test
    fun `shouldHaveNoSuperClass fails naming the declaration and the superclass it extends`() {
        val error = shouldThrow<AssertionError> { derived.shouldHaveNoSuperClass() }

        error.message.orEmpty() shouldContain "Sub should have no superclass but extended kettle.sample.Base"
    }
}
