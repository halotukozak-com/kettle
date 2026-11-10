package kettle.consumer

object StdlibRun {
  def run: String = {
    val xs = java.util.List.of[java.lang.Integer](3, 1, 2)
    s"${kettle.sample.StdlibSorting.sortedOf[java.lang.Integer](xs)}|${kettle.sample.StdlibSorting.largest[java.lang.Integer](3, 7)}|${kettle.sample.StdlibSorting.smallest[String]("pear", "apple")}"
  }
}
