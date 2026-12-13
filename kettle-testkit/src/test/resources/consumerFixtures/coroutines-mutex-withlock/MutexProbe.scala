package kettle.consumer.coroutines

import halotukozak.kettle.runtime.*
import kotlinx.coroutines.sync.{Mutex, withLock}
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.*

object MutexProbe:
  def run: String =
    val mutex = Mutex()
    val future = Future.fromSuspend[String]:
      mutex.withLock(action = () => s"locked=${mutex.isLocked}")
    Await.result(future, 30.seconds) + s" after=${mutex.isLocked}"
