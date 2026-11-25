package kettle.consumer.deleg

import kettle.deleg.*

object MapDeleg {
  def run: String = {
    val r = new Registry(java.util.Map.of("a", 1, "b", 2))
    "" + r.get("b") + "|" + r.containsKey("a") + "|" + r.containsKey("z") + "|" + r.size + "|" + r.isEmpty() + "|" + r.keys.size
  }
}
