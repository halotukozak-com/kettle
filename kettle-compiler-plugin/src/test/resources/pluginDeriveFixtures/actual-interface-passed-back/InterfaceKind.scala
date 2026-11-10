package kettle.consumer.kmpkinds

object Upper extends kettle.kmpkinds.Formatter:
  def format(value: Int): String = "v" + value

object InterfaceKind:
  def run: String = kettle.kmpkinds.render(Upper, 7) + "|" + Upper.format(3)
