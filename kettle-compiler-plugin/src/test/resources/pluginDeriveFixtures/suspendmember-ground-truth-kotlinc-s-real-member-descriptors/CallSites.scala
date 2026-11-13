package kettle.consumer.suspend

import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Future

object CallSites {
  def run: String = {
    val gate = new Gate()
    val c = new Counter(40)
    Future.fromSuspend(c.answer())
    Future.fromSuspend(c.plus(2))
    Future.fromSuspend(c.label("n="))
    Future.fromSuspend(c.answerLater(gate))
    val dao: UserDao = new InMemoryUserDao()
    Future.fromSuspend(dao.count())
    Future.fromSuspend(dao.findName(7))
    Future.fromSuspend(dao.deleteAll())
    val store: Store[String] = new StringStore()
    Future.fromSuspend(store.get(5))
    val g: Greeting = new DefaultGreeting()
    Future.fromSuspend(g.greet("bob"))
    Future.fromSuspend(g.greetLater(gate, "bob"))
    Future.fromSuspend(new DefaultGreeting().greet("bob"))
    val r: Repo = new CachedRepo()
    Future.fromSuspend(r.load("k"))
    Future.fromSuspend(r.loadLater(gate, "k"))
    "compiled"
  }
}
