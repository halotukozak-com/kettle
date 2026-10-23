package kettle.consumer.kxci
object MapProbe:
  def run: String =
    val m = kotlinx.collections.immutable.persistentMapOf(new kotlin.Pair("x", Integer.valueOf(1)))
    val m2 = m.put("y", Integer.valueOf(2))
    m.containsKey("y").toString + "|" + m2.get("x").toString + "|" + m2.get("y").toString
