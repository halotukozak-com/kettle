// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. Retry policies decide, from a failed attempt, whether to retry and after
// which delay; policies are combined and bounded.
import com.github.michaelbull.retry.attempt.*
import com.github.michaelbull.retry.instruction.*
import com.github.michaelbull.retry.policy.*

@main def use(): Unit =
  val first = firstAttempt()
  val failed = first.failedWith("boom")
  assert(failed.failure == "boom")
  assert(failed.number == 0)

  val stop = stopAtAttempts[String](3)
  assert(stop.invoke(failed) == ContinueRetrying)
  assert(stop.invoke(failed.copy("boom", 3, 0L, 0L)) == StopRetrying)

  val delay = constantDelay[String](50L)
  assert(delay.invoke(failed) == RetryAfter(50L))

  val both = stop.plus(delay)
  assert(both.invoke(failed) == RetryAfter(50L))
  println("kotlin-retry: ok")
