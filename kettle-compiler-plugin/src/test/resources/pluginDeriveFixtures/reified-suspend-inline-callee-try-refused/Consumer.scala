package kettle.consumer.initialstate

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.states.*

import scala.concurrent.Future

object Consumer {
  def run(root: Node): Future[DataNode] =
    Future.fromSuspend(initialDataNode(root)[String]("b", Int.box(1), blockFor("sync")))
}
