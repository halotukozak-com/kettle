package kettle.consumer.kxci
object BuilderAddSizeProbe:
  def run: String =
    val base = kotlinx.collections.immutable.persistentListOf(1, 2, 3)
    val builder = base.builder()
    builder.add(4)
    val grown = builder.build()
    grown.size().toString
