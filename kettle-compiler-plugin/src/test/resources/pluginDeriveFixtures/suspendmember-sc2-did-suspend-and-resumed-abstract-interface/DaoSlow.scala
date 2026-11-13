package kettle.consumer.suspend

import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.DurationInt

object DaoSlow {
  def run: String = {
    val gate = new Gate()
    val dao: UserDao = new SlowUserDao(gate)
    val f = Future.fromSuspend(dao.findName(7))
    val completedOnReturn = f.isCompleted
    gate.open()
    s"$completedOnReturn:${Await.result(f, 10.seconds)}"
  }
}
