package kettle.consumer.suspendkeeps

import halotukozak.kettle.runtime.fromSuspend
import kettle.sample.{doubled, length, next, shout, tag, Counter, Id, Name, Registry}
import scala.concurrent.{Await, Future}
import scala.concurrent.duration.Duration

object Consumer {
  private def get[A](future: Future[A]): A = Await.result(future, Duration.Inf)

  def run: String = {
    val id: Id = get(Future.fromSuspend(next(Id(1))))
    val name: Name = get(Future.fromSuspend(shout(Name("ab"), 2)))
    val doubled: Id = get(Future.fromSuspend(Id(4).doubled()))
    val length = get(Future.fromSuspend(Name("abc").length(1)))
    val added: Id = get(Future.fromSuspend(new Counter(10).add(Id(5))))
    val found: Name = get(Future.fromSuspend(Registry.find(Name("x"))))
    val byClass = get(Future.fromSuspend(tag(Id(1))))
    val byUnderlying = get(Future.fromSuspend(tag(1)))
    s"${id.raw}|${name.text}|${doubled.raw}|$length|${added.raw}|${found.text}|$byClass|$byUnderlying"
  }
}
