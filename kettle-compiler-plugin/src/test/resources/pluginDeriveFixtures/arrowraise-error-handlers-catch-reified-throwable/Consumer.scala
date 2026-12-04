package kettle.consumer.arrowraisecatch

import arrow.core.raise.Effect

object Consumer {
  def run: String = {
    val source: Effect[String, String] = arrow.core.raise.effect[String, String]((_, _) => "source")
    val recovered: Effect[String, String] = arrow.core.raise.`catch`[IllegalStateException, String, String](source)((_, _, _) => "recovered")
    if (recovered == null) "missing" else "derived"
  }
}
