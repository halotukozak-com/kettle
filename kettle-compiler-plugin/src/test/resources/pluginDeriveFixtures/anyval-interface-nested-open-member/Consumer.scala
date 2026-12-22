package kettle.consumer.vcopen

import kettle.sample.*

object Consumer {
  def run: String = {
    val a = new Holder.Inner {
      override def handle(o: Ordinal): String = "scala" + o.v
    }
    val g = new Outer.Greeter {
      override def greet(o: Ordinal): String = "scala" + o.v
    }
    List(a.run(4), a.handle(Ordinal(5)), new Outer().drive(g), new Holder.Inner().handle(Ordinal(1))).mkString("|")
  }
}
