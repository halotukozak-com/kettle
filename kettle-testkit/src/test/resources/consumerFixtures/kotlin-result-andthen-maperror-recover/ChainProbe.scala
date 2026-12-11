package kettle.consumer.kotlinresult

import com.github.michaelbull.result.*

object ChainProbe:
  def run: String =
    val ok: Result[Int, String] = Ok(1)
    val chained = andThen(ok)((v: Int) => Ok(v + 1): Result[Int, String])
    val failed: Result[Int, String] = Err("boom")
    val mapped = mapError(failed)((e: String) => e.length)
    val recovered = recover(failed)((e: String) => e.length * 2)
    chained.toString + "|" + mapped.toString + "|" + recovered.toString
