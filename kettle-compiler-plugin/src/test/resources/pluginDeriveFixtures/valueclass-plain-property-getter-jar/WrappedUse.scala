package kettle.consumer

import kettle.sample.Wrapped

object WrappedUse:
  def run: String =
    val w = Wrapped(java.util.Arrays.asList("a", "b", "c"))
    s"${w.size}|${w.firstOrEmpty}|${w.describe("-")}|${w.all.size}"
