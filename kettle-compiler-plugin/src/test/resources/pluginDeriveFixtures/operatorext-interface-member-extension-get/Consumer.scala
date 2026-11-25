package kettle.consumer.opext

import kettle.sample.{Box, DefaultRegistry}

object Consumer:
  def run: String =
    val registry = new DefaultRegistry
    import registry.*
    val box = new Box(java.util.List.of("a", "b", "c"))
    List(box(1), box(2), box.get(0)).mkString("|")
