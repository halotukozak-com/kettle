package kettle.consumer.whenswitch

import kettle.sample.{kotlinDirect, labeler, sparse, word}

object Consumer {
  def run: String = List(
    sparse[String]("x", 100),
    sparse[String]("x", 7),
    sparse[Int]("x", 1),
    word[String]("x", "c").toString,
    word[String]("x", "z").toString,
    word[Int]("x", "a").toString,
    labeler[String]().label("x", 3),
    labeler[String]().label("x", 9),
    labeler[Int]().label("x", 1)
  ).mkString(",") + "|" + kotlinDirect()
}
