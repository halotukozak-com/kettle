package kettle.consumer.lazyis

import kettle.sample.lazyis.{expectedLazy, viaLazy}

object Consumer {
  def run: String = {
    val ours =
      List(viaLazy[String]("a").getValue, viaLazy[String](Integer.valueOf(1)).getValue, viaLazy[Integer](Integer.valueOf(1)).getValue)
        .mkString(",")
    s"$ours|${expectedLazy()}"
  }
}
