package kettle.consumer.kotlinresult

import com.github.michaelbull.result.*

object CombineProbe:
  def run: String =
    val results: java.lang.Iterable[Result[Int, String]] = java.util.List.of[Result[Int, String]](Ok(1), Ok(2))
    val combined = combine(results)()
    val parted = partition(results)()
    val combinedErr = combineErr(results)()
    s"$combined|$parted|$combinedErr"
