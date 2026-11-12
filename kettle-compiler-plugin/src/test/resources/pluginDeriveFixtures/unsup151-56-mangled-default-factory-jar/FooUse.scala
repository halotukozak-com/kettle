package kettle.consumer.foodefault

import kettle.sample.Foo

object FooUse {
  def run: String =
    List(Foo(2.0).v, Foo(2.0, 3).v).mkString("|")
}
