package kettle.consumer.kmpkinds

object ClassKind:
  def run: String =     new kettle.kmpkinds.Greeter("x").greet() + "|" +
      new kettle.kmpkinds.Greeter("x").name + "|" +
      kettle.kmpkinds.Greeter.standard().greet()
