package kettle.consumer.deleg

import kettle.deleg.*

object CmpDeleg {
  def run: String = "" + new Cmp(java.util.Comparator.comparingInt[String]((s: String) => s.length)).compare("aaa", "b")
}
