package kettle.consumer.suspend

import kettle.sample.Directory
import kettle.sample.Registry
import kettle.sample.UserId
import kettle.sample.describe
import kettle.sample.lengthOf
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.Duration

object ParamConsumer {
  private def get[A](future: Future[A]): A = Await.result(future, Duration.Inf)

  def run: String = {
    val dir = new Directory("d")
    List(
      get(Future.fromSuspend(describe(UserId("u"), 3))),
      get(Future.fromSuspend(lengthOf(UserId("abc")))),
      get(Future.fromSuspend(dir.lookup(UserId("u")))),
      get(Future.fromSuspend(Registry.find(UserId("x"))))
    ).mkString("|")
  }
}
