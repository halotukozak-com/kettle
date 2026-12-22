package kettle.consumer.anyvalmembers

import kettle.anyvalmembers.*

class ScalaSink extends Sink:
  override def put(p: Percent): Int = p.value * 10
  override def current(): Percent = Percent(42)

object Consumer:
  def run: String =
    val a = Account(150)
    val d = a.deposit(Percent(40))
    val s = ScalaSink()
    List(
      d.value.toString,
      a.rate().value.toString,
      a.limit.value.toString,
      a.sumAll(java.util.List.of(Percent(1), Percent(2))).toString,
      a.scaleIt(Percent(21)).value.toString,
      Registry.normalise(Percent(55)).value.toString,
      s.put(Percent(3)).toString,
      drive(s),
      drive(KotlinSink())
    ).mkString("|")
