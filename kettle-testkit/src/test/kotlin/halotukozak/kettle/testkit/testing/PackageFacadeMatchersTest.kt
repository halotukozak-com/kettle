package halotukozak.kettle.testkit.testing

import halotukozak.kettle.testkit.MemberRef
import halotukozak.kettle.testkit.RefKind
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class PackageFacadeMatchersTest {
    private val facadeRef = MemberRef(RefKind.METHOD, $$"arrow/core/raise/RaiseKt$package$", "either", "()V")
    private val bareRef = MemberRef(RefKind.METHOD, "arrow/core/raise/RaiseKt", "ensure", "()V")

    @Test
    fun `shouldAllResolveToPackageFacade returns the references when every owner is a facade`() {
        listOf(facadeRef).shouldAllResolveToPackageFacade() shouldBe listOf(facadeRef)
    }

    @Test
    fun `shouldAllResolveToPackageFacade passes on an empty collection`() {
        emptyList<MemberRef>().shouldAllResolveToPackageFacade() shouldBe emptyList()
    }

    @Test
    fun `shouldAllResolveToPackageFacade fails listing the bypassing references`() {
        val error = shouldThrow<AssertionError> { listOf(facadeRef, bareRef).shouldAllResolveToPackageFacade() }

        error.message.orEmpty() shouldContain
            $$"every reference should resolve to a package facade (owner ending in $package$) but 1 of 2 bypass it: " +
            "[$bareRef]"
    }
}
