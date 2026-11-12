package kettle.consumer.foo

object FooUse:
  def run: String = new kettle.sample.Foo("z").v
