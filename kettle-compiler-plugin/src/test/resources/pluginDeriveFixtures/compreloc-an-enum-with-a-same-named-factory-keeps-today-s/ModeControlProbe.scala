package kettle.consumer.relocation

object ModeControlProbe:
  def run: String = kettle.sample.Mode(1).toString
