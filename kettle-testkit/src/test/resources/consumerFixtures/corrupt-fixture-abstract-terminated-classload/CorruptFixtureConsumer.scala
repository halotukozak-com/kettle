package kettle.consumer.corrupt
import kettle.corrupt.{AbstractNoCompanion, ConcreteImpl}

object CorruptFixtureConsumer {
  def describe(a: AbstractNoCompanion): String = a.describe()
  def run(): String = describe(new ConcreteImpl("concrete-impl"))
}
