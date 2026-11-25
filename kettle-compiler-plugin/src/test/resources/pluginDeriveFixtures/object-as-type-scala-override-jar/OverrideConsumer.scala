package kettle.consumer.overridden

import kettle.sample.*

class ScalaSource extends Source {
  def pick(count: Int, r: Loud.type, label: String): String = s"sc-$label-$count-${r.volume()}"
}

object OverrideConsumer {
  def run: String = {
    val scala = ScalaSource().pick(3, Loud, "a")
    val kotlin = KotlinSource().pick(4, Loud, "b")
    s"$scala|$kotlin"
  }
}
