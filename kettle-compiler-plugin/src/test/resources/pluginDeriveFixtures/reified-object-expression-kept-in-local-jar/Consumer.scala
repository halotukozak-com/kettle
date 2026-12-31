package kettle.consumer.objectexpression

import kettle.sample.{directKinds, isKind}

object Consumer {
  def run: String = {
    val derived = List(
      isKind[String]("s"),
      isKind[String](Integer.valueOf(1)),
      isKind[Int](Integer.valueOf(5)),
      isKind[Int](null)
    ).mkString(",")
    s"$derived|${directKinds()}"
  }
}
