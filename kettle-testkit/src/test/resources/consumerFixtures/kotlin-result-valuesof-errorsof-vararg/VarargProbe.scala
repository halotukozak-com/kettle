package kettle.consumer.kotlinresult

import com.github.michaelbull.result.*

object VarargProbe:
  def run: String =
    val ok: Result[Int, String] = Ok(1)
    val failed: Result[Int, String] = Err("boom")
    val other: Result[Int, String] = Ok(3)
    val values = valuesOf[Int, String, Result[Int, String]](ok, failed, other)
    val errors = errorsOf[Int, String, Result[Int, String]](ok, failed, other)
    val split = partition[Int, String, Result[Int, String]](ok, failed, other)
    values.toString + "|" + errors.toString + "|" + split.getFirst + "/" + split.getSecond
