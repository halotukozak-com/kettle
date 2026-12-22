// A Scala consumer of the derived jars. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. The scheduler is driven by hand: virtual time moves only when the program says so.
import kotlinx.coroutines.test.*

@main def use(): Unit =
  val scheduler = new TestCoroutineScheduler()
  assert(scheduler.currentTime == 0L)
  scheduler.advanceTimeBy(100L)
  assert(scheduler.currentTime == 100L)
  scheduler.runCurrent()
  scheduler.advanceUntilIdle()
  assert(scheduler.currentTime == 100L)

  val dispatcher = StandardTestDispatcher(scheduler, "worker")
  assert(dispatcher.scheduler eq scheduler)
  val unconfined = UnconfinedTestDispatcher(scheduler, "now")
  assert(unconfined.scheduler eq scheduler)

  val scope = TestScope(dispatcher)
  assert(scope.testScheduler eq scheduler)
  scope.advanceUntilIdle()
  println("coroutines-test: ok")
