package kettle.consumer.arrayclass

import kettle.sample.arrayclass.{arrayOrBlank, describe, kotlinDirect}

object Consumer {
  def run: String =
    List(
      describe(arrayOrBlank[String](null)),
      describe(arrayOrBlank[java.lang.Integer](null)),
      describe(arrayOrBlank[String](Array("a", "b")))
    ).mkString(",") + "|" + kotlinDirect()
}
