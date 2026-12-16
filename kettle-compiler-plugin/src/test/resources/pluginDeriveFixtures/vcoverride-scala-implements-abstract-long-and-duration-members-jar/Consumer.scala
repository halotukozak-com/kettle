package kettle.consumer.vcabstract

import kettle.sample.*
import kotlin.time.Duration

final class ScalaLedger extends Ledger:
  def charge(c: Cents): Cents = Cents(c.v * 2)
  def onTimeout(timeMillis: Long): String = "sl" + timeMillis
  def onTimeout(timeout: Duration): String = "sd" + timeout

final class ScalaScheduler extends Scheduler:
  def pause(d: Duration): Duration = seconds(9)
  def bill(c: Cents, times: Int): Cents = Cents(c.v + times)

object Consumer:
  private def ledger(l: Ledger): String =
    List(l.charge(Cents(4L)).v.toString, l.onTimeout(1L), l.onTimeout(seconds(4))).mkString(",")

  private def scheduler(s: Scheduler): String =
    List(s.pause(seconds(1)).toString, s.bill(Cents(2L), 5).v.toString).mkString(",")

  def run: String =
    List(
      ledger(new ScalaLedger),
      driveLedger(new ScalaLedger),
      ledger(kotlinLedger()),
      driveLedger(kotlinLedger()),
      scheduler(new ScalaScheduler),
      driveScheduler(new ScalaScheduler),
      scheduler(kotlinScheduler()),
      driveScheduler(kotlinScheduler())
    ).mkString("|")
