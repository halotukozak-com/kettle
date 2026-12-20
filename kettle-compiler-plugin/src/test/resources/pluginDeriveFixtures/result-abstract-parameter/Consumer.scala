package kettle.consumer.resultabstract

import halotukozak.kettle.runtime.Result
import kettle.sample.*

object Consumer:
  private val boom = new IllegalStateException("boom")

  private class Echo extends Handler:
    override def handle(result: Result[Int]): String = result.toTry.toString
    override def pick[T](result: Result[T], fallback: T): T = result.toEither.getOrElse(fallback)
    extension (result: Result[Int]) override def describe(): String = result.isSuccess.toString

  private class Lengths extends Listener:
    override def listen(result: Result[java.util.List[String | Null]]): String = result.getOrThrow.size.toString

  def run: String =
    val sink: Sink = result => result.toTry.toString
    val plain = new PlainHandler
    List(
      handleBoth(Echo(), "scala"),
      Echo().run(2),
      Echo().pick(Result.failure[String](boom), "fallback"),
      listenTo(Lengths()),
      deliver(sink, "x"),
      fail(sink, "y"),
      plain.handle(Result.success(3)),
      plain.pick(Result.success("kept"), "no"),
      plain.handle(Result.failure(boom)),
      echoSink.accept(Result.success("z")),
    ).mkString("|")
