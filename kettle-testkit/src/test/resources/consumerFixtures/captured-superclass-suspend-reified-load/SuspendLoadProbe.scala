package kettle.consumer.capturedsuspend

import halotukozak.kettle.runtime.*
import kettle.capturedsuspend.*

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.*

object SuspendLoadProbe:
  given Prefix = Prefix("context ")

  def run: String =
    val answers = List(
      Future.fromSuspend[String](describe[List[Int]]("ints")),
      Future.fromSuspend[String](describe[Map[String, Long]]("map")),
      Future.fromSuspend[String](describe[String]("string")),
      Future.fromSuspend[String]("receiver".describeWith[Boolean]("!")),
      Future.fromSuspend[String](describeIn[List[String]]("strings")),
      Future.fromSuspend[String](describeBoth[List[Int], String]("both"))
    )
    answers.map(Await.result(_, 5.seconds)).mkString("\n")
