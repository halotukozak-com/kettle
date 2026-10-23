package kettle.consumer.kxci
object BuilderProbe:
  def run: String =
    val base = kotlinx.collections.immutable.persistentListOf(1, 2, 3)
    val grown = base.add(4)
    base.toString() + "|" + grown.toString()
