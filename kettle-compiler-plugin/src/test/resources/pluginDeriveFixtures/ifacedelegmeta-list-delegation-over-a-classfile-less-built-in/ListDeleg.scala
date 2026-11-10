package kettle.consumer.deleg

import kettle.deleg.*

object ListDeleg {
  def run: String = { val n = new Names(java.util.List.of("x", "y", "z")); n.get(1) + "|" + n.size + "|" + n.contains("z") + "|" + n.indexOf("z") }
}
