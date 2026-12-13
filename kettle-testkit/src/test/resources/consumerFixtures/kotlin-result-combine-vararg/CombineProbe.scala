package kettle.consumer.kotlinresult

import com.github.michaelbull.result.*

object CombineProbe:
  def run: String =
    val ok: Result[Int, String] = Ok(1)
    val other: Result[Int, String] = Ok(3)
    val failed: Result[Int, String] = Err("boom")
    val broken: Result[Int, String] = Err("bang")
    val combined = combine[Int, String, Result[Int, String]](ok, other)
    val refused = combine[Int, String, Result[Int, String]](ok, failed)
    val errors = combineErr[Int, String, Result[Int, String]](failed, broken)
    val passed = combineErr[Int, String, Result[Int, String]](failed, ok)
    combined.toString + "|" + refused.toString + "|" + errors.toString + "|" + passed.toString
