package kettle.consumer.foo

import kettle.sample.Foo

object FooUse:
  def run: String =
    given String = "p"
    Foo(5).v
