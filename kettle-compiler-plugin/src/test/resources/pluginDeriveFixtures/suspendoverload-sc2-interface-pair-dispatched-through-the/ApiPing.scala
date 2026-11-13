package kettle.consumer.suspend
import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object ApiPing {
  def run: String = {
    val api: Api = new ApiImpl()
    val plain = api.ping()
    val f = Future.fromSuspend(api.ping(3))
    s"$plain|${f.isCompleted}:${Await.result(f, 10.seconds)}"
  }
}
