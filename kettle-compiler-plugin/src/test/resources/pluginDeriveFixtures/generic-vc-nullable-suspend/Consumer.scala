package kettle.consumer.gvcnullsuspend

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.{Box, Loader, loadMaybe, produceMaybe}
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.Duration

object Consumer {
  def run: String = {
    def await[A](f: Future[A]): A = Await.result(f, Duration.Inf)
    val loader = new Loader()
    List(
      await(Future.fromSuspend(loadMaybe(Box("a")))),
      await(Future.fromSuspend(loadMaybe(null))),
      await(Future.fromSuspend(produceMaybe("b"))).v,
      await(Future.fromSuspend(produceMaybe(""))) == null,
      await(Future.fromSuspend(loader.load(Box("m")))),
      await(Future.fromSuspend(loader.load(null))),
      await(Future.fromSuspend(loader.produce("p"))).v,
      await(Future.fromSuspend(loader.produce(""))) == null
    ).mkString("|")
  }
}
