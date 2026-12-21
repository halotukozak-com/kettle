package kettle.consumer.resultfailure

import halotukozak.kettle.runtime.Result
import kettle.sample.*

object Consumer {
  def run: String = {
    val top = Result.wrap(failing())
    val ok = Result.wrap(succeeding())
    val named = Result.wrap(failedWith("named"))
    val service = Service(5)
    val viaMember = Result.wrap(service.load(true))
    val viaMemberOk = Result.wrap(service.load(false))
    List(
      top.isFailure,
      top.exceptionOrNull.getMessage,
      scala.util.Try(top.getOrThrow).failed.get.getMessage,
      ok.isSuccess,
      ok.getOrThrow,
      named.toTry.failed.get.getClass.getSimpleName,
      viaMember.exceptionOrNull.getMessage,
      viaMemberOk.getOrThrow,
      describe(Result.box(Result.failure[Int](new IllegalStateException("back")))),
      describe(Result.box(Result.success(3))),
      service.consume(Result.box(Result.failure[Int](new IllegalStateException("in")))),
      service.consume(Result.box(Result.success(2))),
      failing().toString.startsWith("Failure")
    ).mkString("|")
  }
}
