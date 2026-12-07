// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library.
import arrow.core.*

@main def use(): Unit =
  val failed: Either[IllegalStateException, Int] =
    Either.catchOrThrow[IllegalStateException, Int](() => throw IllegalStateException("boom"))
  assert(failed.isLeft())
  val mapped: Either[String, Int] = Either.Right(2)
  assert(mapped.map(_ + 1) == Either.Right(3))
  assert(Either.Left("x").isLeft())
  println("arrow-core: ok")
