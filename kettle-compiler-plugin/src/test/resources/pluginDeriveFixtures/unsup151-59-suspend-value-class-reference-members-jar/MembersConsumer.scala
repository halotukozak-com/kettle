package kettle.consumer.suspend

import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.DurationInt

object MembersConsumer {
  private def get[A](future: Future[A]): A = Await.result(future, 10.seconds)

  def run: String = {
    val registry = new Registry("r:")
    val classImmediate = get(Future.fromSuspend(registry.userOf("a"))).raw
    val classGate = new Gate()
    val classLater = Future.fromSuspend(registry.userOfLater(classGate, "b"))
    val classCompletedOnReturn = classLater.isCompleted
    classGate.open()
    val classResumed = get(classLater).raw
    val objectImmediate = get(Future.fromSuspend(Directory.userOf("c"))).raw
    val objectGate = new Gate()
    val objectLater = Future.fromSuspend(Directory.userOfLater(objectGate, "d"))
    val objectCompletedOnReturn = objectLater.isCompleted
    objectGate.open()
    val objectResumed = get(objectLater).raw
    s"$classImmediate|$classCompletedOnReturn:$classResumed|$objectImmediate|$objectCompletedOnReturn:$objectResumed"
  }
}
