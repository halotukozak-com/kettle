package kettle.consumer.renamed

import kettle.sample.{Box, describe, joined, total}

object RenamedUse:
  def run: String =
    val ints = new Box[Int]("a")
    val texts = new Box[String]("b")
    List(
      ints.total(x => x + 10),
      texts.total(s => s.length),
      joined(java.util.List.of(1, 2), i => "n" + i),
      joined(java.util.List.of("x", "y"), s => s.toUpperCase),
      ints.describe("q"),
      texts.describe("q"),
      texts.describe(),
    ).mkString("|")
