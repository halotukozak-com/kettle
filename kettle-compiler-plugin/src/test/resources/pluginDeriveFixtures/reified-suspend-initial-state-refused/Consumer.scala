package kettle.consumer.initialstate

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.states.*

import scala.concurrent.Future

object Consumer {
  def run(root: Node): Future[DataNode[String]] =
    Future.fromSuspend(initialDataNode(root)[String]("b", defaultExtractor[String](), blockFor("sync")))
}
