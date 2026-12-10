package kettle.consumer.kotlinresult

import com.github.michaelbull.result.*

object MapProbe:
  def run: String =
    val ok = ResultKt.Ok(20)
    val mapped = MapKt.`map-rkqR1gU`(ok, (v: Int) => v + 1)
    val fallback = GetKt.`getOrElse-rkqR1gU`(ResultKt.Err("boom"), (e: String) => e.length)
    mapped.toString + "|" + fallback
