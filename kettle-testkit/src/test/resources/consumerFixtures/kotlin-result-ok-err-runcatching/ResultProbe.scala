package kettle.consumer.kotlinresult

import com.github.michaelbull.result.*

object ResultProbe:
  def run: String =
    val ok = ResultKt.Ok(1)
    val err = ResultKt.Err("boom")
    val caught = FactoryKt.runCatching(() => 2)
    List(ok, err, caught).mkString("|")
