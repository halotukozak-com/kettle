package kettle.consumer.vc62construct
import kettle.sample.{Meters, Name}

object Consumer:
  def run: String = Meters(5.0).v.toString + "|" + Name("abc").s
