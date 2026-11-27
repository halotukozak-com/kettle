package kettle.consumer.ischain

import kettle.sample.{classify, describeIf, describeWhen, kindOf, kotlinDirect}

object Consumer {
  def run: String = {
    val fromScala = List(
      describeIf[Double](java.lang.Double.valueOf(1.0)),
      describeIf[Double]("a"),
      describeIf[Double](Integer.valueOf(2)),
      describeIf[Double](java.lang.Long.valueOf(3L)),
      describeIf[String]("a"),
      describeWhen[Double](java.lang.Double.valueOf(1.0)),
      describeWhen[Double]("a"),
      describeWhen[Double](Integer.valueOf(2)),
      describeWhen[Double](java.lang.Long.valueOf(3L)),
      describeWhen[String]("a"),
      classify[Double](java.lang.Double.valueOf(1.0), "a"),
      classify[Double](java.lang.Double.valueOf(1.0), Integer.valueOf(2)),
      classify[Double](java.lang.Double.valueOf(1.0), java.lang.Long.valueOf(3L)),
      classify[Double](java.lang.Double.valueOf(1.0), java.lang.Double.valueOf(4.0)),
      classify[Double]("x", "a"),
      kindOf[Double](java.lang.Double.valueOf(1.0), "a"),
      kindOf[Double](java.lang.Double.valueOf(1.0), Integer.valueOf(2)),
      kindOf[Double](java.lang.Double.valueOf(1.0), java.lang.Long.valueOf(3L)),
      kindOf[Double](java.lang.Double.valueOf(1.0), java.lang.Double.valueOf(4.0)),
      kindOf[Double]("x", "a")
    ).mkString(",")
    fromScala + "|" + kotlinDirect()
  }
}
