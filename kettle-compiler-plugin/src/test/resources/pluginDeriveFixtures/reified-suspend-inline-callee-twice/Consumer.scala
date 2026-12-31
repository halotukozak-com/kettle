package kettle.consumer.initialstate

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.states.*

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object Consumer {
  private def outcome(root: Node, call: Future[DataNode]): String = {
    releaseRecord()
    try describe(root, Await.result(call, 10.seconds))
    catch { case e: Exception => s"ex:${e.getClass.getSimpleName}" }
  }

  private def data(kind: String): String = {
    val root = new Node("root")
    outcome(root, Future.fromSuspend(dataNode(root)[String]("a", "text", blockFor(kind))))
  }

  private def initial(kind: String, name: String): String = {
    val root = new Node("root")
    outcome(root, Future.fromSuspend(initialDataNode(root)[String](name, Int.box(1), blockFor(kind))))
  }

  private def compared(label: String, viaKettle: String, kotlin: String): String =
    s"$label=${viaKettle == kotlin}"

  def run: String = List("sync", "async", "throw", "asyncThrow")
    .flatMap(kind =>
      List(
        compared("data-" + kind, data(kind), expectedData(kind)),
        compared("initial-suspending-" + kind, initial(kind, "b"), expectedInitial(kind, "b")),
        compared("initial-synchronous-" + kind, initial(kind, "c"), expectedInitial(kind, "c"))
      )
    )
    .mkString("|")
}
