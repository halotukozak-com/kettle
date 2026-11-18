package halotukozak.kettle.testkit.testing

import halotukozak.kettle.testkit.MemberRef
import halotukozak.kettle.testkit.RefKind
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class CallSiteMatchersTest {
    private val facadeRef =
        MemberRef(
            RefKind.METHOD,
            JvmInternalName($$"kettle/vararg/EchoKt$package$"),
            NES("echo"),
            Descriptor("(Lscala/collection/immutable/Seq;)I"),
        )
    private val bareRef =
        MemberRef(
            RefKind.METHOD,
            JvmInternalName("kettle/vararg/EchoKt"),
            NES("echo"),
            Descriptor("([Ljava/lang/String;)I"),
        )

    @Test
    fun `shouldReferenceMember returns the references when one matches owner, name and descriptor`() {
        listOf(bareRef, facadeRef).shouldReferenceMember(
            JvmInternalName($$"kettle/vararg/EchoKt$package$"),
            "echo",
            "(Lscala/collection/immutable/Seq;)I",
        ) shouldEqual listOf(bareRef, facadeRef)
    }

    @Test
    fun `shouldReferenceMember fails naming the member and listing the references`() {
        val error = shouldThrow<AssertionError> {
            listOf(bareRef).shouldReferenceMember(
                JvmInternalName($$"kettle/vararg/EchoKt$package$"),
                "echo",
                "(Lscala/collection/immutable/Seq;)I",
            )
        }

        error.message.orEmpty() shouldContain
            $$"references should include kettle/vararg/EchoKt$package$.echo(Lscala/collection/immutable/Seq;)I " +
            "but none of the 1 references does"
        error.message.orEmpty() shouldContain "([Ljava/lang/String;)I"
    }

    @Test
    fun `shouldNotReferenceOwner returns the references when no owner matches`() {
        listOf(facadeRef) shouldNotReferenceOwner JvmInternalName("kettle/vararg/EchoKt") shouldEqual listOf(facadeRef)
    }

    @Test
    fun `shouldNotReferenceOwner passes on an empty collection`() {
        emptyList<MemberRef>() shouldNotReferenceOwner JvmInternalName("kettle/vararg/EchoKt") shouldEqual emptyList()
    }

    @Test
    fun `shouldNotReferenceOwner fails listing the offending references`() {
        val error = shouldThrow<AssertionError> {
            listOf(facadeRef, bareRef) shouldNotReferenceOwner JvmInternalName("kettle/vararg/EchoKt")
        }

        error.message.orEmpty() shouldContain "no reference should target kettle/vararg/EchoKt but 1 of 2 do"
        error.message.orEmpty() shouldContain "([Ljava/lang/String;)I"
    }
}
