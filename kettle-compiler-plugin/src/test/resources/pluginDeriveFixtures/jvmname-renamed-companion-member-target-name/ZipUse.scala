package kettle.consumer.zip

import kettle.sample.{Res, Zip}

object ZipUse:
  def run: String =
    val s1 = new Res[String, Int](1, null)
    val s2 = new Res[String, Int](2, null)
    val l1 = new Res[java.util.List[String], Int](10, null)
    val l2 = new Res[java.util.List[String], Int](20, null)
    List(
      Zip.zipOrAccumulate(s1, s2, (a, b) => a + b),
      Zip.zipOrAccumulate(l1, l2, (a, b) => a * b),
      Zip.describe(s1, a => "n" + a),
      Zip.describe(l1, a => "m" + a),
    ).mkString("|")
