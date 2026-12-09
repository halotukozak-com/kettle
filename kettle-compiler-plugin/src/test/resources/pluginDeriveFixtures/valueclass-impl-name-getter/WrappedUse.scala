package kettle.consumer

import kettle.sample.Wrapped

object WrappedUse:
  def run: String =
    val w = Wrapped[String](java.util.Arrays.asList("a", "b", "c"))
    s"${w.size}|${w.get(1)}|${w.contains("c")}|${w.describe("-")}"
