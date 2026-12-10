package kettle.consumer.kotlinresult

import com.github.michaelbull.result.*

object MapProbe:
  def run: String =
    val ok: Result[Int, String] = Ok(20)
    val mapped = map(ok)((v: Int) => v + 1)
    val failed: Result[Int, String] = Err("boom")
    val fallback = getOrElse(failed)((e: String) => e.length)
    mapped.toString + "|" + fallback
