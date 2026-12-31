package kettle.consumer.corotypeof

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.corotypeof.{Info, describeType, kotlinInt, kotlinList, kotlinString, release, same}

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object UseProbe {
  private def await[A](future: Future[A]): A = Await.result(future, 10.seconds)

  private def run1[A](future: => Future[A], first: Int): A = {
    val started = future
    release(first)
    await(started)
  }

  def run: String = List(
    same(run1(Future.fromSuspend(describeType[String]()), 10), kotlinString()),
    same(run1(Future.fromSuspend(describeType[java.util.List[String]]()), 20), kotlinList()),
    same(run1(Future.fromSuspend(describeType[Int]()), 30), kotlinInt())
  ).mkString("|")
}
