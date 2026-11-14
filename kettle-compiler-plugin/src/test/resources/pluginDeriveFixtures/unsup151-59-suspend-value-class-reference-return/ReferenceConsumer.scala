package kettle.consumer.suspend

import kettle.sample.*
import halotukozak.kettle.runtime.fromSuspend
import scala.concurrent.Await
import scala.concurrent.Future
import scala.concurrent.duration.DurationInt

object ReferenceConsumer {
  private def get[A](future: Future[A]): A = Await.result(future, 10.seconds)

  private def show(user: UserId | Null): String = if (user == null) "absent" else s"present:${user.raw}"

  private def showRaw(raw: MaybeRaw | Null): String = if (raw == null) "absent" else s"present:${raw.raw}"

  def run: String = {
    val immediate = get(Future.fromSuspend(userOf("a"))).raw
    val gate = new Gate()
    val later = Future.fromSuspend(userOfLater(gate, "b"))
    val completedOnReturn = later.isCompleted
    gate.open()
    val resumed = get(later).raw
    val some = show(get(Future.fromSuspend(maybeUser("c"))))
    val none = show(get(Future.fromSuspend(maybeUser(""))))
    val nullableRaw = showRaw(get(Future.fromSuspend(maybeRaw("d"))))
    val nullRaw = showRaw(get(Future.fromSuspend(maybeRaw(null))))
    val presentMaybe = showRaw(get(Future.fromSuspend(maybeMaybeRaw("e", false))))
    val absentMaybe = showRaw(get(Future.fromSuspend(maybeMaybeRaw("f", true))))
    val nested = get(Future.fromSuspend(accountOf("g"))).toString
    s"$immediate|$completedOnReturn:$resumed|$some|$none|$nullableRaw|$nullRaw|$presentMaybe|$absentMaybe|$nested"
  }
}
