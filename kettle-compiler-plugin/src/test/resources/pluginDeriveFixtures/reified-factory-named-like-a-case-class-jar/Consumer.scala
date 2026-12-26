package kettle.consumer.reifiedcasefactory

object Consumer {
  def run: String =
    Class.forName("kettle.sample.Key$").getMethods.filter(_.getName == "apply").map(_.toGenericString).sorted.mkString("|") + "#" +
      Class.forName("kettle.sample.KeyKt").getMethods.map(_.toGenericString).sorted.mkString("|")
}
