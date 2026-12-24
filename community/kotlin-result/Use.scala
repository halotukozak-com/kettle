// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. Results are built, mapped, recovered and unwrapped.
import com.github.michaelbull.result.*

@main def use(): Unit =
  val ok: Result[Int, String] = Ok(2)
  val err: Result[Int, String] = Err("boom")

  assert(ok.isOk)
  assert(err.isErr)
  assert(ok.map(_ + 1).getOr(0) == 3)
  assert(err.map(_ + 1).getOr(0) == 0)
  assert(err.mapError(_.length).getError() == 4)
  assert(err.getOrElse(_.length) == 4)
  assert(ok.andThen(v => Ok(v * 10)).get() == 20)
  assert(err.recover(_ => 7).get() == 7)
  assert(ok.fold(_ * 2, _.length) == 4)
  println("kotlin-result: ok")
