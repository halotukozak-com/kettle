package kettle.consumer.vcopen

import kettle.sample.*

final class ScalaGreeter extends Greeter:
  override def greet(o: Ordinal): String = "scala" + o.v

object Consumer:
  def run: String = new ScalaGreeter().greet(Ordinal(1))
