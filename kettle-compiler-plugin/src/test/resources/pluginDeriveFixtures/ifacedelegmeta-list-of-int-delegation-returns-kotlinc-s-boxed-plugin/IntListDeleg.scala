package kettle.consumer.deleg

import kettle.deleg.*

object IntListDeleg {
  def run: String = { val n = new Ints(java.util.List.of(5, 6, 7)); "" + n.get(1) + "|" + n.size + "|" + n.contains(7) + "|" + n.indexOf(7) }
}
