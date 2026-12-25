// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. A validation is built from string constraints, run on a valid and an
// invalid value, and the errors are read back.
import io.konform.validation.*
import io.konform.validation.constraints.*

@main def use(): Unit =
  val validation = Validation.invoke[String]: builder =>
    val _ = builder.minLength(3)
    val _ = builder.maxLength(6)
    ()

  val good = validation.validate("kettle")
  assert(good.isValid)

  val bad = validation.validate("ab")
  assert(!bad.isValid)
  assert(bad.errors.size() == 1)
  println("konform: ok")
