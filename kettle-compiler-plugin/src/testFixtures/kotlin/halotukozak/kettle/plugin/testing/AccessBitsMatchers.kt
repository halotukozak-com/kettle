package halotukozak.kettle.plugin.testing

import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should

private fun Int.hex(): String = "0x${toString(16)}"

/** Every bit of [bits] is set in the raw JVM access flags; the failure text prints both values in hex. */
fun haveAllAccessBits(bits: Int): Matcher<Int> = Matcher { access ->
    MatcherResult(
        access and bits == bits,
        { "access flags ${access.hex()} should include ${bits.hex()} but lack ${(bits and access.inv()).hex()}" },
        { "access flags ${access.hex()} should not include all of ${bits.hex()}" },
    )
}

/** No bit of [bits] is set in the raw JVM access flags; the failure text prints both values in hex. */
fun haveNoAccessBits(bits: Int): Matcher<Int> = Matcher { access ->
    MatcherResult(
        access and bits == 0,
        { "access flags ${access.hex()} should not include ${bits.hex()} but include ${(access and bits).hex()}" },
        { "access flags ${access.hex()} should include some of ${bits.hex()}" },
    )
}

infix fun Int.shouldHaveAllAccessBits(bits: Int) {
    this should haveAllAccessBits(bits)
}

infix fun Int.shouldHaveNoAccessBits(bits: Int) {
    this should haveNoAccessBits(bits)
}
