package halotukozak.kettle.model.scala3

import halotukozak.kettle.util.NES
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

/** Expected values are the JVM names real scalac 3.9.0 emits for the same Scala names. */
class ScalaJvmNamesTest {
    @Test
    fun `a space is encoded as its unicode escape`() {
        scalaJvmName(NES("parses empty input")) shouldBe NES($$"parses$u0020empty$u0020input")
    }

    @Test
    fun `an operator character is encoded by its word`() {
        scalaJvmName(NES("plus-LRDsOJo")) shouldBe NES($$"plus$minusLRDsOJo")
        scalaJvmName(NES("unary_-")) shouldBe NES($$"unary_$minus")
        scalaJvmName(NES("+")) shouldBe NES($$"$plus")
    }

    @Test
    fun `a dot is encoded as a unicode escape with an uppercase hex digit`() {
        scalaJvmName(NES("a.b")) shouldBe NES($$"a$u002Eb")
    }

    @Test
    fun `a Java identifier part is left unchanged`() {
        scalaJvmName(NES("größe")) shouldBe NES("größe")
        scalaJvmName(NES($$"a$b_9")) shouldBe NES($$"a$b_9")
    }

    @Test
    fun `a name mixing every operator character and a semicolon matches scalac`() {
        scalaJvmName(NES("a b+c.d#e;f")) shouldBe NES($$"a$u0020b$plusc$u002Ed$hashe$u003Bf")
        scalaJvmName(NES("x-y*z/w?@:~=<>!%^&|")) shouldBe
            NES($$"x$minusy$timesz$divw$qmark$at$colon$tilde$eq$less$greater$bang$percent$up$amp$bar")
        scalaJvmName(NES("größe é")) shouldBe NES($$"größe$u0020é")
    }
}
