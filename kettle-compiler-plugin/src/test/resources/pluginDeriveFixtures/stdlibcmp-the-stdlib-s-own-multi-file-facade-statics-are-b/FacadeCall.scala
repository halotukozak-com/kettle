package kettle.consumer

object FacadeCall {
  def run: String = kotlin.collections.CollectionsKt.sorted(java.util.List.of[java.lang.Integer](3, 1, 2)).toString + kotlin.comparisons.ComparisonsKt.maxOf[java.lang.Integer](3, 7) + kotlin.comparisons.ComparisonsKt.minOf[String]("pear", "apple")
}
