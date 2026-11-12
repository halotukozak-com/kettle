package kettle.consumer.fooocc

import kettle.sample.Foo

object FooUse:
  def run: String = Foo.apply(5).v
