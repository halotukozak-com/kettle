// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. Integers too large for a Long are parsed, added, multiplied and negated.
import com.ionspin.kotlin.bignum.integer.BigInteger

@main def use(): Unit =
  val a = BigInteger.Companion.parseString("123456789012345678901234567890", 10)
  val b = BigInteger.Companion.parseString("987654321098765432109876543210", 10)

  assert(a.add(b).toString() == "1111111110111111111011111111100")
  assert(a.multiply(BigInteger.Companion.TWO).toString() == "246913578024691357802469135780")
  assert(a.negate().toString() == "-123456789012345678901234567890")
  assert(!a.isZero())
  assert(BigInteger.Companion.ZERO.isZero())
  println("bignum: ok")
