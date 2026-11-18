package halotukozak.kettle.model.testing

import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3OperatorAlias
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyList
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class Scala3MatchersTest {
    private fun param(name: String, type: Scala3TypeRef) = Scala3Param(NES(name), type)

    private val plain = Scala3DefDef(
        name = NES("greet"),
        returnType = Scala3TypeRef.STRING,
        params = [param("times", Scala3TypeRef.INT), param("name", Scala3TypeRef.STRING)],
        jvmOwnerInternalName = JvmInternalName("sample/GreetKt"),
    )

    private fun forward(
        name: String,
        mask: Int,
        vararg dropped: String
    ) = Scala3DefDef(
        name = NES(name),
        returnType = Scala3TypeRef.UNIT,
        synthesis = Scala3DefaultForward(
            NonEmptyList(
                param(dropped.first(), Scala3TypeRef.INT),
                dropped.drop(1).map { param(it, Scala3TypeRef.INT) },
            ),
            mask,
        ),
    )

    private val dropB = forward("f", 2, "b")
    private val dropAc = forward("f", 5, "a", "c")
    private val ordinary = Scala3DefDef(name = NES("f"), returnType = Scala3TypeRef.UNIT)

    @Test
    fun `shouldHaveSignature returns the receiver when parameter and return types match`() {
        (plain.shouldHaveSignature([Scala3TypeRef.INT, Scala3TypeRef.STRING], Scala3TypeRef.STRING)) shouldEqual plain
    }

    @Test
    fun `shouldHaveSignature fails naming expected and actual parameter and return types`() {
        val error = shouldThrow<AssertionError> {
            plain.shouldHaveSignature([Scala3TypeRef.INT], Scala3TypeRef.INT)
        }

        error.message.orEmpty() shouldContain
            "greet should have parameter types [${Scala3TypeRef.INT}] and return type ${Scala3TypeRef.INT} " +
            "but had parameter types [${Scala3TypeRef.INT}, ${Scala3TypeRef.STRING}] " +
            "and return type ${Scala3TypeRef.STRING}"
    }

    @Test
    fun `shouldHaveParamTypes returns the receiver when the types match`() {
        (plain shouldHaveParamTypes [Scala3TypeRef.INT, Scala3TypeRef.STRING]) shouldEqual plain
    }

    @Test
    fun `shouldHaveParamTypes fails naming expected and actual types`() {
        val error = shouldThrow<AssertionError> { plain shouldHaveParamTypes [Scala3TypeRef.LONG] }

        error.message.orEmpty() shouldContain
            "greet should have parameter types [${Scala3TypeRef.LONG}] but had " +
            "[${Scala3TypeRef.INT}, ${Scala3TypeRef.STRING}]"
    }

    @Test
    fun `shouldHaveReturnType returns the receiver when the type matches`() {
        (plain shouldHaveReturnType Scala3TypeRef.STRING) shouldEqual plain
    }

    @Test
    fun `shouldHaveReturnType fails naming expected and actual type`() {
        val error = shouldThrow<AssertionError> { plain shouldHaveReturnType Scala3TypeRef.INT }

        error.message.orEmpty() shouldContain
            "greet should have return type ${Scala3TypeRef.INT} but had ${Scala3TypeRef.STRING}"
    }

    @Test
    fun `shouldBeDefaultForward returns the receiver for a matching forwarder`() {
        (dropAc.shouldBeDefaultForward(5, ["a", "c"])) shouldEqual dropAc
    }

    @Test
    fun `shouldBeDefaultForward fails on an ordinary method`() {
        val error = shouldThrow<AssertionError> { ordinary.shouldBeDefaultForward(2, ["b"]) }

        error.message.orEmpty() shouldContain
            "f should be a default-argument forwarder with mask 2 dropping [b] but was an ordinary method"
    }

    @Test
    fun `shouldBeDefaultForward fails describing another forwarder`() {
        val error = shouldThrow<AssertionError> { dropAc.shouldBeDefaultForward(2, ["b"]) }

        error.message.orEmpty() shouldContain
            "f should be a default-argument forwarder with mask 2 dropping [b] but was mask 5 dropping [a, c]"
    }

    @Test
    fun `shouldBeDefaultForward fails naming the synthesis class of another kind`() {
        val alias = Scala3DefDef(
            name = NES("plus"),
            returnType = Scala3TypeRef.INT,
            synthesis = Scala3OperatorAlias(NES("add")),
        )

        val error = shouldThrow<AssertionError> { alias.shouldBeDefaultForward(1, ["x"]) }

        error.message.orEmpty() shouldContain
            "plus should be a default-argument forwarder with mask 1 dropping [x] but was Scala3OperatorAlias"
    }

    @Test
    fun `shouldBeDefaultForward fails when only the dropped names differ`() {
        val error = shouldThrow<AssertionError> { dropB.shouldBeDefaultForward(2, ["z"]) }

        error.message.orEmpty() shouldContain "dropping [z] but was mask 2 dropping [b]"
    }

    @Test
    fun `shouldBeDefaultForwardWithMask returns the receiver when the mask matches`() {
        (dropB shouldBeDefaultForwardWithMask 2) shouldEqual dropB
    }

    @Test
    fun `shouldBeDefaultForwardWithMask fails describing the actual synthesis`() {
        val error = shouldThrow<AssertionError> { ordinary shouldBeDefaultForwardWithMask 2 }

        error.message.orEmpty() shouldContain
            "f should be a default-argument forwarder with mask 2 but was an ordinary method"
    }

    @Test
    fun `shouldHaveDefaultForwardMasks accepts null for a method that is not a forwarder`() {
        listOf(ordinary, dropB, dropAc) shouldHaveDefaultForwardMasks [null, 2, 5]
    }

    @Test
    fun `shouldHaveDefaultForwardMasks fails listing expected and actual masks`() {
        val error = shouldThrow<AssertionError> {
            listOf(ordinary, dropB) shouldHaveDefaultForwardMasks [2, null]
        }

        error.message.orEmpty() shouldContain "default-forward masks should be [2, null] but were [null, 2]"
    }

    @Test
    fun `shouldHaveJvmOwner returns the receiver when the owner matches`() {
        (plain shouldHaveJvmOwner JvmInternalName("sample/GreetKt")) shouldEqual plain
    }

    @Test
    fun `shouldHaveJvmOwner fails with expected and actual owner`() {
        val error = shouldThrow<AssertionError> { plain shouldHaveJvmOwner JvmInternalName("sample/OtherKt") }

        error.message.orEmpty() shouldContain "greet should have JVM owner sample/OtherKt but was sample/GreetKt"
    }

    @Test
    fun `shouldHaveJvmOwner prints null for an unknown owner`() {
        val error = shouldThrow<AssertionError> { ordinary shouldHaveJvmOwner JvmInternalName("sample/OtherKt") }

        error.message.orEmpty() shouldContain "f should have JVM owner sample/OtherKt but was null"
    }

    @Test
    fun `shouldHaveJvmOwner works on a value definition`() {
        val value = Scala3ValDef(
            name = NES("handle"),
            type = Scala3TypeRef.INT,
            jvmOwnerInternalName = JvmInternalName("sample/HKt"),
        )

        (value shouldHaveJvmOwner JvmInternalName("sample/HKt")) shouldEqual value
        val error = shouldThrow<AssertionError> { value shouldHaveJvmOwner JvmInternalName("sample/OtherKt") }
        error.message.orEmpty() shouldContain "handle should have JVM owner sample/OtherKt but was sample/HKt"
    }

    @Test
    fun `shouldHaveSingleMethodNamed returns the one method with that name`() {
        (listOf(plain, ordinary) shouldHaveSingleMethodNamed NES("greet")) shouldEqual plain
    }

    @Test
    fun `shouldHaveSingleMethodNamed fails with the count and all names when two match`() {
        val error = shouldThrow<AssertionError> {
            listOf(plain, ordinary, dropB) shouldHaveSingleMethodNamed NES("f")
        }

        error.message.orEmpty() shouldContain "expected exactly one method named f but found 2 among [greet, f, f]"
    }

    @Test
    fun `shouldHaveSingleMethodNamed fails when none match`() {
        val error = shouldThrow<AssertionError> { listOf(plain) shouldHaveSingleMethodNamed NES("missing") }

        error.message.orEmpty() shouldContain "expected exactly one method named missing but found 0 among [greet]"
    }
}
