package kettle.consumer.kxci

object GrownListProbe:
  def run: String =
    import kotlinx.collections.immutable.persistentListOf
    val base = persistentListOf(1, 2, 3)
    val grown = base.add(4)
    grown.toString()
