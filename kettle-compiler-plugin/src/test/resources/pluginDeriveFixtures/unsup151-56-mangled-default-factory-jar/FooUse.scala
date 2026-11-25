package kettle.consumer.foodefault

import kettle.sample.Foo
import kettle.sample.Meters

object FooUse {
  def run: String =
    List(Foo(Meters(2.0)).v, Foo(Meters(2.0), 3).v).mkString("|")
}
