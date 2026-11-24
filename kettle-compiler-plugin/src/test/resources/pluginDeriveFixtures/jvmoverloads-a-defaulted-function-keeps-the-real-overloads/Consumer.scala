package kettle.consumer.overloads1

import kettle.overloads1.*

object Consumer {
  def run: String = s"${greet("a")}|${greet("a", true)}|${greet("a", true, "t")}"
}
