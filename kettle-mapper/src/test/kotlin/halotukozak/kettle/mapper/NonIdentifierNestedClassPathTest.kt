package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.util.NES
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

/**
 * A nested class whose own name is not a Scala identifier (`Outer$Weird name` on the JVM) cannot be
 * reached from Scala: scalac flat-encodes the segment to `Outer$Weird$u0020name`, a class the Kotlin jar
 * does not contain, so the reference is refused rather than emitted into a `NoClassDefFoundError`.
 */
class NonIdentifierNestedClassPathTest {
    private val pkg = NES("kettle.sample")

    @Test
    fun `a nested class reference with a space in its own name is refused as NESTED_TYPE_REFERENCE`() {
        val info = Scala3TypeMapping.unrepresentableInfo(KTypeRef(pkg, NES("Outer.Weird name"))).shouldNotBeNull()
        info.construct shouldEqual UnsupportedConstruct.NESTED_TYPE_REFERENCE
        info.reason shouldContain "has a non-identifier path segment"
    }

    @Test
    fun `a nested class reference whose outer segment is not an identifier is refused`() {
        val info = Scala3TypeMapping.unrepresentableInfo(KTypeRef(pkg, NES("Weird outer.Inner"))).shouldNotBeNull()
        info.construct shouldEqual UnsupportedConstruct.NESTED_TYPE_REFERENCE
    }

    @Test
    fun `a hyphenated or digit-leading nested segment is refused`() {
        listOf("Outer.plus-one", "Outer.9Inner").forEach { name ->
            Scala3TypeMapping.unrepresentableInfo(KTypeRef(pkg, NES(name))).shouldNotBeNull().construct shouldEqual
                UnsupportedConstruct.NESTED_TYPE_REFERENCE
        }
    }

    @Test
    fun `control - an ordinary nested class reference stays representable`() {
        Scala3TypeMapping.unrepresentableInfo(KTypeRef(pkg, NES("Outer.Inner"))).shouldBeNull()
    }

    @Test
    fun `a type argument naming a non-identifier nested class is refused through the argument`() {
        val list =
            KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [KTypeRef(pkg, NES("Outer.Weird name"))])
        Scala3TypeMapping.unrepresentableInfo(list).shouldNotBeNull().construct shouldEqual
            UnsupportedConstruct.NESTED_TYPE_REFERENCE
    }
}
