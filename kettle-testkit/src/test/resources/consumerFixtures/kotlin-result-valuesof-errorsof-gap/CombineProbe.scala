package kettle.consumer.kotlinresult

import com.github.michaelbull.result.*

object CombineProbe:
  def run: String =
    val results: java.lang.Iterable[Result[Int, String]] = java.util.List.of[Result[Int, String]](Ok(1), Ok(2))
    valuesOf(results)().toString
