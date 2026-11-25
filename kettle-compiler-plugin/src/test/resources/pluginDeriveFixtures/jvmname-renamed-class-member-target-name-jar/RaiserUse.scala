package kettle.consumer.raiser

import kettle.sample.{Box, Raiser}

object RaiserUse:
  def run: String =
    val raiser = new Raiser("r")
    val boxed = java.util.Map.of("a", new Box[Int](1), "b", new Box[Int](2))
    val plain = java.util.Map.of("c", "x", "d", "y")
    List(
      raiser.bindAll(boxed)(),
      raiser.bindAll(plain)(),
      raiser.each(new Box[Int](3))(x => x * 10),
      raiser.each(new Box[String]("pq"))(s => s.length),
    ).mkString("|")
