package kettle.consumer.arrow

import arrow.core.{Either, Option, Some}

object ScalaBuiltProbe {
  def run: String = {
    val l: Either[String, Int] = Either.Left[String]("bad")
    val r: Either[String, Int] = Either.Right[Int](7)
    val some: Option[Int] = new Some(1)
    val either = l.fold(_ => "left", _ => "right") + "," + r.fold(_ => "left", _ => "right")
    s"$either|${some.fold(() => "none", _ => "some")}"
  }
}
