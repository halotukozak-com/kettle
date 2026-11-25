package halotukozak.kettle.model.testing

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KDeclKind
import halotukozak.kettle.model.intermediate.KInterface
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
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
        (plain shouldHaveKind KDeclKind.CLASS) shouldEqual plain
        (singleton shouldHaveKind KDeclKind.OBJECT) shouldEqual singleton
    }

    @Test
    fun `shouldHaveKind fails naming the declaration and both kinds`() {
        val error = shouldThrow<AssertionError> { plain shouldHaveKind KDeclKind.INTERFACE }

        error.message.orEmpty() shouldContain "Foo should be INTERFACE but was CLASS"
    }

    @Test
    fun `shouldHaveNoSuperClass returns the declaration when there is no superclass`() {
        (contract.shouldHaveNoSuperClass()) shouldEqual contract
        (plain.shouldHaveNoSuperClass()) shouldEqual plain
    }

    @Test
    fun `shouldHaveNoSuperClass fails naming the declaration and the superclass it extends`() {
        val error = shouldThrow<AssertionError> { derived.shouldHaveNoSuperClass() }

        error.message.orEmpty() shouldContain "Sub should have no superclass but extended kettle.sample.Base"
    }
}
