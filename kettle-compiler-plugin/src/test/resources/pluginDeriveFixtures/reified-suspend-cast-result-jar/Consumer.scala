package kettle.consumer.caster

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.caster.*

import scala.concurrent.{Await, Future}
import scala.concurrent.duration.DurationInt

object Consumer {
  private def outcome[T](call: => Future[T]): String =
    try s"ok:${Await.result(call, 10.seconds)}"
    catch { case e: Throwable => s"ex:${e.getClass.getSimpleName}" }

  private def compared(name: String, viaKettle: String, kotlin: String): String = s"$name=$viaKettle=${viaKettle == kotlin}"

  private def string(kind: String): String =
    compared(kind, outcome(Future.fromSuspend(fetch[String](kind))), expectedString(kind))

  private def nullable(kind: String): String =
    compared(kind, outcome(Future.fromSuspend(fetchOrNull[String](kind))), expectedNullable(kind))

  private def int(kind: String): String =
    compared(kind, outcome(Future.fromSuspend(fetch[Int](kind))), expectedInt(kind))

  def run: String = List(
    string("sync"),
    string("async"),
    string("throw"),
    string("asyncThrow"),
    string("wrong"),
    string("asyncWrong"),
    nullable("null"),
    nullable("asyncNull"),
    int("int"),
    int("asyncInt")
  ).mkString("|")
}
