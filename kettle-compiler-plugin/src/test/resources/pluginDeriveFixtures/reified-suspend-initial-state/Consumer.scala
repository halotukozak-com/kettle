package kettle.consumer.initialstate

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.states.*

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object Consumer {
  private def outcome(root: Node, call: => Future[DataNode[String]]): String =
    try describe(root, Await.result(call, 10.seconds))
    catch { case e: Exception => s"ex:${e.getClass.getSimpleName}" }

  private def supplied(kind: String): String = {
    val root = new Node("root")
    outcome(root, Future.fromSuspend(initialDataNode(root)[String]("b", defaultExtractor[String](), blockFor(kind))))
  }

  private def omitted(kind: String): String = {
    val root = new Node("root")
    outcome(root, Future.fromSuspend(initialDataNode(root)[String](init = blockFor(kind))))
  }

  private def compared(label: String, viaKettle: String, kotlin: String): String =
    s"$label=${viaKettle == kotlin}"

  def run: String = List("sync", "async", "throw", "asyncThrow")
    .flatMap(kind =>
      List(
        compared("supplied-" + kind, supplied(kind), expectedInitial(kind)),
        compared("omitted-" + kind, omitted(kind), expectedInitialOmitted(kind))
      )
    )
    .mkString("|")
}
