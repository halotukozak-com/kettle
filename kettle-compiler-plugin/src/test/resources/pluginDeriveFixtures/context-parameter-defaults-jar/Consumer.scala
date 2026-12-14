package kettle.consumer.ctx

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.*
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.Duration

object ContextDefaultsConsumer {
  def run: String = {
    given Base = new Base(100)
    given Suffix = new Suffix("!")
    given String = "p"
    given Long = 5L
    List(
      plusDefault(1),
      plusDefault(1, 2),
      plusDefault(1)(using new Base(5)),
      middle(1, c = 3),
      allDefaulted(),
      join("a"),
      join("a", "B", "C"),
      "s".tagged(1),
      greet("n"),
      echo(),
      wide(1L),
      wide(1L, 8),
      total(),
      describe(new Box[String]("a")),
      describe(new Box[Int](3)),
      sum(1),
      renamedSum(1, 4),
      Await.result(Future.fromSuspend(fetch(1)), Duration.Inf),
      new Host().member(3),
      Registry.lookup("k"),
      Adder(1),
      Adder.invoke(2),
      Maker.make(1),
      named[String](1),
      duo(1),
      duo("t")(using new Base(7)),
      new Members().label("n"),
      Await.result(Future.fromSuspend(new Members().later(1)), Duration.Inf),
      new Members().renamed(1),
      new Members()(1),
      new Members().invoke(2),
      new Members().named[String](1),
      new Money(5).bump(),
      new Money(5).bump(2)(using new Base(1)),
      new Holder[String]("i").held("e"),
      new Bounded[Integer](Integer.valueOf(2)).add(Integer.valueOf(3)),
      new Duo().pick(1),
      new Duo().pick("s"),
      new Duo().pick("s")(using new Base(1)),
      new Open().opened(3),
      new Partly().pick(using summon[Base])(1, 2),
      new Partly().pick(using summon[Base])("q"),
      Variadic.pick("a", 1, 2),
      Variadic.pick("b", true, false, true),
      Variadic.pick(3, 4),
      Variadic.pick(true),
      new Multi().size("ab"),
      new Multi().size("abc", 3),
      Point.origin(),
      Statics.stat(),
      Statics(),
      Statics.Inner.deep(),
    ).mkString("|")
  }
}
