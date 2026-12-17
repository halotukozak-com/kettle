package kettle.consumer.resultmember

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.{Base, Holder, Child, Later, Level, Ops, Parent, ResultProducer, Registry, Source, Wrapper, drain, fixedSource}
import kotlin.Result
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object Consumer {
  private final class ScalaBase extends Base {
    override def open(): Result[Int] = Holder(40).member()
  }

  private final class ScalaSource extends Source {
    def next(): Result[Int] = Holder(2).member()
    val last: Result[Int] = Holder(3).member()
  }

  def run: String = {
    val h = Holder(1)
    h.variable = h.plus(8)
    val source = fixedSource()
    List(
      h.member(),
      h.plus(2),
      h.take(h.member()),
      h.both(h.plus(1)),
      h.defaulted(),
      h.failed().toString.startsWith("Failure"),
      h.maybe(true),
      h.property,
      h.stored,
      h.variable,
      Base().open(),
      ScalaBase().viaKotlin(),
      source.next(),
      source.last,
      source.fallback(),
      drain(ScalaSource()),
      Registry.lookup(),
      Registry.shared(),
      Wrapper("w").wrapped(),
      Wrapper.answer(),
      Level.LOW.rank(),
      Await.result(Future.fromSuspend(Later().fetch()), 10.seconds),
      Await.result(Future.fromSuspend(Later().fail()), 10.seconds).toString.startsWith("Failure"),
      Await.result(Future.fromSuspend(Registry.load()), 10.seconds),
      Child().value(),
      (Child(): Parent).value(),
      Ops(1).sum(1, 2),
      Ops(1).get(4),
      ResultProducer().produce()
    ).mkString("|")
  }
}
