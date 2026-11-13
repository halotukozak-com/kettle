package kettle.consumer.suspend

import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future
import scala.concurrent.Await
import scala.concurrent.duration.DurationInt

object EveryMember {
  def await[T](f: Future[T]): String = Await.result(f, 10.seconds).toString

  def run: String = {
    val dao: UserDao = new InMemoryUserDao()
    val store: Store[String] = new StringStore()
    val g: Greeting = new LoudGreeting()
    val r: Repo = new CachedRepo()
    List(
      await(Future.fromSuspend(new Counter(40).answer())),
      await(Future.fromSuspend(new Counter(40).plus(2))),
      await(Future.fromSuspend(new Counter(40).label("n="))),
      await(Future.fromSuspend(dao.count())),
      await(Future.fromSuspend(dao.findName(7))),
      await(Future.fromSuspend(dao.deleteAll())),
      await(Future.fromSuspend(store.get(5))),
      await(Future.fromSuspend(g.greet("bob"))),
      await(Future.fromSuspend(r.load("k")))
    ).mkString(",")
  }
}
