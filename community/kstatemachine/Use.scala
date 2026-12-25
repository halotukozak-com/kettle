// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. The enums and the open state classes are used directly; the suspend
// DSL is not called from here.
import ru.nsk.kstatemachine.state.*
import ru.nsk.kstatemachine.statemachine.ProcessingResult

@main def use(): Unit =
  assert(ChildMode.valueOf("PARALLEL") == ChildMode.PARALLEL)
  assert(HistoryType.valueOf("DEEP") == HistoryType.DEEP)
  assert(ProcessingResult.valueOf("IGNORED") == ProcessingResult.IGNORED)

  val idle = DefaultState("idle", ChildMode.EXCLUSIVE)
  assert(idle.name == "idle")
  assert(idle.childMode == ChildMode.EXCLUSIVE)

  val done = DefaultFinalState("done")
  assert(done.name == "done")
  println("kstatemachine: ok")
