package kettle.consumer.vcopen

import kettle.sample.*

object Consumer:
  private def base(b: Base): String =
    List(b.handle(Ordinal(5)), b.next().v.toString, b.run(4)).mkString(",")

  private def greeter(g: Greeter): String =
    List(g.greet(Ordinal(5)), g.pick().v.toString, drive(g)).mkString(",")

  def run: String =
    List(
      base(new Base),
      base(new KotlinBase),
      greeter(new KotlinGreeter),
      greeter(new KotlinOverridingGreeter)
    ).mkString("|")
