package kettle.consumer.coroutines

import halotukozak.kettle.runtime.*
import kotlinx.coroutines.channels.Channel
import scala.concurrent.{Await, ExecutionContext, Future}
import scala.concurrent.duration.*

object ChannelProbe:
  def run: String =
    val channel = Channel[Int](capacity = 1)
    given ExecutionContext = ExecutionContext.global
    val received = for
      _ <- Future.fromSuspend[Unit](channel.send(5))
      value <- Future.fromSuspend[Int](channel.receive())
    yield value
    Await.result(received, 30.seconds).toString
