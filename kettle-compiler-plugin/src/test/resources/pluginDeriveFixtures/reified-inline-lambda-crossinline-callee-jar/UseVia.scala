package kettle.consumer

import kettle.sample.{kotlinDirect, viaCrossinline}

object UseVia {
  def run: String =
    List(viaCrossinline[String]("a"), viaCrossinline[String](Integer.valueOf(1)), viaCrossinline[Int](Integer.valueOf(1)))
      .mkString(",") + "|" + kotlinDirect()
}
