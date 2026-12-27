package kettle.consumer.heldresult

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.states.*

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object Consumer {
  private def outcome(root: Node, call: => Future[DataNode[String]]): String =
    try describe(root, Await.result(call, 10.seconds))
    catch { case e: Throwable => s"ex:${e.getClass.getSimpleName}" }

  private def data(kind: String): String = {
    val root = new Node("root")
    outcome(root, Future.fromSuspend(dataNode(root)[String]("a", defaultExtractor[String](), blockFor(kind))))
  }

  private def last(kind: String): String = {
    val root = new Node("root")
    outcome(root, Future.fromSuspend(lastDataNode(root)[String]("b", defaultExtractor[String](), blockFor(kind))))
  }

  private def compared(label: String, viaKettle: String, kotlin: String): String =
    s"$label=${viaKettle == kotlin}"

  def run: String = List("sync", "async", "throw", "asyncThrow")
    .flatMap(kind =>
      List(compared("data-" + kind, data(kind), expectedData(kind)), compared("last-" + kind, last(kind), expectedLast(kind)))
    )
    .mkString("|")
}
