package kettle.consumer.vcopen

import kettle.sample.*

final class ScalaBase extends Base:
  override def next(): Ordinal = Ordinal(7)

object Consumer:
  def run: String = new ScalaBase().next().v.toString
