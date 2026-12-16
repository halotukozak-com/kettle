package kettle.consumer.vcopen

import kettle.sample.*

final class ScalaBase extends Base:
  override def handle(o: Ordinal): String = "scala" + o.v
  override def next(): Ordinal = Ordinal(7)

final class ScalaGreeter extends Greeter:
  override def greet(o: Ordinal): String = "scala" + o.v
  override def pick(): Ordinal = Ordinal(9)

object Consumer:
  private def base(b: Base): String =
    List(b.handle(Ordinal(5)), b.next().v.toString, b.run(4)).mkString(",")

  private def greeter(g: Greeter): String =
    List(g.greet(Ordinal(5)), g.pick().v.toString, drive(g)).mkString(",")

  def run: String =
    List(
      base(new ScalaBase),
      base(new Base),
      greeter(new ScalaGreeter),
      greeter(new KotlinGreeter)
    ).mkString("|")
