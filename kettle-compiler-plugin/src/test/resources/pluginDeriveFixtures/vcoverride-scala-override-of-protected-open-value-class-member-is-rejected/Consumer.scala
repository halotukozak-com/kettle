package kettle.consumer.vcopen

import kettle.sample.*

final class ScalaBase extends Base {
  override def handle(o: Ordinal): String = "scala" + o.v
}

object Consumer {
  def run: String = new ScalaBase().handle(Ordinal(1))
}
